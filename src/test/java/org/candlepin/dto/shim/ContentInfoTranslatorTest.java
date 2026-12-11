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
package org.candlepin.dto.shim;

import static org.assertj.core.api.Assertions.assertThat;

import org.candlepin.dto.AbstractTranslatorTest;
import org.candlepin.dto.ModelTranslator;
import org.candlepin.dto.api.server.v1.ContentDTO;
import org.candlepin.model.dto.ContentData;
import org.candlepin.service.model.ContentInfo;

import java.util.Arrays;


/**
 * Test suite for the UpstreamConsumerTranslator class
 */
class ContentInfoTranslatorTest extends
    AbstractTranslatorTest<ContentInfo, ContentDTO, ContentInfoTranslator> {

    protected ContentInfoTranslator translator = new ContentInfoTranslator();

    @Override
    protected void initModelTranslator(ModelTranslator modelTranslator) {
        modelTranslator.registerTranslator(this.translator, ContentInfo.class, ContentDTO.class);
    }

    @Override
    protected ContentInfoTranslator initObjectTranslator() {
        return this.translator;
    }

    @Override
    protected ContentInfo initSourceObject() {
        ContentData source = new ContentData();

        source.setUuid(null);
        source.setId("test_value");
        source.setType("test_value");
        source.setLabel("test_value");
        source.setName("test_value");
        source.setVendor("test_value");
        source.setContentUrl("test_value");
        source.setRequiredTags("test_value");
        source.setReleaseVersion("test_value");
        source.setGpgUrl("test_value");
        source.setMetadataExpiration(1234L);
        source.setModifiedProductIds(Arrays.asList("1", "2", "3"));
        source.setArches("test_value");

        return source;
    }

    @Override
    protected ContentDTO initDestinationObject() {
        // Nothing fancy to do here.
        return new ContentDTO();
    }

    @Override
    protected void verifyOutput(ContentInfo source, ContentDTO dto, boolean childrenGenerated) {
        if (source != null) {
            // This DTO does not have any nested objects, so we don't need to worry about the
            // childrenGenerated flag

            assertThat(dto.getId()).isEqualTo(source.getId());
            assertThat(dto.getType()).isEqualTo(source.getType());
            assertThat(dto.getLabel()).isEqualTo(source.getLabel());
            assertThat(dto.getName()).isEqualTo(source.getName());
            assertThat(dto.getVendor()).isEqualTo(source.getVendor());
            assertThat(dto.getContentUrl()).isEqualTo(source.getContentUrl());
            assertThat(dto.getRequiredTags()).isEqualTo(source.getRequiredTags());
            assertThat(dto.getReleaseVer()).isEqualTo(source.getReleaseVersion());
            assertThat(dto.getGpgUrl()).isEqualTo(source.getGpgUrl());
            assertThat(dto.getMetadataExpire()).isEqualTo(source.getMetadataExpiration());
            assertThat(dto.getModifiedProductIds()).isEqualTo(source.getRequiredProductIds());
            assertThat(dto.getArches()).isEqualTo(source.getArches());
        }
        else {
            assertThat(dto).isNull();
        }
    }
}
