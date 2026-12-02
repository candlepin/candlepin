/*
 * Copyright (c) 2009 - 2026 Red Hat, Inc.
 *
 * This software is licensed to you under the GNU General Public License,
 * version 2 (GPLv2). There is NO WARRANTY for this software, express or
 * implied, including the implied warranties of MERCHANTABILITY or FITNESS
 * FOR A PARTICULAR PURPOSE. You should have received a copy of GPLv2
 * along with this software; if not, see
 * http://www.gnu.org/licenses/old-licenses/gpl-2.0.txt.
 *
 * Red Hat trademarks are not licensed under GPLv2. No permission is
 * granted to use or replicate Red Hat trademarks that are incorporated
 * in this software or its documentation.
 */

package org.candlepin.spec;

import static org.assertj.core.api.Assertions.assertThat;
import static org.candlepin.spec.bootstrap.assertions.CertificateAssert.assertThatCert;
import static org.candlepin.spec.bootstrap.assertions.JobStatusAssert.assertThatJob;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.candlepin.dto.api.client.v1.AsyncJobStatusDTO;
import org.candlepin.dto.api.client.v1.BrandingDTO;
import org.candlepin.dto.api.client.v1.CapabilityDTO;
import org.candlepin.dto.api.client.v1.CertificateSerialDTO;
import org.candlepin.dto.api.client.v1.CloudAuthenticationResultDTO;
import org.candlepin.dto.api.client.v1.ConsumerDTO;
import org.candlepin.dto.api.client.v1.ContentDTO;
import org.candlepin.dto.api.client.v1.CryptographicCapabilitiesDTO;
import org.candlepin.dto.api.client.v1.ExportResultDTO;
import org.candlepin.dto.api.client.v1.OwnerDTO;
import org.candlepin.dto.api.client.v1.PoolDTO;
import org.candlepin.dto.api.client.v1.ProductContentDTO;
import org.candlepin.dto.api.client.v1.ProductDTO;
import org.candlepin.dto.api.client.v1.StatusDTO;
import org.candlepin.invoker.client.ApiException;
import org.candlepin.spec.bootstrap.assertions.OnlyInHosted;
import org.candlepin.spec.bootstrap.assertions.OnlyWithCapability;
import org.candlepin.spec.bootstrap.client.ApiClient;
import org.candlepin.spec.bootstrap.client.ApiClients;
import org.candlepin.spec.bootstrap.client.SpecTest;
import org.candlepin.spec.bootstrap.client.cert.X509Cert;
import org.candlepin.spec.bootstrap.client.request.Request;
import org.candlepin.spec.bootstrap.client.request.Response;
import org.candlepin.spec.bootstrap.data.builder.Branding;
import org.candlepin.spec.bootstrap.data.builder.ConsumerTypes;
import org.candlepin.spec.bootstrap.data.builder.Consumers;
import org.candlepin.spec.bootstrap.data.builder.Contents;
import org.candlepin.spec.bootstrap.data.builder.CryptoCapabilities;
import org.candlepin.spec.bootstrap.data.builder.Owners;
import org.candlepin.spec.bootstrap.data.builder.Pools;
import org.candlepin.spec.bootstrap.data.builder.ProductAttributes;
import org.candlepin.spec.bootstrap.data.builder.Products;
import org.candlepin.spec.bootstrap.data.builder.Subscriptions;
import org.candlepin.spec.bootstrap.data.util.ExportUtil;
import org.candlepin.spec.bootstrap.data.util.StringUtil;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.Signature;
import java.security.cert.X509Certificate;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.InflaterInputStream;

@SpecTest
@OnlyInHosted
public class ExportV2SpecTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    @SuppressWarnings("checkstyle:methodlength")
    public void shouldCreateExportAsync() throws ApiException, IOException {

        ApiClient adminClient = ApiClients.admin();
        OwnerDTO owner = adminClient.owners()
            .createOwner(Owners.randomSca());
        String ownerKey = owner.getKey();

        adminClient.hosted()
            .createOwner(owner);
        ProductDTO prod = this.createActiveProductGraph(adminClient);
        ProductDTO derivedProduct = prod.getDerivedProduct();
        ContentDTO content = prod.getProductContent()
            .iterator()
            .next()
            .getContent();
        // active subscription
        adminClient.hosted()
            .createSubscription(Subscriptions.random(owner, prod)
                .contractNumber("active-contract")
                .accountNumber("active-account"));
        ProductDTO futureProduct = this.createProductGraph(adminClient);
        ContentDTO futureContent = adminClient.hosted().createContent(Contents.random().arches("aarch64"));
        adminClient.hosted().addContentToProduct(futureProduct.getId(), futureContent.getId(), false);
        ProductDTO expiredProduct = this.createProductGraph(adminClient);
        // future subscription
        OffsetDateTime futureStart = OffsetDateTime.now()
            .plusYears(1);
        adminClient.hosted()
            .createSubscription(Subscriptions.random(owner, futureProduct)
                .contractNumber("future-contract")
                .accountNumber("future-account")
                .startDate(futureStart)
                .endDate(futureStart.plusYears(1)));
        OffsetDateTime expiredEnd = OffsetDateTime.now()
            .minusYears(1);
        adminClient.hosted()
            .createSubscription(Subscriptions.random(owner, expiredProduct)
                .contractNumber("expired-contract")
                .accountNumber("expired-account")
                .startDate(expiredEnd.minusYears(1))
                .endDate(expiredEnd));

        assertThatJob(adminClient.owners()
            .refreshPools(ownerKey, false))
            .terminates(adminClient)
            .isFinished();
        List<PoolDTO> pools = adminClient.owners()
            .listOwnerPools(ownerKey, true, false, null);

        assertEquals(2, pools.size());

        ConsumerDTO consumer = adminClient.consumers()
            .createConsumer(Consumers.random(owner, ConsumerTypes.Candlepin)
                .putFactsItem("distributor_version", "sat-6.19")
                .putFactsItem("uname.machine", "x86_64")
                .capabilities(Set.of(new CapabilityDTO().name("cert_v3"))));
        ApiClient consumerClient = ApiClients.ssl(consumer);

        ProductDTO expectedProduct = adminClient.ownerProducts()
            .getProductById(ownerKey, prod.getId());
        ProductDTO expectedFutureProduct = adminClient.ownerProducts()
            .getProductById(ownerKey, futureProduct.getId());
        ConsumerDTO expectedConsumer = adminClient.consumers()
            .getConsumer(consumer.getUuid());

        List<PoolDTO> expectedPools = adminClient.owners()
            .listOwnerPools(ownerKey, true, false, null);
        ProductDTO namespacedProduct = this.createNamespacedProductGraph(adminClient, ownerKey);
        PoolDTO namespacedPool = adminClient.owners()
            .createPool(ownerKey, Pools.randomUpstream(namespacedProduct));
        assertTrue(adminClient.owners()
            .listOwnerPools(ownerKey, true, false, null)
            .stream()
            .anyMatch(pool -> namespacedPool.getId()
                .equals(pool.getId())));
        OffsetDateTime exportStart = OffsetDateTime.now();
        File export = this.createExportAsync(consumerClient, consumer.getUuid());
        OffsetDateTime exportEnd = OffsetDateTime.now();

        try (FileSystem signedArchive = FileSystems.newFileSystem(URI.create("jar:" + export.toURI()), Map.of());
            FileSystem archive = FileSystems.newFileSystem(signedArchive.getPath(ExportUtil.EXPORT_NAME))) {
            JsonNode meta = this.readExportFile(archive, "meta.json");
            this.assertMeta(meta, exportStart, exportEnd, consumer.getUuid());
            Set<String> productFiles = this.assertProductFiles(archive, expectedProduct);
            productFiles.addAll(this.assertProductFiles(archive, expectedFutureProduct));
            this.assertDirectoryFiles(archive, "products", productFiles);
            this.assertProductFilesMissing(archive, expiredProduct);
            this.assertProductFilesMissing(archive, namespacedProduct);
            assertFalse(Files.exists(archive.getPath("subscriptions/" + namespacedPool.getId() + ".json")));
            JsonNode exportedRoot = this.readExportFile(archive, "products/" + prod.getId() + ".json");
            JsonNode exportedDerived = this.readExportFile(archive, "products/" + derivedProduct.getId() + ".json");
            this.assertField(exportedRoot.get("productContent")
                .get(content.getId()), "enabled", true);
            this.assertField(exportedDerived.get("productContent")
                .get(content.getId()), "enabled", false);
            this.assertDirectoryFiles(archive, "subscriptions", expectedPools.stream()
                .map(pool -> pool.getId() + ".json")
                .collect(Collectors.toSet()));
            this.assertDirectoryFiles(archive, "upstream_consumer", Set.of("consumer.json",
                consumer.getIdCert().getSerial().getId() + ".json"));
            this.assertConsumer(this.readExportFile(archive, "upstream_consumer/consumer.json"),
                expectedConsumer, meta.get("webAppPrefix"));
            this.assertIdentityCertificate(archive, expectedConsumer);
            for (PoolDTO pool : expectedPools) {
                this.assertSubscription(archive, pool);
            }

            Path certificateDirectory = archive.getPath("content_access_certificates");
            try (Stream<Path> certificates = Files.list(certificateDirectory)) {
                List<Path> certificatePaths = certificates.toList();
                assertEquals(1, certificatePaths.size());
                Path certificatePath = certificatePaths.get(0);
                assertTrue(certificatePath.getFileName().toString().matches("[0-9]+\\.json"));
                JsonNode exportedCertificate = this.mapper.readTree(Files.readString(certificatePath));
                String certificate = exportedCertificate.get("cert").asText();
                assertThatCert(X509Cert.from(certificate))
                        .hasEntitlementType("OrgLevel")
                        .hasVersion("3.4")
                        .extractingEntitlementPayload()
                        .containsOnly(contentUrl(ownerKey));

                assertEquals(certificatePath.getFileName().toString(),
                    exportedCertificate.get("serial").get("id").asText() + ".json");
                assertTrue(certificate.contains("-----BEGIN CERTIFICATE-----"));
                assertTrue(certificate.contains("-----BEGIN SIGNATURE-----"));
                assertTrue(exportedCertificate.get("key").asText().contains("-----BEGIN PRIVATE KEY-----"));
                String start = "-----BEGIN ENTITLEMENT DATA-----";
                String encoded = certificate.substring(certificate.indexOf(start) + start.length(),
                    certificate.indexOf("-----END ENTITLEMENT DATA-----"));
                byte[] compressed = Base64.getMimeDecoder().decode(encoded);
                try (InflaterInputStream data = new InflaterInputStream(new ByteArrayInputStream(compressed))) {
                    JsonNode payload = this.mapper.readTree(new String(data.readAllBytes(), StandardCharsets.UTF_8));
                    this.assertCertificateContent(payload, expectedProduct, expectedFutureProduct);
                }
            }
        }
    }

    private String contentUrl(String ownerKey) {
        return "/" + ownerKey;
    }

    private static Stream<CryptographicCapabilitiesDTO> capabilitiesSource() {
        return CryptoCapabilities.getSupportedCapabilities().stream();
    }

    private void assertCertificateContent(JsonNode payload, ProductDTO... products) {
        Map<String, ProductContentDTO> expected = new HashMap<>();
        for (ProductDTO product : products) {
            this.collectCertificateContent(product, expected);
        }

        JsonNode repositories = payload.get("products").get(0).get("content");
        assertEquals(expected.size(), repositories.size());
        Map<String, Boolean> actual = new HashMap<>();
        for (JsonNode repository : repositories) {
            String id = repository.get("id").asString();
            ProductContentDTO expectedEntry = expected.get(id);
            assertNotNull(expectedEntry, "Unexpected certificate content: " + id);
            ContentDTO content = expectedEntry.getContent();
            this.assertField(repository, "type", content.getType());
            this.assertField(repository, "name", content.getName());
            this.assertField(repository, "label", content.getLabel());
            this.assertField(repository, "vendor", content.getVendor());
            this.assertField(repository, "path", content.getContentUrl());
            this.assertOptionalCertificateField(repository, "gpg_url", content.getGpgUrl());
            this.assertOptionalCertificateField(repository, "metadata_expire", content.getMetadataExpire());
            List<String> tags = content.getRequiredTags() == null ? null :
                List.of(content.getRequiredTags().split(","));
            this.assertOptionalCertificateField(repository, "required_tags", tags);
            Set<String> arches = content.getArches() == null ? Set.of() :
                Set.of(content.getArches().split(","));
            assertEquals(arches, Set.of(this.mapper.convertValue(repository.get("arches"), String[].class)),
                "Architectures for certificate content " + id);
            // Enabled content omits the flag; disabled content explicitly sets it to false.
            JsonNode enabled = repository.get("enabled");
            if (enabled != null) {
                assertTrue(enabled.isBoolean());
            }
            actual.put(id, enabled == null || enabled.asBoolean());
        }
        Map<String, Boolean> expectedEnabled = expected.entrySet().stream()
            .collect(Collectors.toMap(Map.Entry::getKey, entry -> entry.getValue().getEnabled()));
        assertEquals(expectedEnabled, actual);
    }

    private void assertOptionalCertificateField(JsonNode actual, String field, Object expected) {
        if (expected == null) {
            assertFalse(actual.has(field), "Unexpected certificate content field: " + field);
        }
        else if (expected instanceof Long number) {
            JsonNode value = actual.get(field);
            assertNotNull(value, field);
            assertTrue(value.isIntegralNumber(), field);
            assertEquals(number.longValue(), value.asLong(), field);
        }
        else {
            this.assertField(actual, field, expected);
        }
    }

    private void collectCertificateContent(ProductDTO product, Map<String, ProductContentDTO> content) {
        for (ProductContentDTO entry : product.getProductContent()) {
            content.merge(entry.getContent().getId(), entry, (first, second) ->
                new ProductContentDTO().content(second.getContent())
                    .enabled(first.getEnabled() || second.getEnabled()));
        }
        if (product.getDerivedProduct() != null) {
            this.collectCertificateContent(product.getDerivedProduct(), content);
        }
        for (ProductDTO provided : product.getProvidedProducts()) {
            this.collectCertificateContent(provided, content);
        }
    }

    @Test
    public void shouldFirstV2ExportRevokeAllExistingEntitlementCertificates() throws Exception {
        ApiClient admin = ApiClients.admin();
        OwnerDTO owner = admin.owners().createOwner(Owners.random());
        ConsumerDTO consumer = admin.consumers().createConsumer(Consumers.random(owner, ConsumerTypes.Candlepin));
        ApiClient client = ApiClients.ssl(consumer);
        String uuid = consumer.getUuid();
        for (int i = 0; i < 2; i++) {
            ProductDTO product = admin.ownerProducts().createProduct(owner.getKey(), Products.random());
            PoolDTO pool = admin.owners().createPool(owner.getKey(), Pools.random(product));
            client.consumers().bindPool(uuid, pool.getId(), 1);
        }

        File v1 = client.consumers().exportData(uuid, null, null, null);
        v1.deleteOnExit();
        Set<Long> oldSerials = new HashSet<>();
        try (FileSystem outer = FileSystems.newFileSystem(v1.toPath());
            FileSystem inner = FileSystems.newFileSystem(outer.getPath(ExportUtil.EXPORT_NAME));
            Stream<Path> entries = Files.list(inner.getPath("export/entitlement_certificates"))) {
            for (Path entry : entries.toList()) {
                oldSerials.add(X509Cert.parseCertificate(Files.readString(entry)).getSerialNumber().longValueExact());
            }
        }
        assertThat(oldSerials).hasSize(2);
        ProductDTO extra = admin.ownerProducts().createProduct(owner.getKey(), Products.random());
        PoolDTO extraPool = admin.owners().createPool(owner.getKey(), Pools.random(extra));
        client.consumers().bindPool(uuid, extraPool.getId(), 1);
        List<Long> unexported = client.consumers()
            .getEntitlementCertificateSerials(uuid)
            .stream()
            .map(CertificateSerialDTO::getSerial)
            .filter(serial -> !oldSerials.contains(serial))
            .toList();
        assertThat(unexported).hasSize(1);
        oldSerials.add(unexported.getFirst());
        assertThat(admin.crl().getCurrentCrl()).doesNotContainAnyElementsOf(oldSerials);

        long firstSca = this.readScaSerial(this.createExportAsync(client, uuid));
        assertThat(admin.crl().getCurrentCrl()).containsAll(oldSerials).doesNotContain(firstSca);

        List<Long> regenerated = client.consumers()
            .getEntitlementCertificateSerials(uuid)
            .stream()
            .map(CertificateSerialDTO::getSerial)
            .toList();
        assertThat(regenerated).hasSize(3).doesNotContainAnyElementsOf(oldSerials);
        long secondSca = this.readScaSerial(this.createExportAsync(client, uuid));
        assertThat(admin.crl().getCurrentCrl())
            .contains(firstSca)
            .doesNotContain(secondSca)
            .doesNotContainAnyElementsOf(regenerated);
    }

    @Test
    public void shouldNextV2ExportRotateOnlyItsConsumersScaCertificate() throws Exception {
        ApiClient admin = ApiClients.admin();
        OwnerDTO owner = admin.owners().createOwner(Owners.randomSca());
        ConsumerDTO consumer = admin.consumers().createConsumer(Consumers.random(owner, ConsumerTypes.Candlepin));
        ConsumerDTO other = admin.consumers().createConsumer(Consumers.random(owner, ConsumerTypes.Candlepin));
        ApiClient client = ApiClients.ssl(consumer);

        long first = this.readScaSerial(this.createExportAsync(client, consumer.getUuid()));
        long otherSerial = this.readScaSerial(this.createExportAsync(ApiClients.ssl(other), other.getUuid()));
        assertThat(admin.crl().getCurrentCrl()).doesNotContain(first, otherSerial);

        long second = this.readScaSerial(this.createExportAsync(client, consumer.getUuid()));
        assertThat(second).isNotEqualTo(first);
        assertThat(admin.crl().getCurrentCrl()).contains(first).doesNotContain(second, otherSerial);
    }

    private long readScaSerial(File manifest) throws IOException {
        try (FileSystem outer = FileSystems.newFileSystem(manifest.toPath());
            FileSystem inner = FileSystems.newFileSystem(outer.getPath(ExportUtil.EXPORT_NAME));
            Stream<Path> entries = Files.list(inner.getPath("content_access_certificates"))) {
            List<Path> certificates = entries.toList();
            assertThat(certificates).hasSize(1);
            String pem = this.mapper.readTree(Files.readString(certificates.getFirst())).get("cert").asString();
            return X509Cert.parseCertificate(pem).getSerialNumber().longValueExact();
        }
    }

    @ParameterizedTest
    @MethodSource("capabilitiesSource")
    public void shouldExportSchemeAndSignManifest(CryptographicCapabilitiesDTO capabilities) throws Exception {
        ApiClient adminClient = ApiClients.admin();
        OwnerDTO owner = adminClient.owners().createOwner(Owners.randomSca());
        ConsumerDTO consumer = adminClient.consumers()
            .createConsumer(Consumers.random(owner, ConsumerTypes.Candlepin)
                .capabilities(Set.of(new CapabilityDTO().name("cert_v3")))
                .cryptographicCapabilities(capabilities));

        File export = this.createExportAsync(ApiClients.ssl(consumer), consumer.getUuid());

        try (FileSystem signedArchive = FileSystems.newFileSystem(export.toPath());
            FileSystem archive = FileSystems.newFileSystem(signedArchive.getPath(ExportUtil.EXPORT_NAME))) {
            JsonNode scheme = this.readExportFile(archive, "/" + ExportUtil.SCHEME_FILENAME);
            for (String field : List.of("name", "certificate", "key_algorithm", "signature_algorithm")) {
                assertTrue(scheme.hasNonNull(field), "Missing scheme field: " + field);
                assertFalse(scheme.get(field).asString().isBlank(), "Empty scheme field: " + field);
            }

            X509Certificate certificate = X509Cert.parseCertificate(
                Base64.getDecoder().decode(scheme.get("certificate").asString()));
            assertThatCert(new X509Cert(certificate))
                .usesKeyAlgorithmMatchingCapabilities(capabilities)
                .usesSignatureAlgorithmMatchingCapabilities(capabilities);

            Signature verifier = Signature.getInstance(scheme.get("signature_algorithm").asString());
            verifier.initVerify(certificate);
            verifier.update(Files.readAllBytes(signedArchive.getPath(ExportUtil.EXPORT_NAME)));
            assertTrue(verifier.verify(Files.readAllBytes(signedArchive.getPath(ExportUtil.SIGNATURE_FILENAME))));
        }
    }

    private ProductDTO createActiveProductGraph(ApiClient adminClient) {
        ProductDTO providedProduct = adminClient.hosted()
            .createProduct(Products.randomEng());
        ProductDTO derivedProduct = adminClient.hosted()
            .createProduct(Products.random());
        ProductDTO prod = adminClient.hosted()
            .createProduct(Products.random()
                .addAttributesItem(ProductAttributes.Arch.withValue("x86_64"))
                .addAttributesItem(ProductAttributes.Version.withValue("9.4"))
                .providedProducts(Set.of(providedProduct))
                .derivedProduct(derivedProduct)
                .branding(Set.of(Branding.build("Exported product", "OS", providedProduct))));
        ContentDTO content = adminClient.hosted()
            .createContent(Contents.random()
                .requiredTags("tag-one,tag-two")
                .releaseVer("9.4")
                .gpgUrl("https://example.com/export/RPM-GPG-KEY")
                .metadataExpire(3600L)
                .arches("x86_64,aarch64"));
        ContentDTO derivedContent = adminClient.hosted()
            .createContent(Contents.random());
        adminClient.hosted()
            .addContentToProduct(prod.getId(), content.getId(), true);
        adminClient.hosted()
            .addContentToProduct(derivedProduct.getId(), derivedContent.getId(), false);
        adminClient.hosted()
            .addContentToProduct(derivedProduct.getId(), content.getId(), false);
        return adminClient.hosted()
            .getProduct(prod.getId());
    }

    private ProductDTO createNamespacedProductGraph(ApiClient adminClient, String ownerKey) {
        ProductDTO provided = adminClient.ownerProducts()
            .createProduct(ownerKey, Products.randomEng());
        ProductDTO derived = adminClient.ownerProducts()
            .createProduct(ownerKey, Products.random());
        ProductDTO root = adminClient.ownerProducts()
            .createProduct(ownerKey, Products.random()
                .providedProducts(Set.of(provided))
                .derivedProduct(derived));
        for (ProductDTO product : List.of(root, derived, provided)) {
            ContentDTO content = adminClient.ownerContent()
                .createContent(ownerKey, Contents.random());
            adminClient.ownerProducts()
                .addContentToProduct(ownerKey, product.getId(), content.getId(), true);
        }
        return adminClient.ownerProducts()
            .getProductById(ownerKey, root.getId());
    }

    private ProductDTO createProductGraph(ApiClient adminClient) {
        ProductDTO provided = adminClient.hosted()
            .createProduct(Products.randomEng());
        ProductDTO derived = adminClient.hosted()
            .createProduct(Products.random());
        ProductDTO root = adminClient.hosted()
            .createProduct(Products.random()
                .providedProducts(Set.of(provided))
                .derivedProduct(derived));
        for (ProductDTO product : List.of(root, derived, provided)) {
            ContentDTO content = adminClient.hosted()
                .createContent(Contents.random());
            adminClient.hosted()
                .addContentToProduct(product.getId(), content.getId(), true);
        }
        return adminClient.hosted()
            .getProduct(root.getId());
    }

    private void assertProductFilesMissing(FileSystem archive, ProductDTO product) {
        String path = "products/" + product.getId() + ".json";
        assertFalse(Files.exists(archive.getPath(path)), () -> "Unexpected archive entry: " + path);
        if (product.getDerivedProduct() != null) {
            this.assertProductFilesMissing(archive, product.getDerivedProduct());
        }
        for (ProductDTO provided : product.getProvidedProducts()) {
            this.assertProductFilesMissing(archive, provided);
        }
    }

    private void assertSubscription(FileSystem archive, PoolDTO expected) throws IOException {
        JsonNode actual = this.readExportFile(archive, "subscriptions/" + expected.getId() + ".json");
        this.assertTimestampValues(actual, expected.getCreated(), expected.getUpdated());
        assertEquals(expected.getSubscriptionId(), actual.get("subscriptionId")
            .asString());
        assertEquals(expected.getProductId(), actual.get("productId")
            .asString());
        assertEquals(expected.getContractNumber(), actual.get("contractNumber")
            .asString());
        assertEquals(expected.getAccountNumber(), actual.get("accountNumber")
            .asString());
        this.assertDate(actual.get("startDate"), expected.getStartDate());
        this.assertDate(actual.get("endDate"), expected.getEndDate());
    }

    private void assertMeta(JsonNode actual, OffsetDateTime start, OffsetDateTime end,
        String consumerUuid) {
        this.assertField(actual, "manifestVersion", "2.0.0");
        StatusDTO status = ApiClients.noAuth().status().status();
        this.assertField(actual, "version", status.getVersion() + "-" + status.getRelease());
        this.assertField(actual, "principalName", consumerUuid);
        // V2 exports do not select a CDN.
        this.assertField(actual, "cdnLabel", null);
        assertTrue(actual.hasNonNull("webAppPrefix"));
        assertFalse(actual.get("webAppPrefix")
            .asString()
            .isBlank());
        Date created = this.mapper.convertValue(actual.get("created"), Date.class);
        assertNotNull(created);
        assertTrue(created.getTime() >= start.toInstant()
            .toEpochMilli());
        assertTrue(created.getTime() <= end.toInstant()
            .toEpochMilli());
    }

    private Set<String> assertProductFiles(FileSystem archive, ProductDTO expected) throws IOException {
        Set<String> productFiles = new HashSet<>();
        productFiles.add(expected.getId() + ".json");
        this.assertProduct(this.readExportFile(archive, "products/" + expected.getId() + ".json"), expected);
        if (expected.getDerivedProduct() != null) {
            productFiles.addAll(this.assertProductFiles(archive, expected.getDerivedProduct()));
        }
        for (ProductDTO provided : expected.getProvidedProducts()) {
            productFiles.addAll(this.assertProductFiles(archive, provided));
        }
        return productFiles;
    }

    private void assertDirectoryFiles(FileSystem archive, String directory, Set<String> expected) throws IOException {
        try (Stream<Path> entries = Files.list(archive.getPath(directory))) {
            Set<String> actual = entries.map(path -> path.getFileName()
                    .toString())
                .collect(Collectors.toSet());
            assertEquals(expected, actual, directory);
        }
    }

    private void assertProduct(JsonNode actual, ProductDTO expected) {
        assertNotNull(actual);
        this.assertTimestampValues(actual, expected.getCreated(), expected.getUpdated());
        this.assertField(actual, "id", expected.getId());
        this.assertField(actual, "name", expected.getName());
        this.assertField(actual, "attributes", expected.getAttributes()
            .stream()
            .collect(Collectors.toMap(attribute -> attribute.getName(), attribute -> attribute.getValue())));

        this.assertField(actual, "derivedProduct",
            expected.getDerivedProduct() == null ? null : expected.getDerivedProduct()
                .getId());
        JsonNode providedProducts = actual.get("providedProducts");
        assertNotNull(providedProducts);
        assertTrue(providedProducts.isArray());
        assertEquals(expected.getProvidedProducts()
            .size(), providedProducts.size());
        Set<String> actualProvided = new HashSet<>();
        for (JsonNode provided : providedProducts) {
            assertTrue(provided.isString());
            actualProvided.add(provided.asString());
        }
        Set<String> expectedProvided = expected.getProvidedProducts()
            .stream()
            .map(ProductDTO::getId)
            .collect(Collectors.toSet());
        assertEquals(expectedProvided, actualProvided);

        JsonNode content = actual.get("productContent");
        assertNotNull(content);
        assertEquals(expected.getProductContent()
            .size(), content.size());
        for (ProductContentDTO entry : expected.getProductContent()) {
            JsonNode actualContent = content.get(entry.getContent()
                .getId());
            this.assertContent(actualContent, entry.getContent());
            this.assertField(actualContent, "enabled", entry.getEnabled());
        }

        JsonNode brandings = actual.get("branding");
        assertNotNull(brandings);
        assertEquals(expected.getBranding()
            .size(), brandings.size());
        Map<String, BrandingDTO> expectedBranding = expected.getBranding()
            .stream()
            .collect(Collectors.toMap(BrandingDTO::getProductId, branding -> branding));
        for (JsonNode branding : brandings) {
            BrandingDTO expectedBrand = expectedBranding.get(branding.get("productId")
                .asString());
            assertNotNull(expectedBrand);
            assertTrue(branding.hasNonNull("id"));
            assertFalse(branding.get("id")
                .asString()
                .isBlank());
            this.assertField(branding, "productId", expectedBrand.getProductId());
            this.assertField(branding, "name", expectedBrand.getName());
            this.assertField(branding, "type", expectedBrand.getType());
            this.assertTimestampValues(branding, expectedBrand.getCreated(), expectedBrand.getUpdated());
        }
    }

    private void assertContent(JsonNode actual, ContentDTO expected) {
        assertNotNull(actual);
        this.assertTimestampValues(actual, expected.getCreated(), expected.getUpdated());
        this.assertField(actual, "id", expected.getId());
        this.assertField(actual, "type", expected.getType());
        this.assertField(actual, "label", expected.getLabel());
        this.assertField(actual, "name", expected.getName());
        this.assertField(actual, "vendor", expected.getVendor());
        this.assertField(actual, "contentUrl", expected.getContentUrl());
        this.assertField(actual, "requiredTags", expected.getRequiredTags());
        this.assertField(actual, "releaseVer", expected.getReleaseVer());
        this.assertField(actual, "gpgUrl", expected.getGpgUrl());
        this.assertField(actual, "arches", expected.getArches());
    }

    private void assertIdentityCertificate(FileSystem archive, ConsumerDTO consumer) throws IOException {
        JsonNode identityCertificate = this.readExportFile(archive, "upstream_consumer/" +
            consumer.getIdCert().getSerial().getId() + ".json");
        this.assertField(identityCertificate, "id", consumer.getIdCert().getId());
        this.assertField(identityCertificate, "cert", consumer.getIdCert().getCert());
        this.assertField(identityCertificate, "key", consumer.getIdCert().getKey());
        this.assertField(identityCertificate.get("serial"), "id", consumer.getIdCert().getSerial().getId());
        this.assertDate(identityCertificate.get("serial").get("expiration"),
            consumer.getIdCert().getSerial().getExpiration());
    }

    private void assertConsumer(JsonNode actual, ConsumerDTO expected, JsonNode webAppPrefix) {
        this.assertTimestampValues(actual, expected.getCreated(), expected.getUpdated());
        this.assertField(actual, "uuid", expected.getUuid());
        this.assertField(actual, "name", expected.getName());
        this.assertField(actual, "ownerId", expected.getOwner()
            .getId());
        this.assertField(actual, "urlWeb", webAppPrefix.asString());
        assertTrue(actual.hasNonNull("urlApi"));
        assertFalse(actual.get("urlApi")
            .asString()
            .isBlank());
        JsonNode type = actual.get("type");
        assertNotNull(type);
        this.assertField(type, "id", expected.getType()
            .getId());
        this.assertField(type, "label", expected.getType()
            .getLabel());
        // Built-in consumer types may not have source timestamps.
        this.assertTimestampValues(type, expected.getType()
            .getCreated(), expected.getType()
            .getUpdated());
    }

    private void assertTimestampValues(JsonNode actual, OffsetDateTime created, OffsetDateTime updated) {
        assertAll("Timestamps for " + actual,
            () -> this.assertDate(actual.get("created"), created),
            () -> this.assertDate(actual.get("updated"), updated));
    }

    private void assertDate(JsonNode actual, OffsetDateTime expected) {
        assertNotNull(actual);
        if (expected == null) {
            assertTrue(actual.isNull());
        }
        else {
            Date date = this.mapper.convertValue(actual, Date.class);
            assertNotNull(date);
            // The REST API exposes seconds, while manifest timestamps retain milliseconds.
            assertEquals(expected.toEpochSecond(), date.toInstant()
                .getEpochSecond());
        }
    }

    private void assertField(JsonNode actual, String field, Object expected) {
        JsonNode expectedValue = this.mapper.valueToTree(expected);
        assertEquals(expectedValue, actual.get(field), field);
    }

    @Test
    @OnlyInHosted
    @OnlyWithCapability("cloud_registration")
    public void shouldNotExportAnonymousManifestWithAnonymousToken() {
        ApiClient adminClient = ApiClients.admin();
        OwnerDTO owner = adminClient.owners()
            .createOwner(Owners.random());
        adminClient.hosted()
            .createOwner(owner);
        String accountId = StringUtil.random("cloud-account-id-");
        String instanceId = StringUtil.random("cloud-instance-id-");
        String offerId = StringUtil.random("cloud-offer-");

        ProductDTO product1 = adminClient.hosted()
            .createProduct(Products.random());
        ContentDTO content1 = adminClient.hosted()
            .createContent(Contents.random());
        ContentDTO content2 = adminClient.hosted()
            .createContent(Contents.random());
        adminClient.hosted()
            .addContentToProduct(product1.getId(), content1.getId(), true);
        adminClient.hosted()
            .addContentToProduct(product1.getId(), content2.getId(), true);

        ProductDTO product2 = adminClient.hosted()
            .createProduct(Products.random());
        ContentDTO content3 = adminClient.hosted()
            .createContent(Contents.random());
        adminClient.hosted()
            .addContentToProduct(product2.getId(), content3.getId(), true);

        adminClient.hosted()
            .associateProductIdsToCloudOffer(offerId, List.of(product1.getId(), product2.getId()));
        adminClient.hosted()
            .associateOwnerToCloudAccount(accountId, owner.getKey());

        CloudAuthenticationResultDTO result = ApiClients.noAuth()
            .cloudAuthorization()
            .cloudAuthorizeV2(accountId, instanceId, offerId, "test-type", "");

        Response response = Request.from(ApiClients.bearerToken(result.getToken()))
            .setPath("/v2/consumers/{consumer_uuid}/export")
            .setPathParam("consumer_uuid", result.getAnonymousConsumerUuid())
            .setMethod(Request.Method.POST)
            .addHeader("accept", "application/json")
            .execute();

        assertEquals(404, response.getCode());
    }

    private JsonNode readExportFile(FileSystem archive, String path) throws IOException {
        Path contentPath = archive.getPath(path);
        assertTrue(Files.exists(contentPath), () -> "Missing archive entry: " + path);
        try (BufferedReader reader = Files.newBufferedReader(contentPath)) {
            return this.mapper.readTree(reader);
        }
    }

    private File createExportAsync(ApiClient apiClient, String consumerUuid)
        throws ApiException {
        AsyncJobStatusDTO jobStatus = apiClient.consumers()
            .exportDataAsyncV2(consumerUuid);
        jobStatus = apiClient.jobs()
            .waitForJob(jobStatus.getId());
        if (!jobStatus.getState()
            .equals("FINISHED")) {
            throw new ApiException("Unable to create export: job " + jobStatus.getId() +
                " ended with state " + jobStatus.getState() + ", result: " + jobStatus.getResultData());
        }

        ExportResultDTO result = ApiClient.MAPPER
            .convertValue(jobStatus.getResultData(), ExportResultDTO.class);
        assertNotNull(result);
        assertNotNull(result.getExportId());

        File export = apiClient.consumers()
            .downloadExistingExport(consumerUuid, result.getExportId());
        export.deleteOnExit();

        return export;
    }
}
