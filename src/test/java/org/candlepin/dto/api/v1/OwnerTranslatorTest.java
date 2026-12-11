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
import org.candlepin.dto.api.server.v1.OwnerDTO;
import org.candlepin.model.Owner;

import java.time.ZoneOffset;
import java.util.Date;


/**
 * Test suite for the OwnerTranslator class
 */
class OwnerTranslatorTest extends
    AbstractTranslatorTest<Owner, OwnerDTO, OwnerTranslator> {

    protected OwnerTranslator translator = new OwnerTranslator();
    protected UpstreamConsumerTranslatorTest upstreamConsumerTranslatorTest =
        new UpstreamConsumerTranslatorTest();
    protected NestedOwnerTranslatorTest nestedOwnerTranslatorTest =
        new NestedOwnerTranslatorTest();

    @Override
    protected void initModelTranslator(ModelTranslator modelTranslator) {
        this.upstreamConsumerTranslatorTest.initModelTranslator(modelTranslator);
        this.nestedOwnerTranslatorTest.initModelTranslator(modelTranslator);
        modelTranslator.registerTranslator(this.translator, Owner.class, OwnerDTO.class);
    }

    @Override
    protected OwnerTranslator initObjectTranslator() {
        return this.translator;
    }

    @Override
    protected Owner initSourceObject() {
        Owner parent = null;

        for (int i = 0; i < 3; ++i) {
            Owner owner = new Owner();

            owner.setId("owner_id-" + i);
            owner.setKey("owner_key-" + i);
            owner.setDisplayName("owner_name-" + i);
            owner.setParentOwner(parent);
            owner.setContentPrefix("content_prefix-" + i);
            owner.setDefaultServiceLevel("service_level-" + i);
            owner.setUpstreamConsumer(this.upstreamConsumerTranslatorTest.initSourceObject());
            owner.setLogLevel("log_level-" + i);
            owner.setAutobindDisabled(true);
            owner.setAutobindHypervisorDisabled(true);
            owner.setContentAccessModeList(String.format("cam%1$d-a,cam%1$d-b,cam%1$d-c", i));
            owner.setContentAccessMode(String.format("cam%d-b", i));
            owner.setLastRefreshed(new Date());
            owner.setClaimed(false);
            owner.setClaimantOwner("claimant" + i);

            parent = owner;
        }

        return parent;
    }

    @Override
    protected OwnerDTO initDestinationObject() {
        // Nothing fancy to do here.
        return new OwnerDTO();
    }

    @Override
    protected void verifyOutput(Owner source, OwnerDTO dest, boolean childrenGenerated) {
        if (source != null) {
            assertThat(dest.getId()).isEqualTo(source.getId());
            assertThat(dest.getKey()).isEqualTo(source.getKey());
            assertThat(dest.getDisplayName()).isEqualTo(source.getDisplayName());
            assertThat(dest.getContentPrefix()).isEqualTo(source.getContentPrefix());
            assertThat(dest.getDefaultServiceLevel()).isEqualTo(source.getDefaultServiceLevel());
            assertThat(dest.getLogLevel()).isEqualTo(source.getLogLevel());
            assertThat(dest.getAutobindDisabled()).isEqualTo(source.isAutobindDisabled());
            assertThat(dest.getContentAccessMode()).isEqualTo(source.getContentAccessMode());
            assertThat(dest.getContentAccessModeList()).isEqualTo(source.getContentAccessModeList());
            assertThat(dest.getLastRefreshed()).isEqualTo(source.getLastRefreshed() != null ? source.getLastRefreshed()
                .toInstant().atOffset(ZoneOffset.UTC) : null);

            if (childrenGenerated) {
                this.nestedOwnerTranslatorTest.verifyOutput(source.getParentOwner(),
                    dest.getParentOwner(), childrenGenerated);
            }
            else {
                assertThat(dest.getUpstreamConsumer()).isNull();
            }

            if (childrenGenerated) {
                this.upstreamConsumerTranslatorTest.verifyOutput(source.getUpstreamConsumer(),
                    dest.getUpstreamConsumer(), true);
            }
            else {
                assertThat(dest.getUpstreamConsumer()).isNull();
            }
        }
        else {
            assertThat(dest).isNull();
        }
    }
}
