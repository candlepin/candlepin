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
package org.candlepin.dto.manifest.v1;

import static org.assertj.core.api.Assertions.assertThat;

import org.candlepin.dto.AbstractTranslatorTest;
import org.candlepin.dto.ModelTranslator;
import org.candlepin.model.Certificate;
import org.candlepin.model.CertificateSerial;
import org.candlepin.model.IdentityCertificate;

import java.util.Date;


/**
 * Test suite for the CertificateTranslator class
 */
class CertificateTranslatorTest extends
    AbstractTranslatorTest<Certificate, CertificateDTO, CertificateTranslator> {

    protected CertificateTranslator translator = new CertificateTranslator();

    protected CertificateSerialTranslatorTest certificateTranslatorTest =
        new CertificateSerialTranslatorTest();

    @Override
    protected void initModelTranslator(ModelTranslator modelTranslator) {
        modelTranslator.registerTranslator(new CertificateSerialTranslator(),
            CertificateSerial.class, CertificateSerialDTO.class);

        modelTranslator.registerTranslator(this.translator, Certificate.class, CertificateDTO.class);
    }

    @Override
    protected CertificateTranslator initObjectTranslator() {
        return this.translator;
    }

    @Override
    protected Certificate initSourceObject() {
        IdentityCertificate cert = new IdentityCertificate();

        cert.setId("123");
        cert.setKey("cert_key");
        cert.setCert("cert_cert");
        cert.setCreated(new Date());
        cert.setUpdated(new Date());
        cert.setSerial(this.certificateTranslatorTest.initSourceObject());

        return cert;
    }

    @Override
    protected CertificateDTO initDestinationObject() {
        // Nothing fancy to do here.
        return new CertificateDTO();
    }

    @Override
    protected void verifyOutput(Certificate source, CertificateDTO dest, boolean childrenGenerated) {
        if (source != null) {
            assertThat(dest.getId()).isEqualTo(source.getId());
            assertThat(dest.getKey()).isEqualTo(source.getKey());
            assertThat(dest.getCertificate()).isEqualTo(source.getCert());
            assertThat(dest.getUpdated()).isEqualTo(source.getUpdated());
            assertThat(dest.getCreated()).isEqualTo(source.getCreated());

            if (childrenGenerated) {
                this.certificateTranslatorTest.verifyOutput(source.getSerial(), dest.getSerial(), true);
            }
            else {
                assertThat(dest.getSerial()).isNull();
            }
        }
        else {
            assertThat(dest).isNull();
        }
    }
}
