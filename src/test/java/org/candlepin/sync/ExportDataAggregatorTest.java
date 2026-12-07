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


package org.candlepin.sync;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.candlepin.auth.Principal;
import org.candlepin.config.ConfigProperties;
import org.candlepin.config.DevConfig;
import org.candlepin.config.TestConfig;
import org.candlepin.dto.ModelTranslator;
import org.candlepin.dto.StandardTranslator;
import org.candlepin.guice.PrincipalProvider;
import org.candlepin.model.CertificateSerial;
import org.candlepin.model.Consumer;
import org.candlepin.model.ConsumerTypeCurator;
import org.candlepin.model.Content;
import org.candlepin.model.ContentAccessPayload;
import org.candlepin.model.EnvironmentCurator;
import org.candlepin.model.IdentityCertificate;
import org.candlepin.model.Owner;
import org.candlepin.model.OwnerCurator;
import org.candlepin.model.Pool;
import org.candlepin.model.PoolCurator;
import org.candlepin.model.PoolExportProjection;
import org.candlepin.model.Product;
import org.candlepin.model.ProductContent;
import org.candlepin.model.ProductCurator;
import org.candlepin.model.SCACertificate;
import org.candlepin.pki.CryptoCapabilitiesException;
import org.candlepin.pki.certs.CertificateCreationException;
import org.candlepin.pki.certs.ConcurrentContentPayloadCreationException;
import org.candlepin.pki.certs.SCACertificateGenerator;
import org.candlepin.pki.certs.SCACertificateGenerator.SCACertificateComponents;
import org.candlepin.test.CryptoUtil;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

import java.nio.file.Paths;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

class ExportDataAggregatorTest {

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void testExportsOwnerPoolsAndProductGraph(boolean filterNamespaces) throws Exception {
        Product shared = new Product("shared", "Shared").setNamespace("");
        shared.addContent(new Content("global-content").setNamespace(""), true);
        Product provided = new Product("provided", "Provided").setNamespace("");
        provided.addProvidedProduct(shared);
        Product derived = new Product("derived", "Derived").setNamespace("");
        derived.addProvidedProduct(shared);
        Product root = new Product("root", "Root")
            .setUuid("root-uuid")
            .setNamespace("")
            .setDerivedProduct(derived);
        root.addProvidedProduct(provided);
        Product secondRoot = new Product("second-root", "Second Root")
            .setUuid("second-root-uuid")
            .setNamespace("");
        secondRoot.addProvidedProduct(shared);
        Product privateProvided = new Product("private-provided", "Private Provided").setNamespace("private");
        privateProvided.addContent(new Content("private-content").setNamespace("private"), true);
        Product privateDerived = new Product("private-derived", "Private Derived").setNamespace("private");
        privateDerived.addProvidedProduct(privateProvided);
        Product privateRoot = new Product("private-root", "Private Root")
            .setUuid("private-root-uuid")
            .setNamespace("private")
            .setDerivedProduct(privateDerived);
        privateRoot.addProvidedProduct(privateProvided);
        Pool firstPool = new Pool()
            .setId("pool-1")
            .setProduct(root)
            .setSubscriptionId("subscription-1")
            .setContractNumber("contract")
            .setAccountNumber("account")
            .setStartDate(new Date(1000L))
            .setEndDate(new Date(2000L));
        Pool secondPool = new Pool()
            .setId("pool-2")
            .setProduct(secondRoot)
            .setSubscriptionId("subscription-1")
            .setStartDate(new Date(3000L))
            .setEndDate(new Date(4000L));

        Pool privatePool = new Pool()
            .setId("private-pool")
            .setProduct(privateRoot)
            .setSubscriptionId("private-subscription");

        ExportData data = this.createExportData(
            filterNamespaces ? List.of(firstPool, secondPool) : List.of(firstPool, secondPool, privatePool),
            filterNamespaces ? List.of(root, derived, provided, shared, secondRoot) :
                List.of(root, derived, provided, shared, secondRoot, privateRoot, privateDerived, privateProvided),
            filterNamespaces);

        assertEquals(filterNamespaces ? Set.of("root", "derived", "provided", "shared", "second-root") :
            Set.of("root", "derived", "provided", "shared", "second-root", "private-root", "private-derived",
                "private-provided"), data.getProducts().keySet());
        assertEquals("derived", data.getProducts().get("root").getDerivedProduct());
        assertEquals(Set.of("shared"), data.getProducts().get("derived").getProvidedProducts());
        assertEquals(Set.of("shared"), data.getProducts().get("second-root").getProvidedProducts());
        assertEquals(Set.of("provided"), data.getProducts().get("root").getProvidedProducts());
        assertEquals(Set.of("shared"), data.getProducts().get("provided").getProvidedProducts());
        assertEquals(Set.of("global-content"), data.getProducts().get("shared").getProductContent().keySet());
        assertEquals(filterNamespaces ? Set.of("pool-1", "pool-2") : Set.of("pool-1", "pool-2", "private-pool"),
            data.getSubscriptions().keySet());
        if (!filterNamespaces) {
            assertEquals("private-derived", data.getProducts().get("private-root").getDerivedProduct());
            assertEquals(Set.of("private-provided"), data.getProducts().get("private-root").getProvidedProducts());
            assertEquals(Set.of("private-provided"), data.getProducts().get("private-derived").getProvidedProducts());
            assertEquals(Set.of("private-content"),
                data.getProducts().get("private-provided").getProductContent().keySet());
            assertEquals("private-root", data.getSubscriptions().get("private-pool").getProductId());
            assertEquals("private-subscription", data.getSubscriptions().get("private-pool").getSubscriptionId());
        }
        assertEquals("subscription-1", data.getSubscriptions().get("pool-1").getSubscriptionId());
        assertEquals("subscription-1", data.getSubscriptions().get("pool-2").getSubscriptionId());
        assertEquals("root", data.getSubscriptions().get("pool-1").getProductId());
        assertEquals("contract", data.getSubscriptions().get("pool-1").getContractNumber());
        assertEquals("account", data.getSubscriptions().get("pool-1").getAccountNumber());
        assertEquals(firstPool.getStartDate(), data.getSubscriptions().get("pool-1").getStartDate());
        assertEquals(firstPool.getEndDate(), data.getSubscriptions().get("pool-1").getEndDate());
        assertEquals(secondPool.getStartDate(), data.getSubscriptions().get("pool-2").getStartDate());
        assertEquals(secondPool.getEndDate(), data.getSubscriptions().get("pool-2").getEndDate());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void testEmptyOwnerPoolsProduceEmptyExport(boolean filterNamespaces) throws Exception {
        ExportData data = this.createExportData(List.of(), List.of(), filterNamespaces);

        assertTrue(data.getProducts().isEmpty());
        assertTrue(data.getSubscriptions().isEmpty());
    }

    @Test
    void testPoolWithoutProductIdDoesNotSupplyNullProductId() throws Exception {
        Pool pool = new Pool().setId("pool").setSubscriptionId("subscription");

        ExportData data = this.createExportData(List.of(pool), List.of(), true);

        assertTrue(data.getProducts().isEmpty());
        assertEquals(Set.of("pool"), data.getSubscriptions().keySet());
        assertNull(data.getSubscriptions().get("pool").getProductId());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void testGeneratesCertificateFromExportedContent(boolean filterNamespaces) throws Exception {
        Content globalContent = new Content("global-content").setNamespace("");
        Product first = new Product("first", "First").setUuid("first-uuid").setNamespace("");
        first.addContent(globalContent, true);
        Product second = new Product("second", "Second").setUuid("second-uuid").setNamespace("");
        second.addContent(globalContent, false);
        Product privateProduct = new Product("private", "Private").setUuid("private-uuid").setNamespace("private");
        privateProduct.addContent(new Content("private-content").setNamespace("private"), false);
        Pool firstPool = new Pool().setId("first-pool").setProduct(first);
        Pool secondPool = new Pool().setId("second-pool").setProduct(second);
        Pool privatePool = new Pool().setId("private-pool").setProduct(privateProduct);
        SCACertificateGenerator generator = this.mockCertificateGenerator();
        ExportData data = this.createExportData(
            filterNamespaces ? List.of(firstPool, secondPool) : List.of(firstPool, secondPool, privatePool),
            filterNamespaces ? List.of(first, second) : List.of(first, second, privateProduct),
            filterNamespaces, generator);

        assertEquals("certificate", data.getScaCertificate().getCert());
        assertEquals("certificate payload", data.getScaCertificateDto().getCertificate());
        assertEquals(data.getScaCertificate().getKey(), data.getScaCertificateDto().getKey());
        ArgumentCaptor<List<ProductContent>> captor = ArgumentCaptor.captor();
        verify(generator).generateForContent(any(Consumer.class), captor.capture());
        List<ProductContent> certificateContent = captor.getValue();
        assertEquals(filterNamespaces ? 2 : 3, certificateContent.size());
        assertEquals(filterNamespaces ? Set.of("global-content") : Set.of("global-content", "private-content"),
            certificateContent.stream()
                .map(link -> link.getContent().getId())
                .collect(Collectors.toSet()));
        assertEquals(Set.of(true, false), certificateContent.stream()
            .filter(link -> link.getContent().getId().equals("global-content"))
            .map(ProductContent::isEnabled)
            .collect(Collectors.toSet()));
    }

    @Test
    public void testDeduplicatesContentIdsWithinProduct() throws Exception {
        Content first = new Content("content").setName("First");
        Content last = new Content("content").setName("Last");
        Product product = spy(new Product("product", "Product").setUuid("product-uuid"));
        doReturn(List.of(new ProductContent(first, true), new ProductContent(last, false)))
            .when(product).getProductContent();
        Pool pool = new Pool().setId("pool").setProduct(product);
        SCACertificateGenerator generator = this.mockCertificateGenerator();

        ExportData data = this.createExportData(List.of(pool), List.of(product), true, generator);

        ArgumentCaptor<List<ProductContent>> captor = ArgumentCaptor.captor();
        verify(generator).generateForContent(any(Consumer.class), captor.capture());
        assertEquals(Set.of("content"), data.getProducts().get("product").getProductContent().keySet());
        assertEquals("Last", data.getProducts().get("product").getProductContent().get("content").getName());
        assertEquals(1, captor.getValue().size());
        assertSame(last, captor.getValue().get(0).getContent());
        assertEquals(false, captor.getValue().get(0).isEnabled());
    }

    @Test
    public void testDeduplicatesContentFromRepeatedProducts() throws Exception {
        Content content = new Content("content");
        Product product = new Product("product", "Product").setUuid("product-uuid");
        product.addContent(content, true);
        Pool pool = new Pool().setId("pool").setProduct(product);
        SCACertificateGenerator generator = this.mockCertificateGenerator();

        ExportData data = this.createExportData(List.of(pool), List.of(product, product), true, generator);

        ArgumentCaptor<List<ProductContent>> captor = ArgumentCaptor.captor();
        verify(generator).generateForContent(any(Consumer.class), captor.capture());
        assertEquals(Set.of("content"), data.getProducts().get("product").getProductContent().keySet());
        assertEquals(1, captor.getValue().size());
        assertSame(content, captor.getValue().get(0).getContent());
        assertTrue(captor.getValue().get(0).isEnabled());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    public void testCertificateContentMatchesLastProductWithSamePublicId(boolean replacementHasContent)
        throws Exception {
        Product original = new Product("product", "Original").setUuid("original-uuid");
        original.addContent(new Content("original-content"), true);
        Content replacementContent = new Content("replacement-content");
        Product replacement = new Product("product", "Replacement").setUuid("replacement-uuid");
        if (replacementHasContent) {
            replacement.addContent(replacementContent, false);
        }
        Pool pool = new Pool().setId("pool").setProduct(original);
        SCACertificateGenerator generator = this.mockCertificateGenerator();

        ExportData data = this.createExportData(List.of(pool), List.of(original, replacement), true, generator);

        ArgumentCaptor<List<ProductContent>> captor = ArgumentCaptor.captor();
        verify(generator).generateForContent(any(Consumer.class), captor.capture());
        assertEquals("Replacement", data.getProducts().get("product").getName());
        assertEquals(replacementHasContent ? Set.of("replacement-content") : Set.of(),
            data.getProducts().get("product").getProductContent().keySet());
        assertEquals(replacementHasContent ? 1 : 0, captor.getValue().size());
        if (replacementHasContent) {
            assertSame(replacementContent, captor.getValue().get(0).getContent());
            assertEquals(false, captor.getValue().get(0).isEnabled());
        }
    }

    @Test
    void testGeneratesCertificateForEmptyExport() throws Exception {
        SCACertificateGenerator generator = this.mockCertificateGenerator();
        ExportData data = this.createExportData(List.of(), List.of(), true, generator);

        assertEquals("certificate", data.getScaCertificate().getCert());
        assertEquals("certificate payload", data.getScaCertificateDto().getCertificate());
        assertEquals(data.getScaCertificate().getKey(), data.getScaCertificateDto().getKey());
        verify(generator).generateForContent(any(Consumer.class), eq(List.of()));
    }

    @Test
    void testRejectsNullConsumer() throws ExportCreationException {
        ExportDataAggregator aggregator = new ExportDataAggregator(mock(ModelTranslator.class), TestConfig.defaults(),
            mock(PoolCurator.class), mock(ProductCurator.class), mock(PrincipalProvider.class),
            mock(SCACertificateGenerator.class), CryptoUtil.getCryptoManager());

        assertThrows(NullPointerException.class, () -> aggregator.aggregate(null));
    }

    @Test
    void testRepeatedAggregationKeepsExportDataSeparate() throws Exception {
        DevConfig configuration = TestConfig.defaults();
        configuration.setProperty(ConfigProperties.EXPORT_FILTER_NON_GLOBAL_NAMESPACE, "true");
        configuration.setProperty(ConfigProperties.SYNC_WORK_DIR, "/first-export");
        configuration.setProperty(ConfigProperties.PREFIX_APIURL, "https://first.example.com/api");
        configuration.setProperty(ConfigProperties.PREFIX_WEBURL, "https://first.example.com");
        StandardTranslator translator = new StandardTranslator(mock(ConsumerTypeCurator.class),
            mock(EnvironmentCurator.class), mock(OwnerCurator.class));
        Principal firstPrincipal = mock(Principal.class);
        Principal secondPrincipal = mock(Principal.class);
        SCACertificateGenerator scaCertificateGenerator = this.mockCertificateGenerator();
        when(firstPrincipal.getName()).thenReturn("first-principal");
        when(secondPrincipal.getName()).thenReturn("second-principal");
        PrincipalProvider principalProvider = mock(PrincipalProvider.class);
        when(principalProvider.get()).thenReturn(firstPrincipal, secondPrincipal);
        PoolCurator poolCurator = mock(PoolCurator.class);
        ProductCurator productCurator = mock(ProductCurator.class);
        Product product = new Product("product", "Product").setUuid("product-uuid");
        Pool pool = new Pool().setId("pool").setProduct(product).setSubscriptionId("subscription");
        when(poolCurator.listByOwnerTypeWithNamespaceFilter("first-owner", true, Pool.PoolType.NORMAL))
            .thenReturn(List.of(this.projectPool(pool)));
        when(poolCurator.listByOwnerTypeWithNamespaceFilter("second-owner", true, Pool.PoolType.NORMAL))
            .thenReturn(List.of());
        when(productCurator.getProductsByIdsRecursive(true, List.of("product-uuid")))
            .thenReturn(List.of(product));
        when(productCurator.getProductsByIdsRecursive(true, List.of())).thenReturn(List.of());
        ExportDataAggregator aggregator = new ExportDataAggregator(translator, configuration, poolCurator,
            productCurator, principalProvider, scaCertificateGenerator, CryptoUtil.getCryptoManager());

        IdentityCertificate firstIdentityCertificate = this.createIdentityCertificate();
        ExportData first = aggregator.aggregate(new Consumer()
            .setIdCert(firstIdentityCertificate)
            .setUuid("first-consumer")
            .setOwner(new Owner().setId("first-owner")).setEntitlements(Set.of()));
        configuration.setProperty(ConfigProperties.SYNC_WORK_DIR, "/second-export");
        configuration.setProperty(ConfigProperties.PREFIX_APIURL, "https://second.example.com/api");
        configuration.setProperty(ConfigProperties.PREFIX_WEBURL, "https://second.example.com");
        ExportData second = aggregator.aggregate(new Consumer()
            .setIdCert(this.createIdentityCertificate())
            .setUuid("second-consumer")
            .setOwner(new Owner().setId("second-owner")).setEntitlements(Set.of()));

        assertEquals(Set.of("product"), first.getProducts().keySet());
        assertEquals(Set.of("pool"), first.getSubscriptions().keySet());
        assertTrue(second.getProducts().isEmpty());
        assertTrue(second.getSubscriptions().isEmpty());
        assertNotSame(first.getProducts(), second.getProducts());
        assertNotSame(first.getSubscriptions(), second.getSubscriptions());
        assertEquals(firstIdentityCertificate.getCertificate(), first.getIdentityCertificate().getCertificate());
        assertEquals(firstIdentityCertificate.getKey(), first.getIdentityCertificate().getKey());
        assertEquals(firstIdentityCertificate.getSerial().getId(), first.getIdentityCertificate().getSerial().getId());
        assertNotSame(first.getIdentityCertificate(), second.getIdentityCertificate());
        assertEquals("first-consumer", first.getConsumerDTO().getUuid());
        assertEquals("second-consumer", second.getConsumerDTO().getUuid());
        assertEquals("first-principal", first.getMetaDTO().getPrincipalName());
        assertEquals("second-principal", second.getMetaDTO().getPrincipalName());
        assertEquals("https://first.example.com/api", first.getConsumerDTO().getUrlApi());
        assertEquals("https://second.example.com/api", second.getConsumerDTO().getUrlApi());
        assertEquals("https://first.example.com", first.getConsumerDTO().getUrlWeb());
        assertEquals("https://second.example.com", second.getConsumerDTO().getUrlWeb());
        assertEquals(Paths.get("/first-export"), first.getWorkDirectory());
        assertEquals(Paths.get("/second-export"), second.getWorkDirectory());
    }

    @Test
    void testRejectsMissingIdentityCertificate() {
        ExportDataAggregator aggregator = new ExportDataAggregator(mock(ModelTranslator.class), TestConfig.defaults(),
            mock(PoolCurator.class), mock(ProductCurator.class), mock(PrincipalProvider.class),
            mock(SCACertificateGenerator.class), CryptoUtil.getCryptoManager());

        assertThrows(ExportCreationException.class, () -> aggregator.aggregate(new Consumer()));
        assertThrows(ExportCreationException.class,
            () -> aggregator.aggregate(new Consumer().setIdCert(new IdentityCertificate())));
        IdentityCertificate certificate = new IdentityCertificate();
        certificate.setSerial(new CertificateSerial(new Date()));
        assertThrows(ExportCreationException.class,
            () -> aggregator.aggregate(new Consumer().setIdCert(certificate)));
    }

    @Test
    void testRejectsUnsupportedSchemeBeforeGatheringData() {
        Consumer consumer = CryptoUtil.configureConsumerWithNoSelectableScheme(new Consumer());
        ModelTranslator translator = mock(ModelTranslator.class);
        PoolCurator pools = mock(PoolCurator.class);
        SCACertificateGenerator generator = mock(SCACertificateGenerator.class);
        ExportDataAggregator aggregator = new ExportDataAggregator(translator, TestConfig.defaults(), pools,
            mock(ProductCurator.class), mock(PrincipalProvider.class), generator, CryptoUtil.getCryptoManager());

        ExportCreationException exception = assertThrows(ExportCreationException.class, () -> aggregator.aggregate(consumer));

        assertInstanceOf(CryptoCapabilitiesException.class, exception.getCause());
        verifyNoInteractions(translator, pools, generator);
    }

    private static Stream<Exception> certificateGenerationFailures() {
        return Stream.of(new CertificateCreationException("certificate creation failed"),
            new CryptoCapabilitiesException("unsupported scheme"),
            new ConcurrentContentPayloadCreationException("concurrent payload creation"));
    }

    @ParameterizedTest
    @MethodSource("certificateGenerationFailures")
    void testReportsCertificateGenerationFailure(Exception failure) throws Exception {
        SCACertificateGenerator generator = mock(SCACertificateGenerator.class);
        when(generator.generateForContent(any(Consumer.class), anyList())).thenThrow(failure);

        ExportCreationException exception = assertThrows(ExportCreationException.class,
            () -> this.createExportData(List.of(), List.of(), true, generator));

        assertSame(failure, exception.getCause());
        assertEquals("Unable to create SCA certificate", exception.getMessage());
    }

    private SCACertificateGenerator mockCertificateGenerator() throws Exception {
        SCACertificateGenerator generator = mock(SCACertificateGenerator.class);
        SCACertificate certificate = new SCACertificate().setCert("certificate").setKey("private key");
        ContentAccessPayload payload = new ContentAccessPayload().setPayload(" payload");
        when(generator.generateForContent(any(Consumer.class), anyList()))
            .thenReturn(new SCACertificateComponents(certificate, payload));
        return generator;
    }

    private IdentityCertificate createIdentityCertificate() {
        IdentityCertificate certificate = new IdentityCertificate();
        certificate.setId("identity-id");
        certificate.setSerial(new CertificateSerial(42L, new Date(10000L)));
        certificate.setCert("existing certificate");
        certificate.setKey("existing private key");
        return certificate;
    }

    private PoolExportProjection projectPool(Pool pool) {
        return new PoolExportProjection(pool.getId(), pool.getProductUuid(), pool.getProductId(),
            pool.getSubscriptionId(), pool.getCreated(), pool.getUpdated(), pool.getStartDate(), pool.getEndDate(),
            pool.getContractNumber(), pool.getAccountNumber());
    }

    private ExportData createExportData(List<Pool> pools, List<Product> products, boolean filterNamespaces)
        throws Exception {
        return this.createExportData(pools, products, filterNamespaces, this.mockCertificateGenerator());
    }

    private ExportData createExportData(List<Pool> pools, List<Product> products, boolean filterNamespaces,
        SCACertificateGenerator scaCertificateGenerator)
        throws Exception {
        DevConfig configuration = TestConfig.defaults();
        configuration.setProperty(ConfigProperties.EXPORT_FILTER_NON_GLOBAL_NAMESPACE, Boolean.toString(filterNamespaces));
        StandardTranslator translator = new StandardTranslator(mock(ConsumerTypeCurator.class),
            mock(EnvironmentCurator.class), mock(OwnerCurator.class));
        Consumer consumer = new Consumer()
            .setIdCert(this.createIdentityCertificate())
            .setOwner(new Owner().setId("owner-id").setKey("owner"))
            .setEntitlements(Set.of());
        Principal principal = mock(Principal.class);
        when(principal.getName()).thenReturn("principal");
        PrincipalProvider principalProvider = mock(PrincipalProvider.class);
        when(principalProvider.get()).thenReturn(principal);

        List<String> productUuids = pools.stream()
            .map(Pool::getProductUuid)
            .filter(Objects::nonNull)
            .distinct()
            .toList();
        ProductCurator productCurator = mock(ProductCurator.class);
        PoolCurator poolCurator = mock(PoolCurator.class);
        List<PoolExportProjection> projections = pools.stream().map(this::projectPool).toList();
        when(poolCurator.listByOwnerTypeWithNamespaceFilter("owner-id", filterNamespaces, Pool.PoolType.NORMAL))
            .thenReturn(projections);
        when(productCurator.getProductsByIdsRecursive(filterNamespaces, productUuids)).thenReturn(products);

        ExportData data = new ExportDataAggregator(translator, configuration, poolCurator, productCurator, principalProvider,
            scaCertificateGenerator, CryptoUtil.getCryptoManager())
            .aggregate(consumer);

        verify(scaCertificateGenerator).generateForContent(eq(consumer), anyList());
        verify(poolCurator).listByOwnerTypeWithNamespaceFilter("owner-id", filterNamespaces, Pool.PoolType.NORMAL);
        verify(productCurator).getProductsByIdsRecursive(filterNamespaces, productUuids);
        return data;
    }
}
