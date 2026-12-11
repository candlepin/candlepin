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
package org.candlepin.dto.api.v1;

import static org.assertj.core.api.Assertions.assertThat;

import org.candlepin.dto.AbstractTranslatorTest;
import org.candlepin.dto.ModelTranslator;
import org.candlepin.dto.api.server.v1.ConsumerInstalledProductDTO;
import org.candlepin.model.ConsumerInstalledProduct;
import org.candlepin.util.Util;

import java.util.Date;

/**
 * Test suite for the ConsumerInstalledProductTranslator class
 */
class ConsumerInstalledProductTranslatorTest extends
    AbstractTranslatorTest<ConsumerInstalledProduct, ConsumerInstalledProductDTO,
    ConsumerInstalledProductTranslator> {

    protected ConsumerInstalledProductTranslator cipTranslator = new ConsumerInstalledProductTranslator();

    @Override
    protected void initModelTranslator(ModelTranslator modelTranslator) {
        modelTranslator.registerTranslator(this.cipTranslator, ConsumerInstalledProduct.class,
            ConsumerInstalledProductDTO.class);
    }

    @Override
    protected ConsumerInstalledProductTranslator initObjectTranslator() {
        return this.cipTranslator;
    }

    @Override
    protected ConsumerInstalledProduct initSourceObject() {
        ConsumerInstalledProduct source = new ConsumerInstalledProduct();

        source.setId("test_id");
        source.setProductId("test_product_id");
        source.setProductName("test_product_name");
        source.setVersion("test_version");
        source.setArch("test_arch");
        source.setStatus("test_status");
        source.setStartDate(new Date());
        source.setEndDate(new Date());
        source.setCreated(new Date());
        source.setUpdated(new Date());

        return source;
    }

    @Override
    protected ConsumerInstalledProductDTO initDestinationObject() {
        // Nothing fancy to do here.
        return new ConsumerInstalledProductDTO();
    }

    @Override
    protected void verifyOutput(ConsumerInstalledProduct source, ConsumerInstalledProductDTO dto,
        boolean childrenGenerated) {
        if (source != null) {
            assertThat(dto.getCreated()).isEqualTo(Util.toDateTime(source.getCreated()));
            assertThat(dto.getUpdated()).isEqualTo(Util.toDateTime(source.getUpdated()));
            assertThat(dto.getId()).isEqualTo(source.getId());
            assertThat(dto.getProductId()).isEqualTo(source.getProductId());
            assertThat(dto.getProductName()).isEqualTo(source.getProductName());
            assertThat(dto.getVersion()).isEqualTo(source.getVersion());
            assertThat(dto.getArch()).isEqualTo(source.getArch());
            assertThat(dto.getStatus()).isEqualTo(source.getStatus());
            assertThat(dto.getStartDate()).isEqualTo(Util.toDateTime(source.getStartDate()));
            assertThat(dto.getEndDate()).isEqualTo(Util.toDateTime(source.getEndDate()));
        }
        else {
            assertThat(dto).isNull();
        }
    }
}
