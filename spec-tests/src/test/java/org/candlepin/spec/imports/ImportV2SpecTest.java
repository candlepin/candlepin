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

import java.io.File;
import java.io.IOException;
import java.math.BigInteger;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Security;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collection;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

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
        Path archive = this.writeArchive(this.directory.resolve("manifest.zip"), Map.of(
            ExportUtil.META_JSON, ("{\"manifestVersion\":\"" + version + "\",\"version\":\"6.0.0\"}")
                .getBytes(StandardCharsets.UTF_8)
        ));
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
        "3.0.0, Unsupported manifest format version",
        ", Expected a version 2 manifest"
    })
    public void rejectsSignedNonV2OrUnsupportedVersionAfterSignatureCheck(String manifestVersion, String message)
        throws Exception {
        assumeTrue(CandlepinMode::hasManifestGenTestExtension);

        ApiClient client = ApiClients.admin();
        OwnerDTO owner = client.owners().createOwner(Owners.randomSca());
        File manifest = new ExportGenerator().addProduct(Products.random()).exportV2();

        // Patching the meta invalidates the detached signature, so the import must force past the
        // signature check before the manifest version is validated. A missing version removes the
        // manifest version field entirely.
        File archive = this.patchMeta(manifest, "bad-version.zip", meta -> {
            if (manifestVersion == null || manifestVersion.isBlank()) {
                meta.remove("manifestVersion");
            }
            else {
                meta.put("manifestVersion", manifestVersion);
            }
        });

        AsyncJobStatusDTO job = this.importAsync(client, owner, archive, "SIGNATURE_CONFLICT");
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
        assumeTrue(CandlepinMode::hasManifestGenTestExtension);

        ApiClient client = ApiClients.admin();
        OwnerDTO owner = client.owners().createOwner(Owners.randomSca());
        CdnDTO cdn = client.cdns().createCdn(Cdns.random());

        // Export V2 does not write a CDN label, so it is patched into the manifest meta. This
        // invalidates the detached signature, which must be forced through during the import.
        File manifest = new ExportGenerator().addProduct(Products.random()).exportV2();
        File cdnManifest = this.patchMeta(manifest, "cdn-manifest.zip",
            meta -> meta.put("cdnLabel", cdn.getLabel()));

        AsyncJobStatusDTO job = this.importAsync(client, owner, cdnManifest, "SIGNATURE_CONFLICT");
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
        assumeTrue(CandlepinMode::hasManifestGenTestExtension);

        ApiClient client = ApiClients.admin();
        OwnerDTO owner = client.owners().createOwner(Owners.randomSca());

        ProductDTO customProduct = client.ownerProducts().createProduct(owner.getKey(), Products.random());
        PoolDTO customPool = client.owners().createPool(owner.getKey(), Pools.random(customProduct));

        ContentDTO content = Contents.random().requiredTags("tag1,tag2");
        ProductDTO derivedProduct = Products.random();
        ProductDTO providedProduct = Products.random();
        ProductDTO rootProduct1 = this.addContentToProduct(Products.random()
            .derivedProduct(derivedProduct)
            .providedProducts(Set.of(providedProduct)), content);
        ProductDTO rootProduct2 = Products.random();

        SubscriptionDTO sub1 = Subscriptions.random()
            .product(rootProduct1)
            .contractNumber("contract-1");
        SubscriptionDTO sub2 = Subscriptions.random()
            .product(rootProduct2)
            .contractNumber("contract-2");
        String upstreamPool1Id = sub1.getId();

        ExportGenerator generator = new ExportGenerator().addSubscriptions(sub1, sub2);
        File manifest1 = generator.exportV2();

        assertThatJob(this.importAsync(client, owner, manifest1))
            .isFinished()
            .contains("SUCCESS")
            .doesNotContain("_WITH_WARNING");

        List<PoolDTO> poolsAfterFirst = client.pools().listPoolsByOwner(owner.getId());
        assertThat(poolsAfterFirst).hasSize(3).map(PoolDTO::getId).contains(customPool.getId());
        PoolDTO importedPool1 = poolsAfterFirst.stream()
            .filter(p -> upstreamPool1Id.equals(p.getUpstreamPoolId()))
            .findFirst()
            .orElseThrow();
        assertThat(client.ownerContent().getContentById(owner.getKey(), content.getId()).getRequiredTags())
            .isEqualTo("tag1,tag2");

        // Re-import with an updated product name, updated content tags, the second pool removed,
        // and a new pool. The importer compares creation times at whole-second precision, so the
        // second export must be created at least a second after the first one.
        Thread.sleep(1500);
        rootProduct1.setName(rootProduct1.getName() + "-updated");
        content.setRequiredTags("tagA,tagB");
        sub1.setContractNumber("contract-1-upd");
        SubscriptionDTO sub3 = Subscriptions.random()
            .product(rootProduct1)
            .contractNumber("contract-3");
        String upstreamPool3Id = sub3.getId();

        File manifest2 = generator.clear().addSubscriptions(sub1, sub3).exportV2();
        long exportedIdSerial = this.readExportedIdentitySerial(manifest2);

        assertThatJob(this.importAsync(client, owner, manifest2))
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
        assertThat(client.ownerProducts().getProductById(owner.getKey(), rootProduct1.getId()).getName())
            .isEqualTo(rootProduct1.getName());
        assertThat(client.ownerContent().getContentById(owner.getKey(), content.getId()).getRequiredTags())
            .isEqualTo("tagA,tagB");
        assertThat(client.owners().getOwner(owner.getKey()).getUpstreamConsumer().getIdCert().getSerial().getId())
            .isEqualTo(exportedIdSerial);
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
        assumeTrue(CandlepinMode::hasManifestGenTestExtension);

        ApiClient client = ApiClients.admin();
        OwnerDTO owner = client.owners().createOwner(Owners.randomSca());

        OffsetDateTime start = OffsetDateTime.now().minusDays(30);
        SubscriptionDTO activeSubscription = Subscriptions.random()
            .product(Products.random())
            .startDate(start)
            .endDate(start.plusDays(60));

        // Expires shortly after the export, so the manifest contains a subscription that is
        // already inactive by the time it is imported.
        SubscriptionDTO expiringSubscription = Subscriptions.random()
            .product(Products.random())
            .startDate(start)
            .endDate(OffsetDateTime.now().plusSeconds(15));

        ExportGenerator generator = new ExportGenerator().addSubscriptions(activeSubscription, expiringSubscription);
        File manifestWithExpiring = generator.exportV2();

        // Sleep until just after the short-lived subscription actually expires
        long duration = expiringSubscription.getEndDate().toInstant().toEpochMilli() - Instant.now().toEpochMilli();
        Thread.sleep(Math.max(duration, 0) + 1000);

        AsyncJobStatusDTO job1 = this.importAsync(client, owner, manifestWithExpiring);
        assertThatJob(job1)
            .isFinished()
            .contains("SUCCESS_WITH_WARNING")
            .contains("One or more inactive subscriptions found in the file");
        assertThat(client.pools().listPoolsByOwner(owner.getId())).hasSize(1);

        // Re-import empty manifest: warns about no active subscriptions and removes imported pools
        File emptyManifest = generator.clear().exportV2();

        AsyncJobStatusDTO job2 = this.importAsync(client, owner, emptyManifest);
        assertThatJob(job2)
            .isFinished()
            .contains("SUCCESS_WITH_WARNING")
            .contains("No active subscriptions found in the file");
        assertThat(client.pools().listPoolsByOwner(owner.getId())).isEmpty();
        assertThat(client.owners().getOwnerSubscriptions(owner.getKey())).isEmpty();
    }

    @Test
    public void shouldEnforceDuplicateOldAndDistributorConflictsAndOverrides() throws Exception {
        assumeTrue(CandlepinMode::hasManifestGenTestExtension);

        ApiClient client = ApiClients.admin();
        OwnerDTO owner1 = client.owners().createOwner(Owners.randomSca());
        OwnerDTO owner2 = client.owners().createOwner(Owners.randomSca());

        String upstreamUuid1 = StringUtil.random("upstream-c1-");
        String upstreamUuid2 = StringUtil.random("upstream-c2-");

        // Two exports of the same upstream application, the first one older. The importer
        // compares creation times at whole-second precision, so the exports must be created
        // at least a second apart.
        ExportGenerator upstream = new ExportGenerator()
            .usingConsumerUuid(upstreamUuid1)
            .addProduct(Products.random());
        File oldManifest = upstream.exportV2();

        // From another upstream application, created before owner1 imports anything
        File otherOrgManifest = new ExportGenerator().addProduct(Products.random()).exportV2();

        Thread.sleep(1500);
        File newManifest = upstream.exportV2();

        // Import newManifest into owner1
        assertThatJob(this.importAsync(client, owner1, newManifest))
            .isFinished()
            .contains("SUCCESS");

        // Duplicate import fails with MANIFEST_SAME and records the expected failure message
        assertThatJob(this.importAsync(client, owner1, newManifest))
            .isFailed()
            .contains("MANIFEST_SAME");
        assertThat(client.owners().getImports(owner1.getKey()))
            .filteredOn(record -> "FAILURE".equalsIgnoreCase(record.getStatus()))
            .map(ImportRecordDTO::getStatusMessage)
            .contains("Import is the same as existing data");
        assertThatJob(this.importAsync(client, owner1, newManifest, "MANIFEST_SAME"))
            .isFinished()
            .contains("SUCCESS");

        // Old manifest fails with MANIFEST_OLD on owner1
        assertThatJob(this.importAsync(client, owner1, oldManifest))
            .isFailed()
            .contains("MANIFEST_OLD");

        // Another owner cannot import a manifest already in use by owner1
        assertThatJob(this.importAsync(client, owner2, oldManifest))
            .isFailed()
            .contains("This subscription management application has already been imported by another owner");

        // Different distributor fails with DISTRIBUTOR_CONFLICT on owner1, succeeds when forced
        Thread.sleep(1500);
        File otherDistributorManifest = new ExportGenerator()
            .usingConsumerUuid(upstreamUuid2)
            .addProduct(Products.random())
            .exportV2();

        assertThatJob(this.importAsync(client, owner1, otherDistributorManifest))
            .isFailed()
            .contains("DISTRIBUTOR_CONFLICT");
        assertThatJob(this.importAsync(client, owner1, otherDistributorManifest, "DISTRIBUTOR_CONFLICT"))
            .isFinished()
            .contains("SUCCESS")
            .contains("file imported forcibly");
        assertThat(client.owners().getOwner(owner1.getKey()).getUpstreamConsumer().getUuid())
            .isEqualTo(upstreamUuid2);

        // A manifest from a distinct distributor that is older than owner1's data can be
        // imported into owner2
        assertThatJob(this.importAsync(client, owner2, otherOrgManifest))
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

        Path modifiedPath;
        try (FileSystem outer = FileSystems.newFileSystem(manifest.toPath())) {
            byte[] innerBytes = Files.readAllBytes(outer.getPath(ExportUtil.EXPORT_NAME));
            modifiedPath = this.writeArchive(this.directory.resolve("modified-sig.zip"), Map.of(
                ExportUtil.EXPORT_NAME, innerBytes,
                ExportUtil.SIGNATURE_FILENAME, signatureValue.getBytes(StandardCharsets.UTF_8)
            ));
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

    private ContentDTO createArchContent() {
        return Contents.random()
            .metadataExpire(6000L)
            .contentUrl("/path/to/arch/specific/content")
            .requiredTags("TAG1,TAG2")
            .arches("i386,x86_64");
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

    /**
     * Creates a zip archive at the given path containing the given entries, replacing any existing
     * archive at the same location. Entry keys are used as archive paths, with parent directories
     * created as necessary.
     */
    private Path writeArchive(Path archive, Map<String, byte[]> entries) throws IOException {
        Files.deleteIfExists(archive);
        try (FileSystem zip = FileSystems.newFileSystem(URI.create("jar:" + archive.toUri()), Map.of("create", "true"))) {
            for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
                Path path = zip.getPath(entry.getKey());
                if (path.getParent() != null) {
                    Files.createDirectories(path.getParent());
                }
                Files.write(path, entry.getValue());
            }
        }
        return archive;
    }

    /**
     * Rewrites the inner consumer export of the given manifest by applying the given transformation
     * to its entries, and repackages the outer archive with the original detached signature. The
     * retained signature no longer matches the modified payload, so an import of the result must
     * force the SIGNATURE_CONFLICT conflict to succeed.
     */
    private File repackInnerArchive(File manifest, String filename,
        UnaryOperator<Map<String, byte[]>> transformer) throws Exception {
        byte[] originalSignature;
        Map<String, byte[]> innerEntries;
        try (FileSystem outer = FileSystems.newFileSystem(manifest.toPath())) {
            originalSignature = Files.readAllBytes(outer.getPath(ExportUtil.SIGNATURE_FILENAME));
            try (FileSystem inner = FileSystems.newFileSystem(outer.getPath(ExportUtil.EXPORT_NAME))) {
                Path root = inner.getPath("/");
                innerEntries = new LinkedHashMap<>();
                try (Stream<Path> walk = Files.walk(root)) {
                    for (Path entry : walk.toList()) {
                        if (Files.isRegularFile(entry)) {
                            innerEntries.put(root.relativize(entry).toString(), Files.readAllBytes(entry));
                        }
                    }
                }
                innerEntries = transformer.apply(innerEntries);
            }
        }

        // The zip filesystem provider requires a real file, so the rebuilt inner archive is staged
        // as a temporary file before it is embedded in the outer archive
        Path innerArchive = this.writeArchive(Files.createTempFile(this.directory, "export", ".zip"), innerEntries);
        Path output = this.writeArchive(this.directory.resolve(filename), Map.of(
            ExportUtil.EXPORT_NAME, Files.readAllBytes(innerArchive),
            ExportUtil.SIGNATURE_FILENAME, originalSignature
        ));
        return output.toFile();
    }

    /**
     * Rewrites the meta.json file of the given manifest by applying the given mutation to its JSON
     * content, and repackages the archive with the original detached signature. The signature no
     * longer matches the modified payload, so an import of the result must force the
     * SIGNATURE_CONFLICT conflict to succeed.
     */
    private File patchMeta(File manifest, String filename, Consumer<ObjectNode> mutator) throws Exception {
        return this.repackInnerArchive(manifest, filename, entries -> {
            ObjectNode meta = (ObjectNode) this.mapper.readTree(entries.get(ExportUtil.META_JSON));
            mutator.accept(meta);
            entries.put(ExportUtil.META_JSON, this.mapper.writeValueAsBytes(meta));
            return entries;
        });
    }

    private File replaceSchemeCertificate(File manifest, X509Certificate certificate) throws Exception {
        String encodedCertificate = Base64.getEncoder().encodeToString(certificate.getEncoded());
        return this.repackInnerArchive(manifest, "untrusted-cert-manifest.zip", entries -> {
            ObjectNode scheme = (ObjectNode) this.mapper.readTree(entries.get(ExportUtil.SCHEME_FILENAME));
            scheme.put("certificate", encodedCertificate);
            entries.put(ExportUtil.SCHEME_FILENAME, this.mapper.writeValueAsBytes(scheme));
            return entries;
        });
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
