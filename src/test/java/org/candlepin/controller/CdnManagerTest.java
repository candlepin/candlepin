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
package org.candlepin.controller;

import static org.assertj.core.api.Assertions.assertThat;

import org.candlepin.model.Cdn;
import org.candlepin.model.CdnCertificate;
import org.candlepin.model.CertificateSerial;
import org.candlepin.model.Owner;
import org.candlepin.model.Pool;
import org.candlepin.model.Product;
import org.candlepin.test.DatabaseTestFixture;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Date;


class CdnManagerTest extends DatabaseTestFixture {
    private CdnManager manager;

    @BeforeEach
    @Override
    public void init() throws Exception {
        super.init();
        manager = injector.getInstance(CdnManager.class);
    }

    @Test
    void testCreateCdn() throws Exception {
        Cdn cdn = createCdn("test_cdn");
        Cdn fetched = cdnCurator.getByLabel(cdn.getLabel());
        assertThat(fetched).isNotNull();
        assertThat(fetched.getLabel()).isEqualTo("test_cdn");
    }

    @Test
    void updateCdn() throws Exception {
        Cdn cdn = createCdn("test_cdn");
        assertThat(cdn.getName()).isEqualTo("Test CDN");
        cdn.setName("Updated CDN");
        manager.updateCdn(cdn);

        Cdn fetched = cdnCurator.getByLabel(cdn.getLabel());
        assertThat(fetched).isNotNull();
        assertThat(fetched.getLabel()).isEqualTo(cdn.getLabel());
        assertThat(fetched.getName()).isEqualTo("Updated CDN");
    }

    @Test
    void deleteCdn() throws Exception {
        Cdn cdn = createCdn("test_cdn");
        manager.deleteCdn(cdn);
        assertThat(cdnCurator.getByLabel(cdn.getLabel())).isNull();
    }

    @Test
    void deleteCdnUpdatesPoolAssociation() {
        Cdn cdn = createCdn("MyTestCdn");
        String cdnLabel = cdn.getLabel();

        Owner owner = this.createOwner();

        Product product = this.createProduct();
        Pool pool = this.createPool(owner, product)
            .setCdn(cdn);
        assertThat(pool.getCdn()).isNotNull();

        this.manager.deleteCdn(cdn);

        assertThat(this.cdnCurator.getByLabel(cdnLabel)).isNull();

        Pool updatedPool = this.poolCurator.get(pool.getId());
        assertThat(updatedPool.getCdn()).isNull();
    }

    @Test
    void cdnCertSerialIsRevokedOnCdnDeletion() throws Exception {
        Cdn cdn = createCdn("test_cdn");
        CertificateSerial serial = cdn.getCertificate().getSerial();
        assertThat(serial).isNotNull();
        assertThat(serial.isRevoked()).isFalse();
        manager.deleteCdn(cdn);
        CertificateSerial fetched = certSerialCurator.get(serial.getId());
        assertThat(fetched).isNotNull();
        assertThat(fetched.isRevoked()).isTrue();
    }

    private Cdn createCdn(String label) {
        CertificateSerial serial = certSerialCurator.create(new CertificateSerial(new Date()));
        CdnCertificate cert = new CdnCertificate();
        cert.setKey("key");
        cert.setCert("cert");
        cert.setSerial(serial);

        Cdn cdn = new Cdn(label, "Test CDN", "test.url", cert);
        manager.createCdn(cdn);
        return cdn;
    }

}
