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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.candlepin.dto.manifest.v2.CertificateDTO;
import org.candlepin.dto.manifest.v2.CertificateSerialDTO;
import org.candlepin.model.CertificateSerial;
import org.candlepin.model.CertificateSerialCurator;
import org.candlepin.model.ContentAccessCertificateCurator;
import org.candlepin.model.IdentityCertificate;
import org.candlepin.model.IdentityCertificateCurator;
import org.candlepin.model.Owner;
import org.candlepin.model.OwnerCurator;
import org.candlepin.model.SCACertificate;
import org.candlepin.model.UpstreamConsumer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.xnap.commons.i18n.I18n;
import org.xnap.commons.i18n.I18nFactory;

import java.math.BigInteger;
import java.util.Date;
import java.util.Locale;

class ManifestV2CertificateInstallerTest {
    private static final String CONSUMER_UUID = "consumer-uuid-12345";

    private IdentityCertificateCurator identityCertificateCurator;
    private ContentAccessCertificateCurator contentAccessCertificateCurator;
    private CertificateSerialCurator serialCurator;
    private OwnerCurator ownerCurator;
    private I18n i18n;
    private ManifestV2CertificateInstaller installer;

    private Owner owner;
    private UpstreamConsumer upstream;
    private CertificateDTO identity;
    private CertificateDTO sca;

    @BeforeEach
    void setup() {
        this.identityCertificateCurator = mock(IdentityCertificateCurator.class);
        this.contentAccessCertificateCurator = mock(ContentAccessCertificateCurator.class);
        this.serialCurator = mock(CertificateSerialCurator.class);
        this.ownerCurator = mock(OwnerCurator.class);
        when(this.serialCurator.create(any())).thenAnswer(call -> call.getArgument(0));
        when(this.serialCurator.merge(any())).thenAnswer(call -> call.getArgument(0));
        when(this.identityCertificateCurator.create(any())).thenAnswer(call -> call.getArgument(0));
        when(this.contentAccessCertificateCurator.create(any())).thenAnswer(call -> call.getArgument(0));
        this.i18n = I18nFactory.getI18n(this.getClass(), Locale.US, I18nFactory.FALLBACK);
        this.installer = new ManifestV2CertificateInstaller(this.identityCertificateCurator,
            this.contentAccessCertificateCurator, this.serialCurator, this.ownerCurator, this.i18n);

        this.owner = new Owner().setId("owner");
        this.upstream = new UpstreamConsumer(CONSUMER_UUID);
        this.owner.setUpstreamConsumer(this.upstream);

        this.identity = new CertificateDTO()
            .setCertificate("-----BEGIN CERTIFICATE-----\nid\n-----END CERTIFICATE-----")
            .setKey("-----BEGIN PRIVATE KEY-----\nid-key\n-----END PRIVATE KEY-----")
            .setSerial(new CertificateSerialDTO().setId(101L).setExpiration(new Date(100000L)));

        this.sca = new CertificateDTO()
            .setCertificate("-----BEGIN CERTIFICATE-----\nsca\n-----END CERTIFICATE-----")
            .setKey("-----BEGIN PRIVATE KEY-----\nsca-key\n-----END PRIVATE KEY-----")
            .setSerial(new CertificateSerialDTO().setId(102L).setExpiration(new Date(200000L)));
    }

    @Test
    void installsIdentityAndScaCertificatesPreservingExactSerials() throws Exception {
        this.installer.install(this.owner, this.identity, this.sca);

        IdentityCertificate installedId = this.upstream.getIdCert();
        assertNotNull(installedId);
        assertEquals(this.identity.getCertificate(), installedId.getCert());
        assertEquals(this.identity.getKey(), installedId.getKey());
        assertNotNull(installedId.getSerial());
        assertEquals(101L, installedId.getSerial().getId());
        assertEquals(BigInteger.valueOf(101L), installedId.getSerial().getSerial());
        assertEquals(this.identity.getSerial().getExpiration(), installedId.getSerial().getExpiration());
        verify(this.serialCurator).create(installedId.getSerial());
        verify(this.identityCertificateCurator).create(installedId);

        SCACertificate installedSca = this.upstream.getContentAccessCert();
        assertNotNull(installedSca);
        assertEquals(this.sca.getCertificate(), installedSca.getCert());
        assertEquals(this.sca.getKey(), installedSca.getKey());
        assertNotNull(installedSca.getSerial());
        assertEquals(102L, installedSca.getSerial().getId());
        assertEquals(BigInteger.valueOf(102L), installedSca.getSerial().getSerial());
        assertEquals(this.sca.getSerial().getExpiration(), installedSca.getSerial().getExpiration());
        verify(this.serialCurator).create(installedSca.getSerial());
        verify(this.contentAccessCertificateCurator).create(installedSca);

        verify(this.ownerCurator).merge(this.owner);
    }

    @Test
    void installUpdatesExistingSerialOnReimport() throws Exception {
        CertificateSerial existingIdSerial = new CertificateSerial(101L, new Date(0L));
        CertificateSerial existingScaSerial = new CertificateSerial(102L, new Date(0L));
        when(this.serialCurator.get(101L)).thenReturn(existingIdSerial);
        when(this.serialCurator.get(102L)).thenReturn(existingScaSerial);

        this.installer.install(this.owner, this.identity, this.sca);

        IdentityCertificate installedId = this.upstream.getIdCert();
        assertNotNull(installedId);
        assertSame(existingIdSerial, installedId.getSerial());
        assertEquals(101L, installedId.getSerial().getId());
        assertEquals(this.identity.getSerial().getExpiration(), existingIdSerial.getExpiration());
        verify(this.serialCurator).merge(existingIdSerial);
        verify(this.identityCertificateCurator).create(installedId);

        SCACertificate installedSca = this.upstream.getContentAccessCert();
        assertNotNull(installedSca);
        assertSame(existingScaSerial, installedSca.getSerial());
        assertEquals(102L, installedSca.getSerial().getId());
        assertEquals(this.sca.getSerial().getExpiration(), existingScaSerial.getExpiration());
        verify(this.serialCurator).merge(existingScaSerial);
        verify(this.contentAccessCertificateCurator).create(installedSca);

        verify(this.ownerCurator).merge(this.owner);
    }

    @Test
    void installRejectsMissingOwnerOrUpstreamConsumer() {
        assertThrows(SyncDataFormatException.class,
            () -> this.installer.install(null, this.identity, this.sca));
        assertThrows(SyncDataFormatException.class,
            () -> this.installer.install(new Owner().setId("owner"), this.identity, this.sca));
    }

    @ParameterizedTest
    @ValueSource(strings = {"nullIdentity", "blankCert", "blankKey"})
    void installRejectsMissingOrIncompleteIdentityMaterial(String scenario) {
        CertificateDTO testIdentity = switch (scenario) {
            case "nullIdentity" -> null;
            case "blankCert" -> new CertificateDTO().setCertificate(" ").setKey(this.identity.getKey());
            case "blankKey" -> new CertificateDTO().setCertificate(this.identity.getCertificate()).setKey("");
            default -> throw new IllegalArgumentException(scenario);
        };

        assertThrows(SyncDataFormatException.class,
            () -> this.installer.install(this.owner, testIdentity, this.sca));
    }

    @ParameterizedTest
    @ValueSource(strings = {"nullSca", "blankCert", "blankKey"})
    void installRejectsMissingOrIncompleteScaMaterial(String scenario) {
        CertificateDTO testSca = switch (scenario) {
            case "nullSca" -> null;
            case "blankCert" -> new CertificateDTO().setCertificate(" ").setKey(this.sca.getKey());
            case "blankKey" -> new CertificateDTO().setCertificate(this.sca.getCertificate()).setKey("");
            default -> throw new IllegalArgumentException(scenario);
        };

        assertThrows(SyncDataFormatException.class,
            () -> this.installer.install(this.owner, this.identity, testSca));
    }

    @ParameterizedTest
    @ValueSource(strings = {"nullSerial", "nullIdAndSerial", "zeroSerial", "negativeSerial", "outOfRange"})
    void installRejectsInvalidSerialMetadata(String scenario) {
        switch (scenario) {
            case "nullSerial" -> this.identity.setSerial(null);
            case "nullIdAndSerial" -> this.identity.setSerial(new CertificateSerialDTO());
            case "zeroSerial" -> this.identity.setSerial(new CertificateSerialDTO().setId(0L));
            case "negativeSerial" -> this.identity.setSerial(
                new CertificateSerialDTO().setSerial(BigInteger.valueOf(-5L)));
            case "outOfRange" -> this.identity.setSerial(
                new CertificateSerialDTO().setSerial(BigInteger.valueOf(Long.MAX_VALUE).add(BigInteger.ONE)));
            default -> throw new IllegalArgumentException(scenario);
        }

        assertThrows(SyncDataFormatException.class,
            () -> this.installer.install(this.owner, this.identity, this.sca));
    }

    @Test
    void installsCertificateWhenOnlyBigIntegerSerialIsPopulated() throws Exception {
        this.identity.setSerial(new CertificateSerialDTO()
            .setSerial(BigInteger.valueOf(202L))
            .setExpiration(new Date(100000L)));

        this.installer.install(this.owner, this.identity, this.sca);

        IdentityCertificate installedId = this.upstream.getIdCert();
        assertNotNull(installedId);
        assertEquals(202L, installedId.getSerial().getId());
        assertEquals(BigInteger.valueOf(202L), installedId.getSerial().getSerial());
    }

    @Test
    void rejectsNullDependencies() {
        assertThrows(NullPointerException.class, () -> new ManifestV2CertificateInstaller(
            null, this.contentAccessCertificateCurator, this.serialCurator, this.ownerCurator, this.i18n));
        assertThrows(NullPointerException.class, () -> new ManifestV2CertificateInstaller(
            this.identityCertificateCurator, null, this.serialCurator, this.ownerCurator, this.i18n));
        assertThrows(NullPointerException.class, () -> new ManifestV2CertificateInstaller(
            this.identityCertificateCurator, this.contentAccessCertificateCurator, null,
            this.ownerCurator, this.i18n));
        assertThrows(NullPointerException.class, () -> new ManifestV2CertificateInstaller(
            this.identityCertificateCurator, this.contentAccessCertificateCurator, this.serialCurator,
            null, this.i18n));
        assertThrows(NullPointerException.class, () -> new ManifestV2CertificateInstaller(
            this.identityCertificateCurator, this.contentAccessCertificateCurator, this.serialCurator,
            this.ownerCurator, null));
    }
}
