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
package org.candlepin.pki.certs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.mock;

import org.candlepin.config.ConfigProperties;
import org.candlepin.model.CertificateSerial;
import org.candlepin.model.Consumer;
import org.candlepin.model.ConsumerType;
import org.candlepin.model.IdentityCertificate;
import org.candlepin.model.Owner;
import org.candlepin.pki.CryptoCapabilitiesException;
import org.candlepin.pki.CryptoManager;
import org.candlepin.pki.OidUtil;
import org.candlepin.pki.Scheme;
import org.candlepin.pki.util.ConsumerKeyPairGenerator;
import org.candlepin.test.CryptoUtil;
import org.candlepin.test.DatabaseTestFixture;
import org.candlepin.test.TestUtil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.security.KeyException;
import java.security.PrivateKey;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Date;
import java.util.stream.Stream;

class IdentityCertificateGeneratorTest extends DatabaseTestFixture {
    private static final int CERT_DURATION = 1; // in years

    private CryptoManager cryptoManager;

    private IdentityCertificateGenerator identityCertificateGenerator;

    @BeforeEach
    void setUp() throws CertificateException, KeyException {
        this.config.setProperty(ConfigProperties.IDENTITY_CERT_YEAR_ADDENDUM, String.valueOf(CERT_DURATION));

        this.cryptoManager = this.injector.getInstance(CryptoManager.class);

        ConsumerKeyPairGenerator keyPairGenerator =
            new ConsumerKeyPairGenerator(cryptoManager, this.keyPairDataCurator);

        this.identityCertificateGenerator = new IdentityCertificateGenerator(this.config,
            this.cryptoManager,
            CryptoUtil.getPemEncoder(),
            keyPairGenerator,
            this.identityCertificateCurator,
            this.certSerialCurator);
    }

    @Test
    void generateWithNullConsumer() {
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() ->
            this.identityCertificateGenerator.generate(null));
    }

    @Test
    void generateWithExistingIdentityCertificate() throws Exception {
        Owner owner = this.createOwner();
        Consumer consumer = this.createConsumer(owner);
        IdentityCertificate existing = this.createIdCert(consumer);

        IdentityCertificate actual = this.identityCertificateGenerator.generate(consumer);

        assertThat(actual).isNotNull();
        assertIdCert(existing, actual);
    }

    private static Stream<Arguments> schemeSource() {
        return CryptoUtil.SUPPORTED_SCHEMES.values()
            .stream()
            .map(Arguments::of);
    }

    @ParameterizedTest
    @MethodSource("schemeSource")
    void generate(Scheme scheme) throws Exception {
        Owner owner = this.createOwner();
        Consumer consumer = this.createConsumerWithScheme(owner, scheme);
        assertThat(consumer.getIdCert()).isNull();

        IdentityCertificate actual = this.identityCertificateGenerator.generate(consumer);

        assertThat(actual)
            .isNotNull()
            .doesNotReturn(null, IdentityCertificate::getId)
            .doesNotReturn(null, IdentityCertificate::getKey)
            .doesNotReturn(null, IdentityCertificate::getCreated)
            .doesNotReturn(null, IdentityCertificate::getUpdated)
            .doesNotReturn(null, IdentityCertificate::getCertificate)
            .doesNotReturn(null, IdentityCertificate::getSerial);

        IdentityCertificate persistedCert = this.identityCertificateCurator.get(actual.getId());
        assertThat(persistedCert).isNotNull();
        assertIdCert(persistedCert, actual);

        CertificateSerial persistedSerial = this.certSerialCurator.get(actual.getSerial().getId());
        assertThat(persistedSerial).isNotNull();
        assertSerial(persistedSerial, actual.getSerial());

        this.assertScheme(scheme, persistedCert);
    }

    @Test
    void generateWithNoConsumerScheme() throws Exception {
        Owner owner = this.createOwner();
        Consumer consumer = this.createConsumerWithScheme(owner, null);
        assertThat(consumer.getIdCert()).isNull();

        IdentityCertificate actual = this.identityCertificateGenerator.generate(consumer);

        // A certificate should be generated using the default scheme
        assertThat(actual).isNotNull();

        this.assertScheme(this.cryptoManager.getDefaultCryptoScheme(), actual);
    }

    @Test
    void generateWithUnknownConsumerScheme() throws Exception {
        Owner owner = this.createOwner();
        ConsumerType consumerType = new ConsumerType(TestUtil.randomString("label-"))
            .setManifest(false);
        consumerType = this.consumerTypeCurator.create(consumerType);

        Consumer consumer = this.consumerCurator.create(new Consumer()
            .setName(TestUtil.randomString("name-"))
            .setUsername(TestUtil.randomString("username-"))
            .setOwner(owner)
            .setType(consumerType));

        CryptoUtil.configureConsumerWithNoSelectableScheme(consumer);

        assertThatExceptionOfType(CryptoCapabilitiesException.class).isThrownBy(() ->
            this.identityCertificateGenerator.generate(consumer));
    }

    @Test
    void generateWithKeyException() throws Exception {
        Owner owner = this.createOwner();
        Consumer consumer = this.createConsumerWithScheme(owner, null);
        assertThat(consumer.getIdCert()).isNull();

        ConsumerKeyPairGenerator keyPairGenerator = mock(ConsumerKeyPairGenerator.class);

        doThrow(KeyException.class)
            .when(keyPairGenerator)
            .getConsumerKeyPair(any(Scheme.class), eq(consumer));

        IdentityCertificateGenerator generator = new IdentityCertificateGenerator(this.config,
            this.cryptoManager,
            CryptoUtil.getPemEncoder(),
            keyPairGenerator,
            this.identityCertificateCurator,
            this.certSerialCurator);

        assertThatExceptionOfType(CertificateCreationException.class).isThrownBy(() -> generator.generate(consumer));
    }

    @Test
    void regenerateWithNullConsumer() {
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() ->
            this.identityCertificateGenerator.regenerate(null));
    }

    @ParameterizedTest
    @MethodSource("schemeSource")
    void regenerateWithExistingIdentityCertificate(Scheme scheme) throws Exception {
        Owner owner = this.createOwner();
        Consumer consumer = this.createConsumerWithScheme(owner, scheme);
        IdentityCertificate existing = this.createIdCert(consumer);

        IdentityCertificate actual = this.identityCertificateGenerator.regenerate(consumer);

        assertThat(actual)
            .isNotNull()
            .doesNotReturn(existing.getId(), IdentityCertificate::getId)
            .doesNotReturn(existing.getKey(), IdentityCertificate::getKey)
            .doesNotReturn(existing.getCreated(), IdentityCertificate::getCreated)
            .doesNotReturn(existing.getUpdated(), IdentityCertificate::getUpdated)
            .doesNotReturn(existing.getCertificate(), IdentityCertificate::getCertificate);
    }

    @ParameterizedTest
    @MethodSource("schemeSource")
    void regenerate(Scheme scheme) throws Exception {
        Owner owner = this.createOwner();
        Consumer consumer = this.createConsumerWithScheme(owner, scheme);
        assertThat(consumer.getIdCert()).isNull();

        IdentityCertificate actual = this.identityCertificateGenerator.regenerate(consumer);

        assertThat(actual)
            .isNotNull()
            .doesNotReturn(null, IdentityCertificate::getId)
            .doesNotReturn(null, IdentityCertificate::getKey)
            .doesNotReturn(null, IdentityCertificate::getCreated)
            .doesNotReturn(null, IdentityCertificate::getUpdated)
            .doesNotReturn(null, IdentityCertificate::getCertificate)
            .doesNotReturn(null, IdentityCertificate::getSerial);

        IdentityCertificate persistedCert = this.identityCertificateCurator.get(actual.getId());
        assertThat(persistedCert).isNotNull();
        assertIdCert(persistedCert, actual);

        CertificateSerial persistedSerial = this.certSerialCurator.get(actual.getSerial().getId());
        assertThat(persistedSerial).isNotNull();
        assertSerial(persistedSerial, actual.getSerial());

        this.assertScheme(scheme, persistedCert);
    }

    @Test
    void regenerateWithNoConsumerScheme() throws Exception {
        Owner owner = this.createOwner();
        Consumer consumer = this.createConsumerWithScheme(owner, null);
        assertThat(consumer.getIdCert()).isNull();

        IdentityCertificate actual = this.identityCertificateGenerator.regenerate(consumer);

        // A certificate should be generated using the default scheme
        assertThat(actual).isNotNull();

        this.assertScheme(this.cryptoManager.getDefaultCryptoScheme(), actual);
    }

    @Test
    void regenerateWithUnknownConsumerScheme() throws Exception {
        Owner owner = this.createOwner();
        ConsumerType consumerType = new ConsumerType(TestUtil.randomString("label-"))
            .setManifest(false);
        consumerType = this.consumerTypeCurator.create(consumerType);

        Consumer consumer = this.consumerCurator.create(new Consumer()
            .setName(TestUtil.randomString("name-"))
            .setUsername(TestUtil.randomString("username-"))
            .setOwner(owner)
            .setType(consumerType));

        CryptoUtil.configureConsumerWithNoSelectableScheme(consumer);

        assertThatExceptionOfType(CryptoCapabilitiesException.class).isThrownBy(() ->
            this.identityCertificateGenerator.regenerate(consumer));
    }

    @Test
    void regenerateWithKeyException() throws Exception {
        Owner owner = this.createOwner();
        Consumer consumer = this.createConsumerWithScheme(owner, null);
        assertThat(consumer.getIdCert()).isNull();

        ConsumerKeyPairGenerator keyPairGenerator = mock(ConsumerKeyPairGenerator.class);
        doThrow(KeyException.class)
            .when(keyPairGenerator)
            .getConsumerKeyPair(any(Scheme.class), eq(consumer));

        IdentityCertificateGenerator generator = new IdentityCertificateGenerator(this.config,
            this.cryptoManager,
            CryptoUtil.getPemEncoder(),
            keyPairGenerator,
            this.identityCertificateCurator,
            this.certSerialCurator);

        assertThatExceptionOfType(CertificateCreationException.class).isThrownBy(() -> generator.regenerate(consumer));
    }

    private Consumer createConsumerWithScheme(Owner owner, Scheme scheme) {
        ConsumerType consumerType = new ConsumerType(TestUtil.randomString("label-"))
            .setManifest(false);
        consumerType = this.consumerTypeCurator.create(consumerType);

        Consumer consumer = new Consumer()
            .setName(TestUtil.randomString("name-"))
            .setUsername(TestUtil.randomString("username-"))
            .setOwner(owner)
            .setType(consumerType);

        if (scheme != null) {
            CryptoUtil.configureConsumerForSchemes(consumer, scheme);
        }

        return this.consumerCurator.create(consumer);
    }

    private IdentityCertificate createIdCert(Consumer consumer) {
        CertificateSerial serial = this.createSerial(100);

        IdentityCertificate idCert = new IdentityCertificate();
        idCert.setKey(TestUtil.randomString("key-"));
        idCert.setCert(TestUtil.randomString("cert-"));
        idCert.setSerial(serial);

        idCert = this.identityCertificateCurator.create(idCert);

        consumer.setIdCert(idCert);
        this.consumerCurator.update(consumer);

        return idCert;
    }

    private CertificateSerial createSerial(int duration) {
        CertificateSerial serial = new CertificateSerial(TestUtil.createDateOffset(0, 0, duration));

        return this.certSerialCurator.create(serial);
    }

    private void assertIdCert(IdentityCertificate expected, IdentityCertificate actual) {
        assertThat(actual)
            .returns(expected.getId(), IdentityCertificate::getId)
            .returns(expected.getKey(), IdentityCertificate::getKey)
            .returns(expected.getCreated(), IdentityCertificate::getCreated)
            .returns(expected.getUpdated(), IdentityCertificate::getUpdated)
            .returns(expected.getCertificate(), IdentityCertificate::getCertificate);
    }

    private void assertSerial(CertificateSerial expected, CertificateSerial actual) {
        assertThat(actual)
            .returns(expected.getId(), CertificateSerial::getId)
            .returns(expected.getSerial(), CertificateSerial::getSerial)
            .returns(expected.getExpiration(), CertificateSerial::getExpiration)
            .returns(expected.getCreated(), CertificateSerial::getCreated)
            .returns(expected.getUpdated(), CertificateSerial::getUpdated);
    }

    private void assertScheme(Scheme scheme, IdentityCertificate certificate)
        throws KeyException, CertificateException {

        OidUtil oidUtil = CryptoUtil.getOidUtil();

        X509Certificate x509cert = CryptoUtil.extractCertificateFromContainer(certificate);
        String expectedSigAlgorithmOid = oidUtil.getSignatureAlgorithmOid(scheme.signatureAlgorithm())
            .orElseThrow(() -> new RuntimeException("Unable to convert algorithm name to an OID"));

        assertThat(x509cert.getSigAlgOID()).isEqualTo(expectedSigAlgorithmOid);

        PrivateKey privateKey = CryptoUtil.extractPrivateKeyFromContainer(certificate);
        String expectedKeyAlgorithmOid = oidUtil.getKeyAlgorithmOid(scheme.keyAlgorithm())
            .orElseThrow(() -> new RuntimeException("Unable to convert algorithm name to an OID"));

        String actualKeyAlgorithmOid = oidUtil.getKeyAlgorithmOid(privateKey.getAlgorithm())
            .orElseThrow(() -> new RuntimeException("Unable to convert algorithm name to an OID"));

        assertThat(actualKeyAlgorithmOid).isEqualTo(expectedKeyAlgorithmOid);

        // Verify the cert was issued by the scheme's CA cert, and isn't self-signed
        assertThat(x509cert.getIssuerX500Principal())
            .isNotEqualTo(x509cert.getSubjectX500Principal())
            .isEqualTo(scheme.certificate().getSubjectX500Principal());

        assertThat(x509cert.getNotBefore())
            .isNotNull()
            .isBeforeOrEqualTo(new Date());

        Instant endDate = ZonedDateTime.now(ZoneOffset.UTC)
            .plusYears(CERT_DURATION).toInstant();

        assertThat(x509cert.getNotAfter())
            .isNotNull()
            .isCloseTo(endDate, 30000L); // plus or minus 30 seconds
    }

}
