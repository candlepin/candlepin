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

package org.candlepin.spec.imports;

import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.InstanceOfAssertFactories.collection;
import static org.candlepin.spec.bootstrap.assertions.JobStatusAssert.assertThatJob;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import org.candlepin.dto.api.client.v1.AsyncJobStatusDTO;
import org.candlepin.dto.api.client.v1.BrandingDTO;
import org.candlepin.dto.api.client.v1.CdnDTO;
import org.candlepin.dto.api.client.v1.ContentDTO;
import org.candlepin.dto.api.client.v1.CryptographicCapabilitiesDTO;
import org.candlepin.dto.api.client.v1.ImportRecordDTO;
import org.candlepin.dto.api.client.v1.ImportUpstreamConsumerDTO;
import org.candlepin.dto.api.client.v1.OwnerDTO;
import org.candlepin.dto.api.client.v1.PoolDTO;
import org.candlepin.dto.api.client.v1.ProductContentDTO;
import org.candlepin.dto.api.client.v1.ProductDTO;
import org.candlepin.dto.api.client.v1.ProvidedProductDTO;
import org.candlepin.dto.api.client.v1.SubscriptionDTO;
import org.candlepin.dto.api.client.v1.UpstreamConsumerDTO;
import org.candlepin.dto.api.client.v1.UpstreamConsumerDTOArrayElement;
import org.candlepin.spec.bootstrap.assertions.CandlepinMode;
import org.candlepin.spec.bootstrap.assertions.OnlyInStandalone;
import org.candlepin.spec.bootstrap.client.ApiClient;
import org.candlepin.spec.bootstrap.client.ApiClients;
import org.candlepin.spec.bootstrap.client.SpecTest;
import org.candlepin.spec.bootstrap.data.builder.Branding;
import org.candlepin.spec.bootstrap.data.builder.Cdns;
import org.candlepin.spec.bootstrap.data.builder.Contents;
import org.candlepin.spec.bootstrap.data.builder.CryptoCapabilities;
import org.candlepin.spec.bootstrap.data.builder.ExportGenerator;
import org.candlepin.spec.bootstrap.data.builder.Owners;
import org.candlepin.spec.bootstrap.data.builder.Pools;
import org.candlepin.spec.bootstrap.data.builder.ProductAttributes;
import org.candlepin.spec.bootstrap.data.builder.Products;
import org.candlepin.spec.bootstrap.data.builder.Subscriptions;
import org.candlepin.spec.bootstrap.data.util.ExportUtil;
import org.candlepin.spec.bootstrap.data.util.StringUtil;

import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x509.SubjectPublicKeyInfo;
import org.bouncycastle.cert.X509v3CertificateBuilder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.openssl.jcajce.JcaPEMWriter;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.StringWriter;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Security;
import java.security.Signature;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collection;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * End-to-end spec tests for Manifest V2 import
 */
@SpecTest
@OnlyInStandalone
public class ImportV2SpecTest {
    private static final String RECORD_CLEANER_JOB_KEY = "ImportRecordCleanerJob";

    static {
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
    }

    @TempDir
    private Path directory;

    private final ObjectMapper mapper = new ObjectMapper();

    private static Stream<Arguments> capabilitiesSource() {
        return CryptoCapabilities.getSupportedCapabilities()
            .stream()
            .map(Arguments::of);
    }

    private AsyncJobStatusDTO importAsync(ApiClient client, OwnerDTO owner, File manifest, String... force) {
        List<String> forced = force != null ? Arrays.asList(force) : List.of();
        AsyncJobStatusDTO job = client.owners().importManifestAsync(owner.getKey(), forced, manifest);
        return client.jobs().waitForJob(job);
    }

    private ProductDTO addContentToProduct(ProductDTO product, ContentDTO... contents) {
        for (ContentDTO content : contents) {
            product.addProductContentItem(new ProductContentDTO().content(content).enabled(true));
        }
        return product;
    }

    @ParameterizedTest
    @CsvSource({
        "2.0.0, Missing or empty v2 signing material",
        "3.0.0, Missing or empty v2 signing material"
    })
    public void rejectsUnsignedManifestAtSignatureCheckBeforeReadingMeta(String version, String message)
        throws Exception {
        ApiClient client = ApiClients.admin();
        OwnerDTO owner = client.owners().createOwner(Owners.randomSca());
        Path archive = this.directory.resolve("manifest.zip");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(archive))) {
            zip.putNextEntry(new ZipEntry("meta.json"));
            zip.write(("{\"manifestVersion\":\"" + version + "\",\"version\":\"6.0.0\"}")
                .getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        AsyncJobStatusDTO job = this.importAsync(client, owner, archive.toFile());
        assertThatJob(job).isFailed().contains(message);
        assertThat(client.owners().getOwner(owner.getKey()).getUpstreamConsumer()).isNull();
        assertThat(client.pools().listPoolsByOwner(owner.getId())).isEmpty();
        assertThat(client.owners().getImports(owner.getKey()))
            .anySatisfy(record -> {
                assertThat(record.getStatus()).isEqualTo("FAILURE");
                assertThat(record.getStatusMessage()).contains(message);
            });
    }

    @ParameterizedTest
    @CsvSource({
        "'{\"manifestVersion\":\"3.0.0\",\"version\":\"6.0.0\"}', Unsupported manifest format version",
        "'{\"version\":\"6.0.0\"}', Expected a version 2 manifest"
    })
    public void rejectsSignedNonV2OrUnsupportedVersionAfterSignatureCheck(String metaJson, String message)
        throws Exception {
        ApiClient client = ApiClients.admin();
        OwnerDTO owner = client.owners().createOwner(Owners.randomSca());
        File archive = this.createSignedArchiveWithMeta("bad-version.zip", metaJson);

        AsyncJobStatusDTO job = this.importAsync(client, owner, archive, "UNTRUSTED_SIGNING_CERTIFICATE");
        assertThatJob(job).isFailed().contains(message);
        assertThat(client.owners().getOwner(owner.getKey()).getUpstreamConsumer()).isNull();
        assertThat(client.pools().listPoolsByOwner(owner.getId())).isEmpty();
        assertThat(client.owners().getImports(owner.getKey()))
            .anySatisfy(record -> {
                assertThat(record.getStatus()).isEqualTo("FAILURE");
                assertThat(record.getStatusMessage()).contains(message);
            });
    }

    @ParameterizedTest(name = "[{index}] CryptographicCapabilitiesDTO")
    @MethodSource("capabilitiesSource")
    public void shouldCreatePoolsAndImportProductsContentBrandingAndRecords(
        CryptographicCapabilitiesDTO capabilities) throws Exception {
        assumeTrue(CandlepinMode::hasManifestGenTestExtension);

        ApiClient client = ApiClients.admin();
        OwnerDTO owner = client.owners().createOwner(Owners.random());

        ProductDTO derivedProvidedProduct = this.addContentToProduct(Products.random(), this.createArchContent());
        ProductDTO derivedProduct = this.addContentToProduct(
            Products.random().providedProducts(Set.of(derivedProvidedProduct)), this.createArchContent());
        ProductDTO providedProduct = this.addContentToProduct(Products.randomEng(), this.createArchContent());
        BrandingDTO branding = Branding.random(providedProduct);
        ContentDTO rootContent = this.createArchContent();
        ProductDTO product = this.addContentToProduct(Products.random()
            .multiplier(2L)
            .addAttributesItem(ProductAttributes.Arch.withValue("x86_64"))
            .derivedProduct(derivedProduct)
            .providedProducts(Set.of(providedProduct))
            .branding(Set.of(branding)), rootContent);

        SubscriptionDTO sub = Subscriptions.random().product(product);
        File manifest = new ExportGenerator()
            .usingCryptographicCapabilities(capabilities)
            .addSubscription(sub)
            .exportV2();

        long exportedIdSerial = this.readExportedIdentitySerial(manifest);

        AsyncJobStatusDTO job = this.importAsync(client, owner, manifest);
        assertThatJob(job).isFinished().contains("SUCCESS").doesNotContain("_WITH_WARNING");

        OwnerDTO updatedOwner = client.owners().getOwner(owner.getKey());
        assertThat(updatedOwner.getContentAccessMode()).isEqualTo("org_environment");
        UpstreamConsumerDTO upstream = updatedOwner.getUpstreamConsumer();
        assertThat(upstream)
            .isNotNull()
            .extracting(UpstreamConsumerDTO::getUuid, UpstreamConsumerDTO::getApiUrl, UpstreamConsumerDTO::getWebUrl)
            .doesNotContainNull();
        assertThat(upstream.getIdCert().getSerial().getId()).isEqualTo(exportedIdSerial);
        assertThat(client.owners().getUpstreamConsumers(owner.getKey()))
            .singleElement()
            .returns(upstream.getUuid(), UpstreamConsumerDTOArrayElement::getUuid)
            .returns(upstream.getApiUrl(), UpstreamConsumerDTOArrayElement::getApiUrl);

        List<PoolDTO> pools = client.pools().listPoolsByOwner(owner.getId());
        assertThat(pools).singleElement()
            .returns(sub.getId(), PoolDTO::getUpstreamPoolId)
            .returns(-1L, PoolDTO::getQuantity)
            .returns(derivedProduct.getId(), PoolDTO::getDerivedProductId);
        assertThat(pools.get(0).getProvidedProducts())
            .singleElement()
            .returns(providedProduct.getId(), ProvidedProductDTO::getProductId);
        assertThat(pools.get(0).getDerivedProvidedProducts())
            .singleElement()
            .returns(derivedProvidedProduct.getId(), ProvidedProductDTO::getProductId);
        assertThat(pools.get(0).getBranding())
            .singleElement()
            .returns(branding.getName(), BrandingDTO::getName)
            .returns(branding.getProductId(), BrandingDTO::getProductId)
            .returns(branding.getType(), BrandingDTO::getType);

        List<String> cids = Stream.of(providedProduct, derivedProvidedProduct, derivedProduct, product)
            .map(ProductDTO::getProductContent)
            .flatMap(Collection::stream)
            .map(ProductContentDTO::getContent)
            .map(ContentDTO::getId)
            .toList();
        List<ContentDTO> contents = client.ownerContent()
            .getContentsByOwner(owner.getKey(), cids, List.of(), null, null);
        assertThat(contents).hasSize(4)
            .allSatisfy(c -> {
                assertThat(c.getMetadataExpire()).isEqualTo(1L);
                assertThat(c.getArches()).isEqualTo("i386,x86_64");
            });

        assertThat(client.owners().getImports(owner.getKey()))
            .singleElement()
            .returns("SUCCESS", ImportRecordDTO::getStatus)
            .returns("admin", ImportRecordDTO::getGeneratedBy)
            .returns(manifest.getName(), ImportRecordDTO::getFileName)
            .satisfies(record -> {
                assertThat(record.getGeneratedDate()).isNotNull();
                assertThat(record.getUpstreamConsumer())
                    .isNotNull()
                    .returns(upstream.getUuid(), ImportUpstreamConsumerDTO::getUuid)
                    .returns(upstream.getName(), ImportUpstreamConsumerDTO::getName)
                    .returns(owner.getId(), ImportUpstreamConsumerDTO::getOwnerId);
            });
    }

    @Test
    public void shouldNotRemoveCustomPoolsDuringImport() throws Exception {
        assumeTrue(CandlepinMode::hasManifestGenTestExtension);

        ApiClient client = ApiClients.admin();
        OwnerDTO owner = client.owners().createOwner(Owners.random());

        ProductDTO customProduct1 = client.ownerProducts().createProduct(owner.getKey(), Products.random());
        ProductDTO customProduct2 = client.ownerProducts().createProduct(owner.getKey(), Products.random());
        PoolDTO customPool1 = client.owners().createPool(owner.getKey(), Pools.random(customProduct1));
        PoolDTO customPool2 = client.owners().createPool(owner.getKey(), Pools.random(customProduct2));

        File manifest = new ExportGenerator().addProduct(Products.random()).exportV2();
        assertThatJob(this.importAsync(client, owner, manifest))
            .isFinished()
            .contains("SUCCESS")
            .doesNotContain("_WITH_WARNING");

        assertThat(client.pools().listPoolsByOwner(owner.getId()))
            .hasSizeGreaterThan(2)
            .map(PoolDTO::getId)
            .contains(customPool1.getId(), customPool2.getId());
    }

    @Test
    public void shouldWarnAboutNoActiveSubscriptionsOnEmptyExport() throws Exception {
        assumeTrue(CandlepinMode::hasManifestGenTestExtension);

        ApiClient client = ApiClients.admin();
        OwnerDTO owner = client.owners().createOwner(Owners.random());
        File manifest = new ExportGenerator().exportV2();

        assertThatJob(this.importAsync(client, owner, manifest))
            .isFinished()
            .contains("SUCCESS_WITH_WARNING")
            .contains("No active subscriptions found in the file");
        assertThat(client.pools().listPoolsByOwner(owner.getId())).isEmpty();
        assertThat(client.owners().getOwnerSubscriptions(owner.getKey())).isEmpty();
    }

    @Test
    public void shouldNotContainBrandingWhenNoBrandingProvided() throws Exception {
        assumeTrue(CandlepinMode::hasManifestGenTestExtension);

        ApiClient client = ApiClients.admin();
        OwnerDTO owner = client.owners().createOwner(Owners.random());
        File manifest = new ExportGenerator().addProduct(Products.random()).exportV2();

        assertThatJob(this.importAsync(client, owner, manifest)).isFinished().contains("SUCCESS");
        assertThat(client.pools().listPoolsByOwner(owner.getId()))
            .singleElement()
            .extracting(PoolDTO::getBranding, as(collection(BrandingDTO.class)))
            .isEmpty();
    }

    @Test
    public void shouldPopulateSubscriptionsWithCdnDetailsWhenCdnLabelIsPresent() throws Exception {
        ApiClient client = ApiClients.admin();
        OwnerDTO owner = client.owners().createOwner(Owners.randomSca());
        CdnDTO cdn = client.cdns().createCdn(Cdns.random());

        String upstreamUuid = StringUtil.random("upstream-cdn-");
        String prodId = StringUtil.random("prod-cdn-");
        String poolId = StringUtil.random("pool-cdn-");
        long idSerial = ThreadLocalRandom.current().nextLong(100_000_000L, 900_000_000L);

        File manifest = this.createSignedV2Archive("cdn-manifest.zip", upstreamUuid, Instant.now(),
            cdn.getLabel(), idSerial, idSerial + 1L,
            Map.of(prodId, this.productMap(prodId, "CDN Product", null, List.of(), Map.of())),
            Map.of(poolId, this.subscriptionMap("sub-cdn", prodId, "contract-cdn", "account-cdn")));

        AsyncJobStatusDTO job = this.importAsync(client, owner, manifest, "UNTRUSTED_SIGNING_CERTIFICATE");
        assertThatJob(job).isFinished().contains("SUCCESS");

        List<SubscriptionDTO> subscriptions = client.owners().getOwnerSubscriptions(owner.getKey());
        assertThat(subscriptions)
            .singleElement()
            .extracting(SubscriptionDTO::getCdn)
            .isEqualTo(cdn);
    }

    @Test
    public void shouldPurgeImportRecords() throws Exception {
        assumeTrue(CandlepinMode::hasManifestGenTestExtension);

        ApiClient client = ApiClients.admin();
        OwnerDTO owner = client.owners().createOwner(Owners.random());
        File manifest = new ExportGenerator().addProduct(Products.random()).exportV2();

        int recordsRetained = 10;
        int totalImports = 12;
        for (int i = 0; i < totalImports; i++) {
            assertThatJob(this.importAsync(client, owner, manifest, "MANIFEST_SAME"))
                .isFinished()
                .contains("SUCCESS");
        }

        assertThat(client.owners().getImports(owner.getKey())).hasSize(totalImports);
        AsyncJobStatusDTO cleanerJob = client.jobs().scheduleJob(RECORD_CLEANER_JOB_KEY);
        assertThatJob(client.jobs().waitForJob(cleanerJob.getId())).isFinished();
        assertThat(client.owners().getImports(owner.getKey())).hasSize(recordsRetained);
    }

    @Test
    public void shouldUpdateProductsContentAndReconcilePoolsOnReimport() throws Exception {
        ApiClient client = ApiClients.admin();
        OwnerDTO owner = client.owners().createOwner(Owners.randomSca());

        ProductDTO customProduct = client.ownerProducts().createProduct(owner.getKey(), Products.random());
        PoolDTO customPool = client.owners().createPool(owner.getKey(), Pools.random(customProduct));

        String upstreamUuid = StringUtil.random("upstream-v2-");
        String contentId = StringUtil.random("content-v2-");
        String providedProdId = StringUtil.random("provided-v2-");
        String derivedProdId = StringUtil.random("derived-v2-");
        String rootProd1Id = StringUtil.random("root1-v2-");
        String rootProd2Id = StringUtil.random("root2-v2-");
        String upstreamPool1Id = StringUtil.random("upool1-");
        String upstreamPool2Id = StringUtil.random("upool2-");
        String upstreamPool3Id = StringUtil.random("upool3-");

        long idSerial1 = ThreadLocalRandom.current().nextLong(100_000_000L, 900_000_000L);
        Instant firstCreated = Instant.now().minus(2, ChronoUnit.HOURS);

        Map<String, Object> products1 = Map.of(
            providedProdId, this.productMap(providedProdId, "Provided V2", null, List.of(), Map.of()),
            derivedProdId, this.productMap(derivedProdId, "Derived V2", null, List.of(), Map.of()),
            rootProd1Id, this.productMap(rootProd1Id, "Root 1 V2", derivedProdId, List.of(providedProdId),
                Map.of(contentId, this.contentMap(contentId, "tag1,tag2"))),
            rootProd2Id, this.productMap(rootProd2Id, "Root 2 V2", null, List.of(), Map.of())
        );
        Map<String, Object> subs1 = Map.of(
            upstreamPool1Id, this.subscriptionMap("sub-1", rootProd1Id, "contract-1", "account-1"),
            upstreamPool2Id, this.subscriptionMap("sub-2", rootProd2Id, "contract-2", "account-2")
        );

        File manifest1 = this.createSignedV2Archive("manifest1.zip", upstreamUuid, firstCreated,
            null, idSerial1, idSerial1 + 1L, products1, subs1);

        assertThatJob(this.importAsync(client, owner, manifest1, "UNTRUSTED_SIGNING_CERTIFICATE"))
            .isFinished()
            .contains("SUCCESS")
            .doesNotContain("_WITH_WARNING");

        List<PoolDTO> poolsAfterFirst = client.pools().listPoolsByOwner(owner.getId());
        assertThat(poolsAfterFirst).hasSize(3).map(PoolDTO::getId).contains(customPool.getId());
        PoolDTO importedPool1 = poolsAfterFirst.stream()
            .filter(p -> upstreamPool1Id.equals(p.getUpstreamPoolId()))
            .findFirst()
            .orElseThrow();
        assertThat(client.ownerContent().getContentById(owner.getKey(), contentId).getRequiredTags())
            .isEqualTo("tag1,tag2");

        // Re-import with updated product name, updated content tags, removed pool2, and two pools sharing subId
        long idSerial2 = idSerial1 + 2L;
        Map<String, Object> products2 = Map.of(
            providedProdId, this.productMap(providedProdId, "Provided V2", null, List.of(), Map.of()),
            derivedProdId, this.productMap(derivedProdId, "Derived V2", null, List.of(), Map.of()),
            rootProd1Id, this.productMap(rootProd1Id, "Root 1 V2 Updated", derivedProdId, List.of(providedProdId),
                Map.of(contentId, this.contentMap(contentId, "tagA,tagB")))
        );
        Map<String, Object> subs2 = Map.of(
            upstreamPool1Id, this.subscriptionMap("shared-sub", rootProd1Id, "contract-1-upd", "account-1"),
            upstreamPool3Id, this.subscriptionMap("shared-sub", rootProd1Id, "contract-3", "account-1")
        );
        File manifest2 = this.createSignedV2Archive("manifest2.zip", upstreamUuid,
            Instant.now().minus(1, ChronoUnit.HOURS), null, idSerial2, idSerial1 + 3L, products2, subs2);

        assertThatJob(this.importAsync(client, owner, manifest2, "UNTRUSTED_SIGNING_CERTIFICATE"))
            .isFinished()
            .contains("SUCCESS");

        List<PoolDTO> poolsAfterSecond = client.pools().listPoolsByOwner(owner.getId());
        assertThat(poolsAfterSecond).hasSize(3).map(PoolDTO::getId).contains(customPool.getId());
        PoolDTO reconciledPool1 = poolsAfterSecond.stream()
            .filter(p -> upstreamPool1Id.equals(p.getUpstreamPoolId()))
            .findFirst()
            .orElseThrow();
        PoolDTO newPool3 = poolsAfterSecond.stream()
            .filter(p -> upstreamPool3Id.equals(p.getUpstreamPoolId()))
            .findFirst()
            .orElseThrow();
        assertThat(reconciledPool1.getSubscriptionId()).isEqualTo(importedPool1.getSubscriptionId());
        assertThat(reconciledPool1.getContractNumber()).isEqualTo("contract-1-upd");
        assertNotEquals(reconciledPool1.getSubscriptionId(), newPool3.getSubscriptionId());
        assertThat(client.ownerProducts().getProductById(owner.getKey(), rootProd1Id).getName())
            .isEqualTo("Root 1 V2 Updated");
        assertThat(client.ownerContent().getContentById(owner.getKey(), contentId).getRequiredTags())
            .isEqualTo("tagA,tagB");
        assertThat(client.owners().getOwner(owner.getKey()).getUpstreamConsumer().getIdCert().getSerial().getId())
            .isEqualTo(idSerial2);
    }

    @Test
    public void shouldRemoveDerivedPoolWhenParentPoolIsAbsentFromV2Manifest() throws Exception {
        assumeTrue(CandlepinMode::hasManifestGenTestExtension);

        ApiClient client = ApiClients.admin();
        OwnerDTO owner = client.owners().createOwner(Owners.random());

        ProductDTO productDc = Products.random()
            .addAttributesItem(ProductAttributes.Arch.withValue("x86_64"))
            .addAttributesItem(ProductAttributes.StackingId.withValue("stack-dc-v2"));
        ProductDTO productVdc = Products.random()
            .derivedProduct(productDc)
            .addAttributesItem(ProductAttributes.Arch.withValue("x86_64"))
            .addAttributesItem(ProductAttributes.StackingId.withValue("stack-vdc-v2"))
            .addAttributesItem(ProductAttributes.VirtualLimit.withValue("unlimited"));

        ExportGenerator generator = new ExportGenerator().addProduct(productVdc);
        assertThatJob(this.importAsync(client, owner, generator.exportV2()))
            .isFinished()
            .contains("SUCCESS");

        assertThat(client.pools().listPoolsByProduct(owner.getId(), productVdc.getId()))
            .singleElement()
            .returns("NORMAL", PoolDTO::getType);
        assertThat(client.pools().listPoolsByProduct(owner.getId(), productDc.getId()))
            .singleElement()
            .returns("UNMAPPED_GUEST", PoolDTO::getType);

        ProductDTO simpleProduct = Products.random();
        File updatedManifest = generator.clear().addProduct(simpleProduct).exportV2();
        assertThatJob(this.importAsync(client, owner, updatedManifest))
            .isFinished()
            .contains("SUCCESS");

        assertThat(client.pools().listPoolsByOwner(owner.getId()))
            .singleElement()
            .returns(simpleProduct.getId(), PoolDTO::getProductId);
    }

    @Test
    public void shouldWarnOnEmptyAndInactiveSubscriptionsAndRemoveImportedPoolsOnEmptyReimport()
        throws Exception {
        ApiClient client = ApiClients.admin();
        OwnerDTO owner = client.owners().createOwner(Owners.randomSca());

        String upstreamUuid = StringUtil.random("upstream-warn-");
        String prodId = StringUtil.random("prod-warn-");
        String activePoolId = StringUtil.random("pool-active-");
        String expiredPoolId = StringUtil.random("pool-expired-");
        long idSerial = ThreadLocalRandom.current().nextLong(100_000_000L, 900_000_000L);

        Date pastStart = Date.from(Instant.now().minus(30, ChronoUnit.DAYS));
        Date pastEnd = Date.from(Instant.now().minus(1, ChronoUnit.DAYS));
        Map<String, Object> expiredSub = Map.of(
            "subscriptionId", "sub-expired",
            "productId", prodId,
            "contractNumber", "contract-exp",
            "accountNumber", "account-exp",
            "startDate", pastStart,
            "endDate", pastEnd,
            "created", pastStart,
            "updated", pastStart
        );

        File manifestWithExpired = this.createSignedV2Archive("warn-expired.zip", upstreamUuid,
            Instant.now().minus(1, ChronoUnit.HOURS), null, idSerial, idSerial + 1L,
            Map.of(prodId, this.productMap(prodId, "Warn Product", null, List.of(), Map.of())),
            Map.of(activePoolId, this.subscriptionMap("sub-active", prodId, "c1", "a1"),
                expiredPoolId, expiredSub));

        AsyncJobStatusDTO job1 = this.importAsync(
            client, owner, manifestWithExpired, "UNTRUSTED_SIGNING_CERTIFICATE");
        assertThatJob(job1)
            .isFinished()
            .contains("SUCCESS_WITH_WARNING")
            .contains("One or more inactive subscriptions found in the file");
        assertThat(client.pools().listPoolsByOwner(owner.getId())).hasSize(1);

        // Re-import empty manifest: warns about no active subscriptions and removes imported pools
        File emptyManifest = this.createSignedV2Archive("warn-empty.zip", upstreamUuid,
            Instant.now(), null, idSerial + 2L, idSerial + 3L, Map.of(), Map.of());

        AsyncJobStatusDTO job2 = this.importAsync(
            client, owner, emptyManifest, "UNTRUSTED_SIGNING_CERTIFICATE");
        assertThatJob(job2)
            .isFinished()
            .contains("SUCCESS_WITH_WARNING")
            .contains("No active subscriptions found in the file");
        assertThat(client.pools().listPoolsByOwner(owner.getId())).isEmpty();
        assertThat(client.owners().getOwnerSubscriptions(owner.getKey())).isEmpty();
    }

    @Test
    public void shouldEnforceDuplicateOldAndDistributorConflictsAndOverrides() throws Exception {
        ApiClient client = ApiClients.admin();
        OwnerDTO owner1 = client.owners().createOwner(Owners.randomSca());
        OwnerDTO owner2 = client.owners().createOwner(Owners.randomSca());

        String upstreamUuid1 = StringUtil.random("upstream-c1-");
        String upstreamUuid2 = StringUtil.random("upstream-c2-");
        String prodId = StringUtil.random("prod-conflict-");
        String poolId = StringUtil.random("pool-conflict-");
        long serialBase = ThreadLocalRandom.current().nextLong(100_000_000L, 900_000_000L);

        Map<String, Object> products = Map.of(
            prodId, this.productMap(prodId, "Conflict Product", null, List.of(), Map.of()));
        Map<String, Object> subs = Map.of(
            poolId, this.subscriptionMap("sub-c", prodId, "contract-c", "account-c"));

        Instant oldTime = Instant.now().minus(2, ChronoUnit.HOURS);
        Instant newTime = Instant.now().minus(1, ChronoUnit.HOURS);

        File oldManifest = this.createSignedV2Archive("old-v2.zip", upstreamUuid1, oldTime,
            null, serialBase, serialBase + 1L, products, subs);
        File newManifest = this.createSignedV2Archive("new-v2.zip", upstreamUuid1, newTime,
            null, serialBase + 2L, serialBase + 3L, products, subs);
        File otherDistributorManifest = this.createSignedV2Archive("other-dist-v2.zip", upstreamUuid2,
            Instant.now(), null, serialBase + 4L, serialBase + 5L, products, subs);

        // Import newManifest into owner1
        assertThatJob(this.importAsync(client, owner1, newManifest, "UNTRUSTED_SIGNING_CERTIFICATE"))
            .isFinished()
            .contains("SUCCESS");

        // Duplicate import fails with MANIFEST_SAME and records the expected failure message
        assertThatJob(this.importAsync(client, owner1, newManifest, "UNTRUSTED_SIGNING_CERTIFICATE"))
            .isFailed()
            .contains("MANIFEST_SAME");
        assertThat(client.owners().getImports(owner1.getKey()))
            .filteredOn(record -> "FAILURE".equalsIgnoreCase(record.getStatus()))
            .map(ImportRecordDTO::getStatusMessage)
            .contains("Import is the same as existing data");
        assertThatJob(this.importAsync(client, owner1, newManifest,
            "UNTRUSTED_SIGNING_CERTIFICATE", "MANIFEST_SAME"))
            .isFinished()
            .contains("SUCCESS");

        // Old manifest fails with MANIFEST_OLD on owner1
        assertThatJob(this.importAsync(client, owner1, oldManifest, "UNTRUSTED_SIGNING_CERTIFICATE"))
            .isFailed()
            .contains("MANIFEST_OLD");

        // Another owner cannot import a manifest already in use by owner1
        assertThatJob(this.importAsync(client, owner2, oldManifest, "UNTRUSTED_SIGNING_CERTIFICATE"))
            .isFailed()
            .contains("This subscription management application has already been imported by another owner");

        // Different distributor fails with DISTRIBUTOR_CONFLICT on owner1, succeeds when forced
        assertThatJob(this.importAsync(client, owner1, otherDistributorManifest, "UNTRUSTED_SIGNING_CERTIFICATE"))
            .isFailed()
            .contains("DISTRIBUTOR_CONFLICT");
        assertThatJob(this.importAsync(client, owner1, otherDistributorManifest,
            "UNTRUSTED_SIGNING_CERTIFICATE", "DISTRIBUTOR_CONFLICT"))
            .isFinished()
            .contains("SUCCESS")
            .contains("file imported forcibly");
        assertThat(client.owners().getOwner(owner1.getKey()).getUpstreamConsumer().getUuid())
            .isEqualTo(upstreamUuid2);

        // Older manifest from a distinct distributor can be imported into owner2
        File olderOtherOrgManifest = this.createSignedV2Archive("older-org2.zip",
            StringUtil.random("upstream-c3-"), oldTime, null, serialBase + 6L, serialBase + 7L, products, subs);
        assertThatJob(this.importAsync(client, owner2, olderOtherOrgManifest, "UNTRUSTED_SIGNING_CERTIFICATE"))
            .isFinished()
            .contains("SUCCESS");
    }

    @ParameterizedTest
    @ValueSource(strings = { "", "invalid" })
    public void shouldEnforceSignatureValidationAndOverride(String signatureValue) throws Exception {
        assumeTrue(CandlepinMode::hasManifestGenTestExtension);

        ApiClient client = ApiClients.admin();
        OwnerDTO owner = client.owners().createOwner(Owners.randomSca());
        File manifest = new ExportGenerator().addProduct(Products.random()).exportV2();

        Path modifiedPath = this.directory.resolve("modified-sig.zip");
        try (FileSystem outer = FileSystems.newFileSystem(manifest.toPath())) {
            byte[] innerBytes = Files.readAllBytes(outer.getPath(ExportUtil.EXPORT_NAME));
            Files.write(modifiedPath, this.zipBytes(Map.of(
                ExportUtil.EXPORT_NAME, innerBytes,
                ExportUtil.SIGNATURE_FILENAME, signatureValue.getBytes(StandardCharsets.UTF_8)
            )));
        }

        String expectedMessage = signatureValue.isEmpty() ?
            "Missing or empty v2 signing material" :
            "Archive failed signature check";

        assertThatJob(this.importAsync(client, owner, modifiedPath.toFile()))
            .isFailed()
            .contains(expectedMessage);

        if (!signatureValue.isEmpty()) {
            assertThatJob(this.importAsync(client, owner, modifiedPath.toFile(), "SIGNATURE_CONFLICT"))
                .isFinished()
                .contains("SUCCESS");
        }
        else {
            // Empty signature cannot be overridden
            assertThatJob(this.importAsync(client, owner, modifiedPath.toFile(), "SIGNATURE_CONFLICT"))
                .isFailed()
                .contains(expectedMessage);
        }
    }

    @Test
    public void shouldFailImportWithUntrustedCertificate() throws Exception {
        assumeTrue(CandlepinMode::hasManifestGenTestExtension);

        ApiClient client = ApiClients.admin();
        OwnerDTO owner = client.owners().createOwner(Owners.randomSca());
        File manifest = new ExportGenerator()
            .usingCryptographicCapabilities(CryptoCapabilities.rsa())
            .addProduct(Products.random())
            .exportV2();

        KeyPairGenerator keyGen = KeyPairGenerator.getInstance("RSA", "BC");
        keyGen.initialize(2048);
        KeyPair untrustedKeys = keyGen.generateKeyPair();
        X509Certificate untrustedCert = this.generateCertificate(untrustedKeys, "untrusted-signer", 888888L);
        File modifiedManifest = this.replaceSchemeCertificate(manifest, untrustedCert);

        // Fails with untrusted certificate error when not overridden
        assertThatJob(this.importAsync(client, owner, modifiedManifest))
            .isFailed()
            .contains("Archive signed by an untrusted certificate");

        // Overriding UNTRUSTED_SIGNING_CERTIFICATE must not bypass signature verification
        assertThatJob(this.importAsync(client, owner, modifiedManifest, "UNTRUSTED_SIGNING_CERTIFICATE"))
            .isFailed()
            .contains("Archive failed signature check");

        // Explicitly overriding both conflicts succeeds
        assertThatJob(this.importAsync(client, owner, modifiedManifest,
            "UNTRUSTED_SIGNING_CERTIFICATE", "SIGNATURE_CONFLICT"))
            .isFinished()
            .contains("SUCCESS");
    }

    @Test
    public void shouldUndoV2ImportAndAllowReimportOrImportByAnotherOwner() throws Exception {
        assumeTrue(CandlepinMode::hasManifestGenTestExtension);

        ApiClient client = ApiClients.admin();
        OwnerDTO owner1 = client.owners().createOwner(Owners.random());
        OwnerDTO owner2 = client.owners().createOwner(Owners.random());

        ProductDTO customProduct = client.ownerProducts().createProduct(owner1.getKey(), Products.random());
        PoolDTO customPool = client.owners().createPool(owner1.getKey(), Pools.random(customProduct));

        File manifest = new ExportGenerator().addProduct(Products.random()).exportV2();

        assertThatJob(this.importAsync(client, owner1, manifest)).isFinished().contains("SUCCESS");
        String upstreamUuid = client.owners().getOwner(owner1.getKey()).getUpstreamConsumer().getUuid();
        assertThat(client.pools().listPoolsByOwner(owner1.getId())).hasSize(2);

        // Undo import on owner1
        AsyncJobStatusDTO undoJob = client.jobs().waitForJob(client.owners().undoImports(owner1.getKey()));
        assertThatJob(undoJob).isFinished().contains("Imported pools removed");

        // Custom pool remains, upstream consumer is unlinked, and DELETE record is created
        assertThat(client.pools().listPoolsByOwner(owner1.getId()))
            .singleElement()
            .returns(customPool.getId(), PoolDTO::getId);
        assertThat(client.owners().getOwner(owner1.getKey()).getUpstreamConsumer()).isNull();
        assertThat(client.owners().getImports(owner1.getKey()))
            .map(ImportRecordDTO::getStatus)
            .contains("DELETE");

        // Re-import into owner1 succeeds without overrides
        assertThatJob(this.importAsync(client, owner1, manifest)).isFinished().contains("SUCCESS");
        assertThat(client.owners().getOwner(owner1.getKey()).getUpstreamConsumer().getUuid())
            .isEqualTo(upstreamUuid);

        // Before undoing, owner2 cannot import the manifest currently owned by owner1
        assertThatJob(this.importAsync(client, owner2, manifest))
            .isFailed()
            .contains("This subscription management application has already been imported by another owner");

        // Undo again on owner1 and verify owner2 can now import the same manifest
        assertThatJob(client.jobs().waitForJob(client.owners().undoImports(owner1.getKey()))).isFinished();
        assertThatJob(this.importAsync(client, owner2, manifest)).isFinished().contains("SUCCESS");
        assertThat(client.owners().getOwner(owner2.getKey()).getUpstreamConsumer().getUuid())
            .isEqualTo(upstreamUuid);
    }

    @Test
    public void shouldRejectV1ManifestWithoutModifyingOwner() throws Exception {
        assumeTrue(CandlepinMode::hasManifestGenTestExtension);

        ApiClient client = ApiClients.admin();
        OwnerDTO owner = client.owners().createOwner(Owners.randomSca());
        File v1Manifest = new ExportGenerator().addProduct(Products.random()).export();

        AsyncJobStatusDTO job = this.importAsync(client, owner, v1Manifest);
        assertThatJob(job)
            .isFailed()
            .contains("Missing or empty v2 signing material");

        assertThat(client.owners().getOwner(owner.getKey()).getUpstreamConsumer()).isNull();
        assertThat(client.pools().listPoolsByOwner(owner.getId())).isEmpty();
    }

    private File createSignedArchiveWithMeta(String filename, String metaJson) throws Exception {
        KeyPairGenerator keyGen = KeyPairGenerator.getInstance("RSA", "BC");
        keyGen.initialize(2048);
        KeyPair signingKeys = keyGen.generateKeyPair();
        X509Certificate signingCert = this.generateCertificate(signingKeys, "cp.manifest.signer", 999998L);

        Map<String, byte[]> innerEntries = new LinkedHashMap<>();
        innerEntries.put("scheme.json", this.mapper.writeValueAsBytes(Map.of(
            "name", "rsa",
            "certificate", Base64.getEncoder().encodeToString(signingCert.getEncoded()),
            "key_algorithm", "RSA",
            "signature_algorithm", "SHA256WithRSA"
        )));
        innerEntries.put("meta.json", metaJson.getBytes(StandardCharsets.UTF_8));

        byte[] innerZip = this.zipBytes(innerEntries);
        Signature signer = Signature.getInstance("SHA256WithRSA", "BC");
        signer.initSign(signingKeys.getPrivate());
        signer.update(innerZip);
        byte[] signature = signer.sign();

        Path archivePath = this.directory.resolve(filename);
        Files.write(archivePath, this.zipBytes(Map.of(
            "consumer_export.zip", innerZip,
            "signature", signature
        )));
        return archivePath.toFile();
    }

    private ContentDTO createArchContent() {
        return Contents.random()
            .metadataExpire(6000L)
            .contentUrl("/path/to/arch/specific/content")
            .requiredTags("TAG1,TAG2")
            .arches("i386,x86_64");
    }

    private File createSignedV2Archive(String filename, String consumerUuid, Instant created, String cdnLabel,
        long idSerial, long scaSerial, Map<String, Object> products, Map<String, Object> subscriptions)
        throws Exception {
        KeyPairGenerator keyGen = KeyPairGenerator.getInstance("RSA", "BC");
        keyGen.initialize(2048);
        KeyPair signingKeys = keyGen.generateKeyPair();
        X509Certificate signingCert = this.generateCertificate(signingKeys, "cp.manifest.signer", 999999L);

        Map<String, Object> metaMap = new LinkedHashMap<>();
        metaMap.put("manifestVersion", "2.0.0");
        metaMap.put("version", "6.0.0-1");
        metaMap.put("created", Date.from(created));
        metaMap.put("principalName", "admin");
        metaMap.put("webAppPrefix", "https://upstream.example.com/subscription");
        if (cdnLabel != null) {
            metaMap.put("cdnLabel", cdnLabel);
        }

        Map<String, byte[]> innerEntries = new LinkedHashMap<>();
        innerEntries.put("scheme.json", this.mapper.writeValueAsBytes(Map.of(
            "name", "rsa",
            "certificate", Base64.getEncoder().encodeToString(signingCert.getEncoded()),
            "key_algorithm", "RSA",
            "signature_algorithm", "SHA256WithRSA"
        )));
        innerEntries.put("meta.json", this.mapper.writeValueAsBytes(metaMap));
        innerEntries.put("upstream_consumer/consumer.json", this.mapper.writeValueAsBytes(Map.of(
            "uuid", consumerUuid,
            "name", "upstream-" + consumerUuid,
            "ownerId", "upstream-owner",
            "urlApi", "https://upstream.example.com/candlepin",
            "urlWeb", "https://upstream.example.com/subscription",
            "type", Map.of("id", "candlepin-type", "label", "candlepin")
        )));
        innerEntries.put("upstream_consumer/" + idSerial + ".json",
            this.mapper.writeValueAsBytes(this.createCertDtoMap(keyGen, consumerUuid, idSerial, false)));
        innerEntries.put("sca_cert.json",
            this.mapper.writeValueAsBytes(this.createCertDtoMap(keyGen, consumerUuid, scaSerial, true)));

        for (Map.Entry<String, Object> entry : products.entrySet()) {
            innerEntries.put("products/" + entry.getKey() + ".json",
                this.mapper.writeValueAsBytes(entry.getValue()));
        }
        for (Map.Entry<String, Object> entry : subscriptions.entrySet()) {
            innerEntries.put("subscriptions/" + entry.getKey() + ".json",
                this.mapper.writeValueAsBytes(entry.getValue()));
        }

        byte[] innerZip = this.zipBytes(innerEntries);
        Signature signer = Signature.getInstance("SHA256WithRSA", "BC");
        signer.initSign(signingKeys.getPrivate());
        signer.update(innerZip);
        byte[] signature = signer.sign();

        Path archivePath = this.directory.resolve(filename);
        Files.write(archivePath, this.zipBytes(Map.of(
            "consumer_export.zip", innerZip,
            "signature", signature
        )));
        return archivePath.toFile();
    }

    private Map<String, Object> createCertDtoMap(KeyPairGenerator keyGen, String cn, long serialId, boolean sca)
        throws Exception {
        KeyPair keyPair = keyGen.generateKeyPair();
        X509Certificate cert = this.generateCertificate(keyPair, cn, serialId);
        String certPem = this.toPem(cert);
        if (sca) {
            certPem = certPem +
                "-----BEGIN ENTITLEMENT DATA-----\npayload\n-----END ENTITLEMENT DATA-----\n" +
                "-----BEGIN SIGNATURE-----\nsignature\n-----END SIGNATURE-----\n";
        }
        Date now = new Date();
        Date exp = Date.from(Instant.now().plus(365, ChronoUnit.DAYS));
        return Map.of(
            "id", "cert-" + serialId,
            "cert", certPem,
            "key", this.toPem(keyPair.getPrivate()),
            "created", now,
            "updated", now,
            "serial", Map.of(
                "id", serialId,
                "serial", serialId,
                "expiration", exp,
                "revoked", false,
                "created", now,
                "updated", now
            )
        );
    }

    private X509Certificate generateCertificate(KeyPair keyPair, String cn, long serialId) throws Exception {
        Instant now = Instant.now();
        X500Name dn = new X500Name("CN=" + cn);
        X509v3CertificateBuilder builder = new X509v3CertificateBuilder(
            dn,
            BigInteger.valueOf(serialId),
            Date.from(now.minus(1, ChronoUnit.HOURS)),
            Date.from(now.plus(365, ChronoUnit.DAYS)),
            dn,
            SubjectPublicKeyInfo.getInstance(keyPair.getPublic().getEncoded()));
        ContentSigner signer = new JcaContentSignerBuilder("SHA256WithRSA")
            .setProvider("BC")
            .build(keyPair.getPrivate());
        return new JcaX509CertificateConverter()
            .setProvider("BC")
            .getCertificate(builder.build(signer));
    }

    private String toPem(Object obj) throws Exception {
        StringWriter writer = new StringWriter();
        try (JcaPEMWriter pemWriter = new JcaPEMWriter(writer)) {
            pemWriter.writeObject(obj);
        }
        return writer.toString();
    }

    private Map<String, Object> contentMap(String id, String requiredTags) {
        return Map.of(
            "id", id,
            "name", "Content " + id,
            "label", "label-" + id,
            "type", "yum",
            "vendor", "Red Hat",
            "contentUrl", "/content/" + id,
            "requiredTags", requiredTags,
            "arches", "x86_64",
            "enabled", true
        );
    }

    private Map<String, Object> productMap(String id, String name, String derivedId,
        List<String> providedIds, Map<String, Object> content) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id);
        map.put("name", name);
        map.put("created", new Date(1000L));
        map.put("updated", new Date(2000L));
        map.put("attributes", Map.of("arch", "x86_64"));
        map.put("derivedProduct", derivedId);
        map.put("providedProducts", providedIds);
        map.put("productContent", content);
        map.put("branding", List.of());
        return map;
    }

    private Map<String, Object> subscriptionMap(String subId, String productId, String contract, String account) {
        Date start = Date.from(Instant.now().minus(1, ChronoUnit.DAYS));
        Date end = Date.from(Instant.now().plus(30, ChronoUnit.DAYS));
        return Map.of(
            "subscriptionId", subId,
            "productId", productId,
            "contractNumber", contract,
            "accountNumber", account,
            "startDate", start,
            "endDate", end,
            "created", start,
            "updated", start
        );
    }

    private byte[] zipBytes(Map<String, byte[]> entries) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
                zip.putNextEntry(new ZipEntry(entry.getKey()));
                zip.write(entry.getValue());
                zip.closeEntry();
            }
        }
        return bytes.toByteArray();
    }

    private File replaceSchemeCertificate(File manifest, X509Certificate certificate) throws Exception {
        Map<String, byte[]> innerEntries = new LinkedHashMap<>();
        byte[] originalSignature;
        try (FileSystem outer = FileSystems.newFileSystem(manifest.toPath())) {
            originalSignature = Files.readAllBytes(outer.getPath(ExportUtil.SIGNATURE_FILENAME));
            try (FileSystem inner = FileSystems.newFileSystem(outer.getPath(ExportUtil.EXPORT_NAME))) {
                Path root = inner.getPath("/");
                try (Stream<Path> walk = Files.walk(root)) {
                    for (Path entry : walk.toList()) {
                        if (Files.isRegularFile(entry)) {
                            String name = root.relativize(entry).toString();
                            if (ExportUtil.SCHEME_FILENAME.equals(name)) {
                                ObjectNode scheme = (ObjectNode) this.mapper.readTree(Files.readAllBytes(entry));
                                scheme.put("certificate",
                                    Base64.getEncoder().encodeToString(certificate.getEncoded()));
                                innerEntries.put(name, this.mapper.writeValueAsBytes(scheme));
                            }
                            else {
                                innerEntries.put(name, Files.readAllBytes(entry));
                            }
                        }
                    }
                }
            }
        }

        byte[] modifiedInner = this.zipBytes(innerEntries);
        Path output = this.directory.resolve("untrusted-cert-manifest.zip");
        Files.write(output, this.zipBytes(Map.of(
            ExportUtil.EXPORT_NAME, modifiedInner,
            ExportUtil.SIGNATURE_FILENAME, originalSignature
        )));
        return output.toFile();
    }

    private long readExportedIdentitySerial(File manifest) throws Exception {
        try (FileSystem outer = FileSystems.newFileSystem(manifest.toPath());
            FileSystem inner = FileSystems.newFileSystem(outer.getPath(ExportUtil.EXPORT_NAME));
            Stream<Path> files = Files.list(inner.getPath("upstream_consumer"))) {
            Path idCertFile = files
                .filter(p -> !p.getFileName().toString().equals("consumer.json"))
                .findFirst()
                .orElseThrow();
            JsonNode json = this.mapper.readTree(Files.readString(idCertFile));
            return json.get("serial").get("id").asLong();
        }
    }
}
