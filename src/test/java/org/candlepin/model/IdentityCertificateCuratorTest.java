/*
 * Copyright (c) 2009 - 2025 Red Hat, Inc.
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
package org.candlepin.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.candlepin.test.DatabaseTestFixture;
import org.candlepin.test.TestUtil;
import org.candlepin.util.Util;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

class IdentityCertificateCuratorTest extends DatabaseTestFixture {

    @Test
    void shouldListOnlyExpiredIdCerts() {
        String idCert = createIdCert().getId();
        String include1 = createExpiredIdCertWithConsumer().getId();
        String include2 = createExpiredIdCertWithConsumer().getId();
        String exclude1 = createExpiredIdCertWithUpstreamConsumer().getId();
        String exclude2 = createExpiredIdCertWithUpstreamConsumer().getId();
        String exclude3 = createExpiredManifestIdCert().getId();

        List<CertSerial> expiredCertificates = this.identityCertificateCurator.listAllExpired();

        assertThat(expiredCertificates).hasSize(2);
        Set<String> expiredCertIds = expiredCertificates.stream()
            .map(CertSerial::certId)
            .collect(Collectors.toSet());
        assertThat(expiredCertIds)
                .doesNotContain(idCert)
                .doesNotContain(exclude1)
                .doesNotContain(exclude2)
                .doesNotContain(exclude3)
                .contains(include1)
                .contains(include2);
    }

    @Test
    void noExpiredCertsToList() {
        assertThat(this.identityCertificateCurator.listAllExpired()).hasSize(0);
    }

    @Test
    void deleteById() {
        Set<String> certIds = Set.of(
            createExpiredIdCert().getId(),
            createExpiredIdCert().getId(),
            createIdCert().getId()
        );

        int deletedCerts = this.identityCertificateCurator.deleteByIds(certIds);

        assertThat(deletedCerts).isEqualTo(3);
    }

    @Test
    void nothingToDelete() {
        assertThat(this.identityCertificateCurator.deleteByIds(null)).isZero();
        assertThat(this.identityCertificateCurator.deleteByIds(List.of())).isZero();
        assertThat(this.identityCertificateCurator.deleteByIds(List.of("UnknownId"))).isZero();
    }

    @Test
    void shouldFetchIdCertSerials() {
        Owner owner = createOwner();
        Consumer consumer1 = createConsumerWithIdCert(owner);
        Consumer consumer2 = createConsumerWithIdCert(owner);
        Consumer consumer3 = createConsumerWithIdCert(owner);
        List<CertSerial> expected = List.of(
            new CertSerial(consumer1.getIdCert().getId(), consumer1.getIdCert().getSerial().getId()),
            new CertSerial(consumer2.getIdCert().getId(), consumer2.getIdCert().getSerial().getId()),
            new CertSerial(consumer3.getIdCert().getId(), consumer3.getIdCert().getSerial().getId())
        );

        List<CertSerial> serials = this.identityCertificateCurator.listCertSerials(List.of(
            consumer1.getUuid(), consumer2.getUuid(), consumer3.getUuid()
        ));

        assertThat(serials)
            .containsExactlyInAnyOrderElementsOf(expected);
    }

    private Consumer createConsumerWithIdCert(Owner owner) {
        IdentityCertificate idCert = createIdCert();
        Consumer consumer = createConsumer(owner)
            .setIdCert(idCert);
        return this.consumerCurator.saveOrUpdate(consumer);
    }

    private IdentityCertificate createExpiredIdCert() {
        IdentityCertificate idCert = TestUtil.createIdCert(Util.yesterday());
        return saveCert(idCert);
    }

    private IdentityCertificate createExpiredIdCertWithConsumer() {
        IdentityCertificate idCert = TestUtil.createIdCert(Util.yesterday());
        Owner owner = createOwner();
        Consumer consumer = createConsumer(owner);
        idCert = saveCert(idCert);
        consumer.setIdCert(idCert);
        consumerCurator.update(consumer);
        return idCert;
    }

    private IdentityCertificate createExpiredIdCertWithUpstreamConsumer() {
        IdentityCertificate idCert = TestUtil.createIdCert(Util.yesterday());
        Owner owner = createOwner();
        UpstreamConsumer upstream = new UpstreamConsumer();
        upstream.setUuid(TestUtil.randomString("uuid"));
        upstream.setName(TestUtil.randomString("upstream"));
        upstream.setType(createConsumerType());
        owner.setUpstreamConsumer(upstream);
        idCert = saveCert(idCert);
        upstream.setIdCert(idCert);
        ownerCurator.saveOrUpdate(owner);
        return idCert;
    }

    private IdentityCertificate createExpiredManifestIdCert() {
        IdentityCertificate idCert = TestUtil.createIdCert(Util.yesterday());
        Owner owner = createOwner();
        Consumer consumer = createConsumer(owner, createConsumerType(true));
        idCert = saveCert(idCert);
        consumer.setIdCert(idCert);
        ownerCurator.saveOrUpdate(owner);
        return idCert;
    }

    private IdentityCertificate createIdCert() {
        IdentityCertificate idCert = TestUtil.createIdCert(TestUtil.createDateOffset(2, 0, 0));
        return saveCert(idCert);
    }

    private IdentityCertificate saveCert(IdentityCertificate cert) {
        cert.setId(null);
        certSerialCurator.create(cert.getSerial());
        return identityCertificateCurator.create(cert);
    }

}
