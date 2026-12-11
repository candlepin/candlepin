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
import org.candlepin.dto.api.server.v1.HypervisorIdDTO;
import org.candlepin.model.HypervisorId;
import org.candlepin.util.Util;

import java.util.Date;

/**
 * Test suite for the HypervisorIdTranslator class
 */
class HypervisorIdTranslatorTest extends
    AbstractTranslatorTest<HypervisorId, HypervisorIdDTO, HypervisorIdTranslator> {

    protected HypervisorIdTranslator hypervisorIdTranslator = new HypervisorIdTranslator();

    @Override
    protected void initModelTranslator(ModelTranslator modelTranslator) {
        modelTranslator.registerTranslator(this.hypervisorIdTranslator, HypervisorId.class,
            HypervisorIdDTO.class);
    }

    @Override
    protected HypervisorIdTranslator initObjectTranslator() {
        return this.hypervisorIdTranslator;
    }

    @Override
    protected HypervisorId initSourceObject() {
        HypervisorId source = new HypervisorId();

        source.setId("test_id");
        source.setHypervisorId("test_hypervisor_id");
        source.setReporterId("test_reporter_id");
        source.setCreated(new Date());
        source.setUpdated(new Date());

        return source;
    }

    @Override
    protected HypervisorIdDTO initDestinationObject() {
        // Nothing fancy to do here.
        return new HypervisorIdDTO();
    }

    @Override
    protected void verifyOutput(HypervisorId source, HypervisorIdDTO dto, boolean childrenGenerated) {
        if (source != null) {
            assertThat(dto.getCreated()).isEqualTo(Util.toDateTime(source.getCreated()));
            assertThat(dto.getUpdated()).isEqualTo(Util.toDateTime(source.getUpdated()));
            assertThat(dto.getId()).isEqualTo(source.getId());
            assertThat(dto.getHypervisorId()).isEqualTo(source.getHypervisorId());
            assertThat(dto.getReporterId()).isEqualTo(source.getReporterId());
        }
        else {
            assertThat(dto).isNull();
        }
    }
}
