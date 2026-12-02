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

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.candlepin.dto.manifest.v2.CertificateDTO;
import org.candlepin.dto.manifest.v2.ConsumerDTO;
import org.candlepin.dto.manifest.v2.MetaDTO;
import org.candlepin.dto.manifest.v2.ProductDTO;
import org.candlepin.dto.manifest.v2.SubscriptionDTO;
import org.candlepin.model.SCACertificate;
import org.candlepin.pki.Scheme;
import org.candlepin.test.CryptoUtil;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

class ExportDataTest {

    @Test
    void testStoresPreparedExportData() {
        MetaDTO meta = new MetaDTO();
        ConsumerDTO consumer = new ConsumerDTO();
        Map<String, ProductDTO> products = new HashMap<>();
        Map<String, SubscriptionDTO> subscriptions = new HashMap<>();
        Path workDirectory = Paths.get("export-directory");
        CertificateDTO certificate = new CertificateDTO();
        CertificateDTO identityCertificate = new CertificateDTO();
        SCACertificate x509 = new SCACertificate();
        Scheme scheme = CryptoUtil.getCryptoManager().getDefaultCryptoScheme();

        ExportData data = new ExportData(meta, consumer, products, subscriptions, identityCertificate,
            workDirectory, certificate, x509, scheme);

        assertSame(scheme, data.getScheme());
        assertSame(x509, data.getScaCertificate());
        assertSame(meta, data.getMetaDTO());
        assertSame(consumer, data.getConsumerDTO());
        assertSame(products, data.getProducts());
        assertSame(subscriptions, data.getSubscriptions());
        assertSame(workDirectory, data.getWorkDirectory());
        assertSame(certificate, data.getScaCertificateDto());
        assertSame(identityCertificate, data.getIdentityCertificate());
    }

    @Test
    void testRetainsLiveExportMaps() {
        Map<String, ProductDTO> products = new HashMap<>();
        Map<String, SubscriptionDTO> subscriptions = new HashMap<>();
        ExportData data = new ExportData(new MetaDTO(), new ConsumerDTO(), products, subscriptions,
            new CertificateDTO(), Paths.get("export-directory"), new CertificateDTO(), new SCACertificate(), null);
        ProductDTO product = new ProductDTO().setId("product");
        SubscriptionDTO subscription = new SubscriptionDTO().setSubscriptionId("subscription");

        products.put("product", product);
        subscriptions.put("pool", subscription);

        assertSame(product, data.getProducts().get("product"));
        assertSame(subscription, data.getSubscriptions().get("pool"));
    }

    @Test
    void testAllowsAbsentCertificate() {
        ExportData data = new ExportData(new MetaDTO(), new ConsumerDTO(), new HashMap<>(), new HashMap<>(),
            null, Paths.get("export-directory"), null, null, null);

        assertNull(data.getScaCertificateDto());
        assertNull(data.getIdentityCertificate());
    }
}
