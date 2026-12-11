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
import org.candlepin.dto.api.server.v1.UpstreamConsumerDTOArrayElement;
import org.candlepin.model.UpstreamConsumer;
import org.candlepin.util.Util;

import java.util.Date;

/**
 * Test suite for the UpstreamConsumerArrayElementTranslator class
 */
class UpstreamConsumerArrayElementTranslatorTest extends
    AbstractTranslatorTest<UpstreamConsumer, UpstreamConsumerDTOArrayElement,
    UpstreamConsumerArrayElementTranslator> {

    protected UpstreamConsumerArrayElementTranslator translator =
        new UpstreamConsumerArrayElementTranslator();
    protected ConsumerTypeTranslatorTest consumerTypeTranslatorTest =
        new ConsumerTypeTranslatorTest();


    @Override
    protected void initModelTranslator(ModelTranslator modelTranslator) {
        this.consumerTypeTranslatorTest.initModelTranslator(modelTranslator);
        modelTranslator.registerTranslator(
            this.translator, UpstreamConsumer.class, UpstreamConsumerDTOArrayElement.class);
    }

    @Override
    protected UpstreamConsumerArrayElementTranslator initObjectTranslator() {
        return this.translator;
    }

    @Override
    protected UpstreamConsumer initSourceObject() {
        UpstreamConsumer consumer = new UpstreamConsumer();
        consumer.setId("consumer_id");
        consumer.setUuid("consumer_uuid");
        consumer.setName("consumer_name");
        consumer.setApiUrl("http://www.url.com");
        consumer.setWebUrl("http://www.url.com");
        consumer.setCdnUrl("http://www.cdn.url.com");
        consumer.setOwnerId("owner_id");
        consumer.setType(this.consumerTypeTranslatorTest.initSourceObject());
        consumer.setCreated(new Date());
        consumer.setUpdated(new Date());

        return consumer;
    }

    @Override
    protected UpstreamConsumerDTOArrayElement initDestinationObject() {
        // Nothing fancy to do here.
        return new UpstreamConsumerDTOArrayElement();
    }

    @Override
    protected void verifyOutput(UpstreamConsumer source, UpstreamConsumerDTOArrayElement dest,
        boolean childrenGenerated) {

        if (source != null) {
            assertThat(dest.getId()).isEqualTo(source.getId());
            assertThat(dest.getUuid()).isEqualTo(source.getUuid());
            assertThat(dest.getName()).isEqualTo(source.getName());
            assertThat(dest.getApiUrl()).isEqualTo(source.getApiUrl());
            assertThat(dest.getWebUrl()).isEqualTo(source.getWebUrl());
            assertThat(dest.getCdnUrl()).isEqualTo(source.getCdnUrl());
            assertThat(dest.getOwnerId()).isEqualTo(source.getOwnerId());
            assertThat(dest.getCreated()).isEqualTo(Util.toDateTime(source.getCreated()));
            assertThat(dest.getUpdated()).isEqualTo(Util.toDateTime(source.getUpdated()));

            if (childrenGenerated) {
                this.consumerTypeTranslatorTest
                    .verifyOutput(source.getType(), dest.getType(), true);
            }
            else {
                assertThat(dest.getType()).isNull();
            }
        }
        else {
            assertThat(dest).isNull();
        }
    }
}
