/*
 * Copyright (c) 2009 - 2024 Red Hat, Inc.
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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;



/**
 * Test suite for the EntitlementCertificateCurator class
 */
class EntitlementCertificateCuratorTest extends DatabaseTestFixture {

    private Owner owner;
    private Consumer consumer;
    private Product product;
    private Pool pool;

    @BeforeEach
    void setup() {
        this.owner = this.createOwner();
        this.consumer = this.createConsumer(this.owner);
        this.product = this.createProduct();
        this.pool = this.createPool(this.owner, this.product);
    }

    @Test
    void listForEntitlementWithNullEntitlement() {
        assertThat(this.entitlementCertificateCurator.listForEntitlement(null))
            .isEmpty();
    }

    @Test
    void listForEntitlementWithNoEntitlement() {
        Entitlement ent1 = this.createEntitlement(this.owner, this.consumer, this.pool);
        Entitlement ent2 = this.createEntitlement(this.owner, this.consumer, this.pool);
        this.createEntitlementCertificate(ent1, "key1", "cert1");

        List<EntitlementCertificate> actual = this.entitlementCertificateCurator.listForEntitlement(ent2);

        assertThat(actual)
            .isEmpty();
    }

    @Test
    void listForEntitlement() {
        Entitlement ent1 = this.createEntitlement(this.owner, this.consumer, this.pool);
        Entitlement ent2 = this.createEntitlement(this.owner, this.consumer, this.pool);

        EntitlementCertificate cert1 = this.createEntitlementCertificate(ent1, "key1", "cert1");
        EntitlementCertificate cert2 = this.createEntitlementCertificate(ent1, "key2", "cert2");
        this.createEntitlementCertificate(ent2, "key2", "cert2");

        List<EntitlementCertificate> actual = this.entitlementCertificateCurator.listForEntitlement(ent1);

        assertThat(actual)
            .containsExactlyInAnyOrder(cert1, cert2);
    }

    @Test
    void listForConsumerWithNullConsumer() {
        assertThat(this.entitlementCertificateCurator.listForConsumer(null))
            .isEmpty();
    }

    @Test
    void listForConsumerWithNoEntitlementCertificates() {
        Entitlement ent = this.createEntitlement(this.owner, this.consumer, this.pool);
        this.createEntitlementCertificate(ent, "key1", "cert1");

        Consumer consumer2 = this.createConsumer(this.owner);

        List<EntitlementCertificate> actual = this.entitlementCertificateCurator.listForConsumer(consumer2);

        assertThat(actual)
            .isEmpty();
    }

    @Test
    void listForConsumer() {
        Date startDate = TestUtil.createDateOffset(0, 0, -7);
        Date endDate = TestUtil.createDateOffset(0, 0, -4);
        Pool expiredPool = this.createPool(this.owner, this.product, 100L, startDate, endDate);

        Consumer consumer2 = this.createConsumer(this.owner);
        Product product2 = this.createProduct();
        Pool pool2 = this.createPool(this.owner, product2);

        Entitlement ent1 = this.createEntitlement(this.owner, this.consumer, this.pool);
        Entitlement ent2 = this.createEntitlement(this.owner, this.consumer, this.pool);
        Entitlement ent3 = this.createEntitlement(this.owner, this.consumer, expiredPool);
        Entitlement ent4 = this.createEntitlement(this.owner, consumer2, pool2);

        EntitlementCertificate cert1 = this.createEntitlementCertificate(ent1, "key1", "cert1");
        EntitlementCertificate cert2 = this.createEntitlementCertificate(ent2, "key2", "cert2");

        // Certificate from expired pool
        this.createEntitlementCertificate(ent3, "key3", "cert3");
        // Certificate from another consumer
        this.createEntitlementCertificate(ent4, "key4", "cert4");

        List<EntitlementCertificate> actual = this.entitlementCertificateCurator.listForConsumer(consumer);

        assertThat(actual)
            .containsExactlyInAnyOrder(cert1, cert2);
    }

    @Test
    void deleteSingleCertBySingleEntitlementId() {
        Entitlement ent1 = this.createEntitlement(this.owner, this.consumer, this.pool);
        Entitlement ent2 = this.createEntitlement(this.owner, this.consumer, this.pool);

        EntitlementCertificate cert1 = this.createEntitlementCertificate(ent1, "key1", "cert1");
        EntitlementCertificate cert2a = this.createEntitlementCertificate(ent2, "key2a", "cert2a");
        EntitlementCertificate cert2b = this.createEntitlementCertificate(ent2, "key2b", "cert2b");

        // Verify initial state
        assertThat(ent1.getId()).isNotNull();
        assertThat(ent2.getId()).isNotNull();
        assertThat(ent2.getId()).isNotEqualTo(ent1.getId());

        assertThat(cert1.getId()).isNotNull();
        assertThat(cert2a.getId()).isNotNull();
        assertThat(cert2b.getId()).isNotNull();

        this.entitlementCertificateCurator.clear();

        // Verify that we can fetch all three certs generally
        Collection<EntitlementCertificate> certs = this.entitlementCertificateCurator.listAll();
        assertThat(certs).isNotNull();
        assertThat(certs).hasSize(3);

        this.entitlementCertificateCurator.clear();

        // Delete certs for ent1, verify we have one cert remaining
        int count = this.entitlementCertificateCurator.deleteByEntitlementIds(ent1.getId());
        assertThat(count).isOne();

        // Verify state after deletion
        certs = this.entitlementCertificateCurator.listAll();
        assertThat(certs).isNotNull();
        assertThat(certs).hasSize(2);

        ent1 = this.entitlementCurator.get(ent1.getId());
        assertThat(ent1).isNotNull();
        assertThat(ent1.getCertificates()).isNotNull();
        assertThat(ent1.getCertificates()).hasSize(0);

        ent2 = this.entitlementCurator.get(ent2.getId());
        assertThat(ent2).isNotNull();
        assertThat(ent2.getCertificates()).isNotNull();
        assertThat(ent2.getCertificates()).hasSize(2);

        Set<String> remaining = ent2.getCertificates().stream()
            .map(c -> c.getId())
            .collect(Collectors.toSet());

        assertThat(remaining)
                .contains(cert2a.getId())
                .contains(cert2b.getId());
    }

    @Test
    void deleteMultipleCertsBySingleEntitlementId() {
        Entitlement ent1 = this.createEntitlement(this.owner, this.consumer, this.pool);
        Entitlement ent2 = this.createEntitlement(this.owner, this.consumer, this.pool);

        EntitlementCertificate cert1 = this.createEntitlementCertificate(ent1, "key1", "cert1");
        EntitlementCertificate cert2a = this.createEntitlementCertificate(ent2, "key2a", "cert2a");
        EntitlementCertificate cert2b = this.createEntitlementCertificate(ent2, "key2b", "cert2b");

        // Verify initial state
        assertThat(ent1.getId()).isNotNull();
        assertThat(ent2.getId()).isNotNull();
        assertThat(ent2.getId()).isNotEqualTo(ent1.getId());

        assertThat(cert1.getId()).isNotNull();
        assertThat(cert2a.getId()).isNotNull();
        assertThat(cert2b.getId()).isNotNull();

        this.entitlementCertificateCurator.clear();

        // Verify that we can fetch all three certs generally
        Collection<EntitlementCertificate> certs = this.entitlementCertificateCurator.listAll();
        assertThat(certs).isNotNull();
        assertThat(certs).hasSize(3);

        this.entitlementCertificateCurator.clear();

        // Delete certs for ent1, verify we have one cert remaining
        int count = this.entitlementCertificateCurator.deleteByEntitlementIds(ent2.getId());
        assertThat(count).isEqualTo(2);

        // Verify state after deletion
        certs = this.entitlementCertificateCurator.listAll();
        assertThat(certs).isNotNull();
        assertThat(certs).hasSize(1);

        ent1 = this.entitlementCurator.get(ent1.getId());
        assertThat(ent1).isNotNull();
        assertThat(ent1.getCertificates()).isNotNull();
        assertThat(ent1.getCertificates()).hasSize(1);

        Set<String> remaining = ent1.getCertificates().stream()
            .map(c -> c.getId())
            .collect(Collectors.toSet());

        assertThat(remaining).contains(cert1.getId());

        ent2 = this.entitlementCurator.get(ent2.getId());
        assertThat(ent2).isNotNull();
        assertThat(ent2.getCertificates()).isNotNull();
        assertThat(ent2.getCertificates()).hasSize(0);

    }

    @Test
    void deleteDoesntAffectUnsavedCerts() {
        Entitlement ent1 = this.createEntitlement(this.owner, this.consumer, this.pool);
        EntitlementCertificate cert1 = this.createEntitlementCertificate(ent1, "key1", "cert1");

        // Verify initial state
        assertThat(ent1.getId()).isNotNull();
        assertThat(cert1.getId()).isNotNull();

        // Create a new, unsaved cert
        EntitlementCertificate certN = new EntitlementCertificate();
        CertificateSerial certSerial = new CertificateSerial(new Date());
        this.certSerialCurator.create(certSerial);

        certN.setKeyAsBytes("keyN".getBytes());
        certN.setCertAsBytes("certN".getBytes());
        certN.setSerial(certSerial);

        ent1.addCertificate(certN);

        // Delete existing certs for ent1, without affecting the new, unsaved cert.
        int count = this.entitlementCertificateCurator.deleteByEntitlementIds(ent1.getId());
        assertThat(count).isOne();

        // Merge the changes on entitlement; we should end up with the entitlement only having the
        // new cert
        ent1 = this.entitlementCurator.merge(ent1);
        this.entitlementCurator.clear();

        ent1 = this.entitlementCurator.get(ent1.getId());
        assertThat(ent1).isNotNull();
        assertThat(ent1.getCertificates()).isNotNull();
        assertThat(ent1.getCertificates()).hasSize(1);

        // Verify the serial on the remaining cert is what we expect it to be
        EntitlementCertificate remaining = ent1.getCertificates().iterator().next();
        CertificateSerial remSerial = remaining.getSerial();

        assertThat(remSerial.getId()).isEqualTo(certSerial.getId());
    }

}
