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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.candlepin.auth.Principal;
import org.candlepin.config.ConfigProperties;
import org.candlepin.config.DevConfig;
import org.candlepin.config.TestConfig;
import org.candlepin.dto.ModelTranslator;
import org.candlepin.dto.StandardTranslator;
import org.candlepin.dto.manifest.v2.CertificateDTO;
import org.candlepin.dto.manifest.v2.ConsumerDTO;
import org.candlepin.dto.manifest.v2.MetaDTO;
import org.candlepin.dto.manifest.v2.ProductDTO;
import org.candlepin.dto.manifest.v2.SubscriptionDTO;
import org.candlepin.guice.PrincipalProvider;
import org.candlepin.model.CertificateSerial;
import org.candlepin.model.Consumer;
import org.candlepin.model.ConsumerType;
import org.candlepin.model.ConsumerTypeCurator;
import org.candlepin.model.Content;
import org.candlepin.model.EnvironmentCurator;
import org.candlepin.model.IdentityCertificate;
import org.candlepin.model.KeyPairData;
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
import org.candlepin.pki.CryptoManager;
import org.candlepin.pki.Scheme;
import org.candlepin.pki.Signer;
import org.candlepin.pki.certs.CertificateCreationException;
import org.candlepin.pki.certs.ConcurrentContentPayloadCreationException;
import org.candlepin.pki.certs.SCACertificateGenerator;
import org.candlepin.test.CryptoUtil;
import org.candlepin.test.TestUtil;
import org.candlepin.util.ObjectMapperFactory;
import org.candlepin.version.VersionUtil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.KeyException;
import java.security.KeyPair;
import java.security.Signature;
import java.security.cert.CertificateEncodingException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.Base64;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@ExtendWith(MockitoExtension.class)
class ExporterV2Test {

    public static final String TEST_EXPORT_USER = "testExportUser";
    @Mock
    private PrincipalProvider principalProvider;
    @Mock
    private ConsumerTypeCurator consumerTypeCurator;
    @Mock
    private EnvironmentCurator environmentCurator;
    @Mock
    private OwnerCurator ownerCurator;
    @Mock
    private PoolCurator poolCurator;
    @Mock
    private ProductCurator productCurator;

    @Mock
    private SCACertificateGenerator scaCertificateGenerator;
    @TempDir
    private Path workDirectory;

    private DevConfig config;
    private ObjectMapper mapper;
    private CryptoManager cryptoManager;
    private ModelTranslator modelTranslator;

    private final ConsumerType systemType = new ConsumerType("system").setId("ct-1");

    @BeforeEach
    void setUp() {
        this.config = TestConfig.defaults();
        this.mapper = ObjectMapperFactory.getSyncObjectMapper(this.config);
        this.cryptoManager = CryptoUtil.getCryptoManager(this.config);
        this.modelTranslator = new StandardTranslator(consumerTypeCurator, environmentCurator, ownerCurator
        );

        config.setProperty(ConfigProperties.SYNC_WORK_DIR, this.workDirectory.toString());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    public void testExportV2(boolean filterNamespaces) throws Exception {
        this.config.setProperty(ConfigProperties.EXPORT_FILTER_NON_GLOBAL_NAMESPACE, Boolean.toString(filterNamespaces));

        Owner owner = TestUtil.createOwner("Example-Corporation");

        Product prod12345 = TestUtil.createProduct("12345", "RHEL Product");
        prod12345.setMultiplier(1L);
        prod12345.setCreated(new Date());
        prod12345.setUpdated(new Date());
        prod12345.setAttributes(Collections.emptyMap());
        prod12345.setProductContent(List.of(
            new ProductContent(
                prod12345,
                new Content("content-12345")
                    .setContentUrl("context-12345/url")
                    .setName("Content-12345")
                    .setNamespace("ns-12345"),
                true)
        ));

        Product mktProd = TestUtil.createProduct("MKT-prod", "RHEL Product");
        mktProd.setUuid("mkt-product-uuid");
        mktProd.setMultiplier(1L);
        mktProd.setCreated(new Date());
        mktProd.setUpdated(new Date());
        mktProd.setAttributes(Collections.emptyMap());

        Product mktSubProd = TestUtil.createProduct("MKT-sub-prod", "Sub Product");
        mktSubProd.setMultiplier(1L);
        mktSubProd.setCreated(new Date());
        mktSubProd.setUpdated(new Date());
        mktSubProd.setAttributes(Collections.emptyMap());

        Product subProvidedProduct332211 = TestUtil.createProduct("332211", "Sub Product");
        subProvidedProduct332211.setMultiplier(1L);
        subProvidedProduct332211.setCreated(new Date());
        subProvidedProduct332211.setUpdated(new Date());
        subProvidedProduct332211.setAttributes(Collections.emptyMap());

        Product subNamespacedProduct = TestUtil.createProduct("namespaced-product", "Namespaced Product");
        subNamespacedProduct.setMultiplier(1L);
        subNamespacedProduct.setCreated(new Date());
        subNamespacedProduct.setUpdated(new Date());
        subNamespacedProduct.setNamespace("namespaced");
        subNamespacedProduct.setAttributes(Collections.emptyMap());

        Content sharedContent = new Content("shared-content");
        mktProd.addContent(sharedContent, true);
        mktSubProd.addContent(sharedContent, false);
        mktProd.addProvidedProduct(prod12345);
        mktProd.addProvidedProduct(subNamespacedProduct);
        mktProd.addProvidedProduct(subProvidedProduct332211);
        mktProd.setDerivedProduct(mktSubProd);
        mktSubProd.addProvidedProduct(subProvidedProduct332211);

        Pool pool = TestUtil.createPool(owner)
            .setId("MockedPoolId")
            .setProduct(mktProd)
            .setSubscriptionId("subscription");

        Pool secondPool = TestUtil.createPool(owner)
            .setId("SecondPoolId")
            .setProduct(mktProd)
            .setSubscriptionId(pool.getSubscriptionId());

        when(this.poolCurator.listByOwnerTypeWithNamespaceFilter(owner.getId(), filterNamespaces, Pool.PoolType.NORMAL))
            .thenReturn(List.of(this.projectPool(pool), this.projectPool(secondPool)));
        when(this.productCurator.getProductsByIdsRecursive(filterNamespaces,
            List.of(mktProd.getUuid())))
            .thenReturn(filterNamespaces ? List.of(mktProd, mktSubProd, prod12345, subProvidedProduct332211) :
                List.of(mktProd, mktSubProd, prod12345, subProvidedProduct332211, subNamespacedProduct));

        Consumer consumer = createCertificateConsumer(owner);
        IdentityCertificate idcert = consumer.getIdCert();

        SCACertificate storedCertificate = new SCACertificate();
        storedCertificate.setCert("stored consumer certificate");
        SCACertificate certificate = createTestCertificate(consumer, storedCertificate);

        ExporterV2 exporter = this.createExporter();
        Path export = exporter.getFullExport(consumer);

        this.verifyCertificateContent(consumer, sharedContent);
        assertNotNull(export);
        assertTrue(Files.exists(export));
        assertTrue(Files.isRegularFile(export));
        this.verifySignature(export, this.cryptoManager.getDefaultCryptoScheme());

        Verify.existsIn(export)
            .verify(Paths.get(ExporterV2.CERTIFICATES_DIRECTORY, certificate.getSerial().getId() + ".json"));

        Path metaPath = Paths.get("meta.json");
        Verify.existsIn(export)
            .verify(metaPath);
        Verify.content(export, MetaDTO.class, this::verifyMeta)
            .verify(metaPath);

        verifyConsumer(export, consumer);
        this.verifyIdentityCertificate(export, idcert);

        verifySubscription(export, pool);
        verifySubscription(export, secondPool);
        Verify.isMissing(export)
            .verify(Paths.get(ExporterV2.SUBSCRIPTIONS_DIRECTORY, pool.getSubscriptionId() + ".json"));

        if (filterNamespaces) {
            Verify.isMissing(export)
                .verify(Paths.get(ExporterV2.PRODUCTS_DIRECTORY, subNamespacedProduct.getId() + ".json"));
        }
        else {
            this.verifyProduct(export, subNamespacedProduct);
        }

        verifyProduct(export, prod12345);
        verifyProduct(export, mktProd);
        verifyProduct(export, subProvidedProduct332211);
        verifyProduct(export, mktSubProd);

        exporter.deleteArchive(export);
    }

    private void verifyCertificateContent(Consumer consumer, Content sharedContent) throws Exception {
        ArgumentCaptor<List<ProductContent>> contentCaptor = ArgumentCaptor.captor();
        verify(this.scaCertificateGenerator).generateForContent(eq(consumer), contentCaptor.capture());

        List<ProductContent> content = contentCaptor.getValue();
        assertEquals(3, content.size());
        assertEquals(2L, content.stream()
            .filter(link -> link.getContent() == sharedContent)
            .count());
        assertTrue(content.stream()
            .anyMatch(link -> link.getContent().getId().equals("content-12345") && link.isEnabled()));
        assertEquals(Set.of(true, false), content.stream()
            .filter(link -> link.getContent() == sharedContent)
            .map(ProductContent::isEnabled)
            .collect(Collectors.toSet()));
    }

    private static Stream<Scheme> schemeSource() {
        return CryptoUtil.SUPPORTED_SCHEMES.values().stream();
    }

    @ParameterizedTest
    @MethodSource("schemeSource")
    @NullSource
    void testExportsConsumerUrlsFromSigningScheme(Scheme scheme) throws Exception {
        Consumer consumer = this.createCertificateConsumer(TestUtil.createOwner("Example-Corporation"))
            .setType(new ConsumerType(ConsumerType.ConsumerTypeEnum.CANDLEPIN).setId("manifest-type"));
        this.createTestCertificate(consumer, null);

        Scheme signingScheme = scheme != null ? scheme : this.cryptoManager.getDefaultCryptoScheme();
        String apiUrlKey = ConfigProperties.schemeConfig(signingScheme.name(), ConfigProperties.CRYPTO_SCHEME_API_URL);
        String cdnUrlKey = ConfigProperties.schemeConfig(signingScheme.name(), ConfigProperties.CRYPTO_SCHEME_CDN_URL);
        String apiUrl = null;
        String cdnUrl = null;
        if (scheme != null) {
            CryptoUtil.configureConsumerForSchemes(consumer, scheme);
            apiUrl = "https://api.example.com/" + scheme.name();
            cdnUrl = "https://cdn.example.com/" + scheme.name();
            this.config.setProperty(apiUrlKey, apiUrl);
            this.config.setProperty(cdnUrlKey, cdnUrl);
        }
        else {
            this.config.clearProperty(apiUrlKey);
            this.config.clearProperty(cdnUrlKey);
        }
        this.config.setProperty(ConfigProperties.PREFIX_APIURL, "https://global-api.example.com");

        Path export = this.createExporter().getFullExport(consumer);

        try (FileSystem signedArchive = FileSystems.newFileSystem(export);
            FileSystem archive = FileSystems.newFileSystem(signedArchive.getPath(ExporterV2.CONSUMER_EXPORT_ZIP));
            BufferedReader reader = Files.newBufferedReader(
                archive.getPath(ExporterV2.UPSTREAM_CONSUMER, ExporterV2.CONSUMER_JSON))) {
            JsonNode consumerJson = this.mapper.readTree(reader);
            assertEquals(apiUrl, consumerJson.path("urlApi").asString(null));
            assertEquals(cdnUrl, consumerJson.path("urlCdn").asString(null));
        }
    }

    @ParameterizedTest
    @MethodSource("schemeSource")
    @NullSource
    public void testSignsManifestWithConsumerScheme(Scheme scheme) throws Exception {
        Consumer consumer = new Consumer()
            .setType(new ConsumerType(ConsumerType.ConsumerTypeEnum.CANDLEPIN).setId("manifest-type"));
        if (scheme != null) {
            CryptoUtil.configureConsumerForSchemes(consumer, scheme);
        }
        Scheme expected = scheme != null ? scheme : this.cryptoManager.getDefaultCryptoScheme();
        ExporterV2 exporter = this.createExporter(this.cryptoManager, consumer);

        Path export = exporter.getFullExport(consumer);

        this.verifySignature(export, expected);
        try (Stream<Path> files = Files.list(this.workDirectory)) {
            assertEquals(List.of(export), files.toList());
        }
        exporter.deleteArchive(export);
        this.assertWorkDirectoryEmpty();
    }

    @Test
    public void testEmptyCapabilitiesUseDefaultScheme() throws Exception {
        Consumer consumer = new Consumer()
            .setType(new ConsumerType(ConsumerType.ConsumerTypeEnum.CANDLEPIN).setId("manifest-type"))
            .setSupportedKeyAlgorithmOids(Set.of())
            .setSupportedSignatureAlgorithmOids(Set.of());
        ExporterV2 exporter = this.createExporter(this.cryptoManager, consumer);

        Path export = exporter.getFullExport(consumer);

        this.verifySignature(export, this.cryptoManager.getDefaultCryptoScheme());
        exporter.deleteArchive(export);
        this.assertWorkDirectoryEmpty();
    }

    @Test
    public void testRejectsUnsupportedSchemesBeforeGatheringData() throws IOException {
        Consumer consumer = CryptoUtil.configureConsumerWithNoSelectableScheme(new Consumer()
            .setType(new ConsumerType(ConsumerType.ConsumerTypeEnum.CANDLEPIN).setId("manifest-type")));
        ExportDataAggregator aggregator = mock(ExportDataAggregator.class);
        ExporterV2 exporter = new ExporterV2(this.mapper, aggregator, this.cryptoManager);

        ExportCreationException exception = assertThrows(ExportCreationException.class,
            () -> exporter.getFullExport(consumer));

        assertInstanceOf(CryptoCapabilitiesException.class, exception.getCause());
        verifyNoInteractions(aggregator);
        this.assertWorkDirectoryEmpty();
    }

    @Test
    public void testCleansUpAfterCertificateEncodingFailure() throws Exception {
        Consumer consumer = new Consumer();
        CryptoManager manager = mock(CryptoManager.class);
        X509Certificate certificate = mock(X509Certificate.class);
        CertificateEncodingException failure = new CertificateEncodingException("Cannot encode certificate");
        when(certificate.getEncoded()).thenThrow(failure);
        Scheme original = this.cryptoManager.getDefaultCryptoScheme();
        Scheme scheme = new Scheme(original.name(), certificate, original.privateKey(),
            original.signatureAlgorithm(), original.keyAlgorithm(), original.keySize());
        when(manager.getCryptoScheme(consumer)).thenReturn(scheme);
        ExporterV2 exporter = this.createExporter(manager, consumer);

        ExportCreationException exception = assertThrows(ExportCreationException.class,
            () -> exporter.getFullExport(consumer));

        assertSame(failure, exception.getCause());
        this.assertWorkDirectoryEmpty();
    }

    @Test
    public void testCleansUpAfterSigningFailure() throws Exception {
        Consumer consumer = new Consumer();
        CryptoManager manager = mock(CryptoManager.class);
        Scheme scheme = this.cryptoManager.getDefaultCryptoScheme();
        Signer signer = mock(Signer.class);
        org.candlepin.pki.SignatureException failure = new org.candlepin.pki.SignatureException("Cannot sign");
        when(manager.getSigner(scheme)).thenReturn(signer);
        when(signer.sign(any(InputStream.class))).thenThrow(failure);
        when(manager.getCryptoScheme(consumer)).thenReturn(scheme);
        ExporterV2 exporter = this.createExporter(manager, consumer);

        ExportCreationException exception = assertThrows(ExportCreationException.class,
            () -> exporter.getFullExport(consumer));

        assertSame(failure, exception.getCause());
        assertEquals("Unable to sign export archive", exception.getMessage());
        this.assertWorkDirectoryEmpty();
    }

    @Test
    public void testRejectsNullConsumer() throws IOException {
        ExporterV2 exporter = new ExporterV2(this.mapper,
            new ExportDataAggregator(this.modelTranslator, this.config, this.poolCurator, this.productCurator,
                this.principalProvider, this.scaCertificateGenerator), this.cryptoManager);

        assertThrows(IllegalArgumentException.class, () -> exporter.getFullExport(null));
        this.assertWorkDirectoryEmpty();
    }

    private ExporterV2 createExporter(CryptoManager manager, Consumer consumer) throws ExportCreationException {
        ExportDataAggregator aggregator = mock(ExportDataAggregator.class);
        CertificateSerial serial = new CertificateSerial();
        serial.setId(42L);
        SCACertificate certificate = new SCACertificate();
        certificate.setSerial(serial);
        certificate.setCert("test certificate");
        certificate.setKey("test private key");
        when(aggregator.aggregate(eq(consumer), anyString())).thenReturn(new ExportData(new MetaDTO(), new ConsumerDTO(),
            Map.of(), Map.of(),
            this.modelTranslator.translate(this.createIdentityCertificate(), CertificateDTO.class),
            this.workDirectory,
            this.modelTranslator.translate(certificate, CertificateDTO.class)));
        return new ExporterV2(this.mapper, aggregator, manager);
    }

    private void assertWorkDirectoryEmpty() throws IOException {
        try (Stream<Path> files = Files.list(this.workDirectory)) {
            assertEquals(List.of(), files.toList());
        }
    }

    private void verifySignature(Path export, Scheme expected) throws Exception {
        try (FileSystem signedArchive = FileSystems.newFileSystem(export);
            FileSystem archive = FileSystems.newFileSystem(signedArchive.getPath("consumer_export.zip"))) {
            SchemeFile scheme;
            try (BufferedReader reader = Files.newBufferedReader(archive.getPath("/scheme.json"))) {
                scheme = this.mapper.readValue(reader, SchemeFile.class);
            }
            assertEquals(expected.name(), scheme.name());
            assertEquals(expected.signatureAlgorithm(), scheme.signatureAlgorithm());
            assertEquals(expected.keyAlgorithm(), scheme.keyAlgorithm());
            assertEquals(Base64.getEncoder().encodeToString(expected.certificate().getEncoded()), scheme.certificate());

            X509Certificate certificate = (X509Certificate) CertificateFactory.getInstance("X.509")
                .generateCertificate(new ByteArrayInputStream(Base64.getDecoder().decode(scheme.certificate())));
            Signature verifier = Signature.getInstance(scheme.signatureAlgorithm(), CryptoUtil.getSecurityProvider());
            verifier.initVerify(certificate);
            byte[] payload = Files.readAllBytes(signedArchive.getPath("consumer_export.zip"));
            byte[] signature = Files.readAllBytes(signedArchive.getPath("signature"));
            verifier.update(payload);
            assertTrue(verifier.verify(signature));
        }
    }

    private IdentityCertificate createIdentityCertificate() {
        IdentityCertificate idcert = new IdentityCertificate();
        idcert.setId("identity-id");
        idcert.setSerial(new CertificateSerial(42L, new Date(10000L)));
        idcert.setCert("-----BEGIN CERTIFICATE-----\nexisting certificate\n-----END CERTIFICATE-----");
        idcert.setKey("-----BEGIN PRIVATE KEY-----\nexisting key\n-----END PRIVATE KEY-----");
        idcert.setCreated(new Date(1000L));
        idcert.setUpdated(new Date(2000L));
        return idcert;
    }

    private void verifyIdentityCertificate(Path export, IdentityCertificate idcert) {
        Verify.content(export, CertificateDTO.class, dto -> {
            assertEquals(idcert.getId(), dto.getId());
            assertEquals(idcert.getCert(), dto.getCertificate());
            assertEquals(idcert.getKey(), dto.getKey());
            assertEquals(idcert.getCreated(), dto.getCreated());
            assertEquals(idcert.getUpdated(), dto.getUpdated());
            assertEquals(idcert.getSerial().getId(), dto.getSerial().getId());
            assertEquals(idcert.getSerial().getSerial(), dto.getSerial().getSerial());
            assertEquals(idcert.getSerial().getExpiration(), dto.getSerial().getExpiration());
            assertEquals(idcert.getSerial().isRevoked(), dto.getSerial().isRevoked());
        }).verify(Paths.get(ExporterV2.UPSTREAM_CONSUMER, idcert.getSerial().getId() + ".json"));
    }

    private void verifyMeta(MetaDTO metaDto) {
        assertEquals(TEST_EXPORT_USER, metaDto.getPrincipalName());
        assertEquals("2.0.0", metaDto.getManifestVersion());
        Map<String, String> version = VersionUtil.getVersionMap();
        assertEquals(version.get("version") + "-" + version.get("release"), metaDto.getVersion());
    }

    private SCACertificate createTestCertificate(Consumer consumer, SCACertificate storedCertificate)
        throws ConcurrentContentPayloadCreationException,
        CryptoCapabilitiesException {
        consumer.setContentAccessCert(storedCertificate);
        CertificateSerial serial = new CertificateSerial();
        serial.setId(42L);
        SCACertificate certificate = new SCACertificate();
        certificate.setSerial(serial);
        certificate.setCert("-----BEGIN CERTIFICATE-----\ncertificate\n-----END CERTIFICATE-----\n" +
            "-----BEGIN ENTITLEMENT DATA-----\npayload\n-----END ENTITLEMENT DATA-----\n" +
            "-----BEGIN SIGNATURE-----\nsignature\n-----END SIGNATURE-----\n");
        certificate.setKey("-----BEGIN PRIVATE KEY-----\nkey\n-----END PRIVATE KEY-----\n");
        when(this.scaCertificateGenerator.generateForContent(eq(consumer), anyList())).thenReturn(certificate);
        return certificate;
    }

    @Test
    public void exportsCertificateAndKeyUnderSerialId() throws Exception {
        Owner owner = TestUtil.createOwner("Example-Corporation");
        Consumer consumer = this.createCertificateConsumer(owner);
        SCACertificate storedCertificate = new SCACertificate();
        storedCertificate.setCert("stored consumer certificate");
        consumer.setContentAccessCert(storedCertificate);
        CertificateSerial serial = new CertificateSerial();
        serial.setId(42L);
        SCACertificate certificate = new SCACertificate();
        certificate.setSerial(serial);
        certificate.setCert("-----BEGIN CERTIFICATE-----\ncertificate\n-----END CERTIFICATE-----\n" +
            "-----BEGIN ENTITLEMENT DATA-----\npayload\n-----END ENTITLEMENT DATA-----\n" +
            "-----BEGIN SIGNATURE-----\nsignature\n-----END SIGNATURE-----\n");
        certificate.setKey("-----BEGIN PRIVATE KEY-----\nkey\n-----END PRIVATE KEY-----\n");
        when(this.scaCertificateGenerator.generateForContent(eq(consumer), anyList())).thenReturn(certificate);

        Path export = this.createExporter()
            .getFullExport(consumer);

        try (FileSystem signedArchive = FileSystems.newFileSystem(export);
            FileSystem archive = FileSystems.newFileSystem(signedArchive.getPath(ExporterV2.CONSUMER_EXPORT_ZIP))) {
            Path directory = archive.getPath(ExporterV2.CERTIFICATES_DIRECTORY);
            String certificateJson = Files.readString(directory.resolve("42.json"));
            CertificateDTO exported = this.mapper.readValue(certificateJson, CertificateDTO.class);
            assertEquals(certificate.getCert(), exported.getCertificate());
            assertEquals(certificate.getKey(), exported.getKey());
            assertEquals(certificate.getSerial().getId(), exported.getSerial().getId());
            assertTrue(this.mapper.readTree(certificateJson).at("/serial/collected").isMissingNode(),
                "SCA certificate serial must not include collected");

            Path identityCertificatePath = archive.getPath(ExporterV2.UPSTREAM_CONSUMER,
                consumer.getIdCert().getSerial().getId() + ".json");
            JsonNode identitySerial = this.mapper.readTree(Files.readString(identityCertificatePath))
                .path("serial");
            assertTrue(identitySerial.isObject(), "Identity certificate must include a serial object");
            assertFalse(identitySerial.has("collected"), "Identity certificate serial must not include collected");

            try (Stream<Path> files = Files.list(directory)) {
                assertEquals(List.of("42.json"), files.map(path -> path.getFileName()
                        .toString())
                    .toList());
            }
            assertTrue(Files.exists(archive.getPath(ExporterV2.META_JSON)));
            assertTrue(Files.exists(archive.getPath(ExporterV2.UPSTREAM_CONSUMER, ExporterV2.CONSUMER_JSON)));
        }
        verify(this.scaCertificateGenerator).generateForContent(eq(consumer), anyList());
        assertSame(storedCertificate, consumer.getContentAccessCert());
        assertEquals("stored consumer certificate", storedCertificate.getCert());
    }

    @Test
    void throwsWhenCertificateGenerationFails() throws Exception {
        Owner owner = TestUtil.createOwner("Example-Corporation");
        Consumer consumer = this.createCertificateConsumer(owner);
        when(this.scaCertificateGenerator.generateForContent(eq(consumer), anyList()))
            .thenThrow(CertificateCreationException.class);

        assertThrows(ExportCreationException.class,
            () -> {
                this.createExporter()
                    .getFullExport(consumer);
            });
    }

    private static Stream<Exception> certificateGenerationFailures() {
        return Stream.of(new CryptoCapabilitiesException("unsupported scheme"),
            new ConcurrentContentPayloadCreationException("concurrent payload creation"));
    }

    @ParameterizedTest
    @MethodSource("certificateGenerationFailures")
    void removesArchiveWhenCertificateGenerationFails(Exception failure) throws Exception {
        Owner owner = TestUtil.createOwner("Example-Corporation");
        Consumer consumer = this.createCertificateConsumer(owner);
        when(this.scaCertificateGenerator.generateForContent(eq(consumer), anyList())).thenThrow(failure);

        ExportCreationException actual = assertThrows(ExportCreationException.class,
            () -> this.createExporter()
                .getFullExport(consumer));

        assertSame(failure, actual.getCause());
        assertEquals("Unable to create SCA certificate", actual.getMessage());
        verify(this.scaCertificateGenerator).generateForContent(eq(consumer), anyList());
        try (Stream<Path> files = Files.list(this.workDirectory)) {
            assertFalse(files.findAny()
                .isPresent());
        }
    }

    private Consumer createCertificateConsumer(Owner owner) {
        return new Consumer()
            .setIdCert(this.createIdentityCertificate())
            .setOwner(owner)
            .setType(this.systemType)
            .setName("Export consumer")
            .setUuid("export-consumer");
    }
    private java.util.function.Consumer<ConsumerDTO> createConsumerVerifier(Consumer consumer) {
        return dto -> {
            assertEquals(consumer.getUuid(), dto.getUuid());
            assertEquals(consumer.getName(), dto.getName());
            assertEquals(consumer.getOwner().getId(), dto.getOwnerId());
        };
    }

    private java.util.function.Consumer<SubscriptionDTO> createSubscriptionVerifier(Pool pool) {
        return dto -> {
            assertEquals(pool.getCreated(), dto.getCreated());
            assertEquals(pool.getUpdated(), dto.getUpdated());
            assertEquals(pool.getSubscriptionId(), dto.getSubscriptionId());
            assertEquals(pool.getAccountNumber(), dto.getAccountNumber());
            assertEquals(pool.getContractNumber(), dto.getContractNumber());
            assertEquals(pool.getProductId(), dto.getProductId());
            assertEquals(pool.getStartDate(), dto.getStartDate());
            assertEquals(pool.getEndDate(), dto.getEndDate());
        };
    }

    private java.util.function.Consumer<ProductDTO> createProductVerifier(Product product) {
        return dto -> {
            assertEquals(product.getId(), dto.getId());
            assertEquals(product.getName(), dto.getName());
            Set<String> expectedProvidedProducts = product.getProvidedProducts().stream()
                .map(Product::getId)
                .collect(Collectors.toSet());
            Set<String> actualProvidedProducts = dto.getProvidedProducts();
            assertEquals(expectedProvidedProducts, actualProvidedProducts);
            Set<String> expectedContent = product.getProductContent().stream()
                .map(ProductContent::getContent)
                .map(Content::getId)
                .collect(Collectors.toSet());
            assertEquals(expectedContent, dto.getProductContent().keySet());
        };
    }

    private void verifyConsumer(Path archive, Consumer consumer) {
        Path consumerPath = Paths.get(ExporterV2.UPSTREAM_CONSUMER, ExporterV2.CONSUMER_JSON);
        Verify.existsIn(archive)
            .verify(consumerPath);
        Verify.content(archive, ConsumerDTO.class, createConsumerVerifier(consumer))
            .verify(consumerPath);
    }

    private void verifySubscription(Path archive, Pool pool) {
        Path subscriptionPath = Paths.get(ExporterV2.SUBSCRIPTIONS_DIRECTORY, pool.getId() + ".json");
        Verify.existsIn(archive)
            .verify(subscriptionPath);
        Verify.content(archive, SubscriptionDTO.class, createSubscriptionVerifier(pool))
            .verify(subscriptionPath);
    }

    private void verifyProduct(Path archive, Product product) {
        Path productPath = Paths.get(ExporterV2.PRODUCTS_DIRECTORY, product.getId() + ".json");
        Verify.existsIn(archive)
            .verify(productPath);
        Verify.content(archive, ProductDTO.class, createProductVerifier(product))
            .verify(productPath);
    }

    @FunctionalInterface
    interface Verify {
        void verify(Path path);

        static Verify verifyOn(Path archive, Verify test) {
            return path -> {
                try (FileSystem signedArchive = FileSystems.newFileSystem(URI.create("jar:" + archive.toUri()), Map.of());
                    FileSystem fs = FileSystems.newFileSystem(signedArchive.getPath("consumer_export.zip"))) {
                    test.verify(fs.getPath(fs.getSeparator())
                        .resolve(path.toString()));
                }
                catch (IOException e) {
                    throw new RuntimeException(String.format("Error in test function on archive '%s'", archive), e);
                }
            };
        }

        static Verify existsIn(Path archive) {
            return verifyOn(archive, path -> assertTrue(Files.exists(path)));
        }

        static Verify isMissing(Path archive) {
            return verifyOn(archive, path -> assertFalse(Files.exists(path)));
        }

        static <T> Verify content(Path archive, Class<T> type, java.util.function.Consumer<T> test) {
            return verifyOn(archive, path -> {
                try (BufferedReader reader = Files.newBufferedReader(path)) {
                    ObjectMapper mapper = ObjectMapperFactory.getObjectMapper();
                    T content = mapper.readValue(reader, type);
                    test.accept(content);
                }
                catch (IOException e) {
                    throw new RuntimeException(
                        String.format("Error in test function on archive '%s' file '%s'", archive, path),
                        e);
                }
            });
        }
    }

    private PoolExportProjection projectPool(Pool pool) {
        return new PoolExportProjection(pool.getId(), pool.getProductUuid(), pool.getProductId(),
            pool.getSubscriptionId(), pool.getCreated(), pool.getUpdated(), pool.getStartDate(), pool.getEndDate(),
            pool.getContractNumber(), pool.getAccountNumber());
    }

    private ExporterV2 createExporter() {
        Principal principal = Mockito.mock(Principal.class);
        when(this.principalProvider.get()).thenReturn(principal);
        when(principal.getName()).thenReturn(TEST_EXPORT_USER);
        when(this.consumerTypeCurator.getConsumerType(any())).thenReturn(this.systemType);
        return new ExporterV2(
            this.mapper,
            new ExportDataAggregator(this.modelTranslator, this.config, this.poolCurator, this.productCurator,
                this.principalProvider, this.scaCertificateGenerator),
            this.cryptoManager
        );
    }

    private KeyPairData generateConsumerKeyPairData(Scheme scheme) throws KeyException {
        if (scheme == null) {
            scheme = this.cryptoManager.getDefaultCryptoScheme();
        }

        KeyPair keypair = CryptoUtil.generateKeyPair(scheme);

        return new KeyPairData()
            .setPublicKeyData(keypair.getPublic()
                .getEncoded())
            .setPrivateKeyData(keypair.getPrivate()
                .getEncoded())
            .setAlgorithm(scheme.keyAlgorithm());
    }
}
