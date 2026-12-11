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
import org.candlepin.dto.api.server.v1.ContentDTO;
import org.candlepin.model.Content;

import java.util.List;


/**
 * Test suite for the ContentTranslator class
 */
class ContentTranslatorTest extends
    AbstractTranslatorTest<Content, ContentDTO, ContentTranslator> {

    protected ContentTranslator translator = new ContentTranslator();

    @Override
    protected void initModelTranslator(ModelTranslator modelTranslator) {
        modelTranslator.registerTranslator(this.translator, Content.class, ContentDTO.class);
    }

    @Override
    protected ContentTranslator initObjectTranslator() {
        return this.translator;
    }

    @Override
    protected Content initSourceObject() {
        return new Content("test_value")
            .setUuid("test_value")
            .setType("test_value")
            .setLabel("test_value")
            .setName("test_value")
            .setVendor("test_value")
            .setContentUrl("test_value")
            .setRequiredTags("test_value")
            .setReleaseVersion("test_value")
            .setGpgUrl("test_value")
            .setMetadataExpiration(1234L)
            .setModifiedProductIds(List.of("1", "2", "3"))
            .setArches("test_value");
    }

    @Override
    protected ContentDTO initDestinationObject() {
        // Nothing fancy to do here.
        return new ContentDTO();
    }

    @Override
    protected void verifyOutput(Content source, ContentDTO dto, boolean childrenGenerated) {
        if (source != null) {
            // This DTO does not have any nested objects, so we don't need to worry about the
            // childrenGenerated flag

            assertThat(dto.getUuid()).isEqualTo(source.getUuid());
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
            assertThat(dto.getModifiedProductIds()).isEqualTo(source.getModifiedProductIds());
            assertThat(dto.getArches()).isEqualTo(source.getArches());
        }
        else {
            assertThat(dto).isNull();
        }
    }
}
