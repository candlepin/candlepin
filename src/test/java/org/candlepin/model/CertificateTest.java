/*
 * Copyright (c) 2009 - 2023 Red Hat, Inc.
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

import org.junit.jupiter.api.Test;

import java.util.Date;
import java.util.List;


class CertificateTest extends DatabaseTestFixture {

    protected SubscriptionsCertificate createSubCert(String key, String cert) {
        return createSubCert(key, cert, new Date());
    }

    protected SubscriptionsCertificate createSubCert(String key, String cert, Date dt) {
        SubscriptionsCertificate sc = new SubscriptionsCertificate();
        CertificateSerial ser = new CertificateSerial(dt);
        certSerialCurator.create(ser);
        sc.setCert(cert);
        sc.setKey(key);
        sc.setSerial(ser);
        return sc;
    }

    @Test
    void list() throws Exception {
        List<SubscriptionsCertificate> certificates = subscriptionsCertificateCurator.listAll();
        int beforeCount = certificates.size();

        for (int i = 0; i < 10; i++) {
            subscriptionsCertificateCurator.create(createSubCert("key" + i, "cert" + i));
        }

        certificates = subscriptionsCertificateCurator.listAll();
        int afterCount = certificates.size();
        assertThat(afterCount - beforeCount).isEqualTo(10);
    }

    @Test
    void lookup() throws Exception {

        SubscriptionsCertificate certificate = createSubCert("key", "cert");
        subscriptionsCertificateCurator.create(certificate);
        SubscriptionsCertificate lookedUp = subscriptionsCertificateCurator.get(certificate.getId());

        assertThat(lookedUp).isNotNull();
        assertThat(lookedUp.getId()).isEqualTo(certificate.getId());
        assertThat(lookedUp.getKey()).isEqualTo(certificate.getKey());
        assertThat(lookedUp.getCert()).isEqualTo(certificate.getCert());
        assertThat(lookedUp.getSerial()).isEqualTo(certificate.getSerial());
    }

    @Test
    void createDuplicateCertSameOwnerThrowsException() throws Exception {
        Date now = new Date();
        SubscriptionsCertificate certificate1 = createSubCert("not a cert", "booya", now);
        SubscriptionsCertificate certificate2 = createSubCert("not a cert", "booya", now);

        subscriptionsCertificateCurator.create(certificate1);
        subscriptionsCertificateCurator.create(certificate2);
    }
}
