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
import org.candlepin.dto.api.server.v1.GuestIdDTOArrayElement;
import org.candlepin.model.GuestId;
import org.candlepin.util.Util;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;


/**
 * Test suite for the GuestIdArrayElementTranslator class
 */
class GuestIdArrayElementTranslatorTest extends AbstractTranslatorTest<GuestId,
    GuestIdDTOArrayElement, GuestIdArrayElementTranslator> {

    protected GuestIdArrayElementTranslator guestIdTranslator = new GuestIdArrayElementTranslator();

    @Override
    protected void initModelTranslator(ModelTranslator modelTranslator) {
        modelTranslator.registerTranslator(this.guestIdTranslator, GuestId.class,
            GuestIdDTOArrayElement.class);
    }

    @Override
    protected GuestIdArrayElementTranslator initObjectTranslator() {
        return this.guestIdTranslator;
    }

    @Override
    protected GuestId initSourceObject() {
        GuestId source = new GuestId();

        Map<String, String> attributes = new HashMap<>();
        attributes.put("attrib_1", "attrib_value_1");
        attributes.put("attrib_2", "attrib_value_2");
        attributes.put("attrib_3", "attrib_value_3");

        source.setId("test_id");
        source.setGuestId("test_guest_id");
        source.setAttributes(attributes);
        source.setCreated(new Date());
        source.setUpdated(new Date());

        return source;
    }

    @Override
    protected GuestIdDTOArrayElement initDestinationObject() {
        // Nothing fancy to do here.
        return new GuestIdDTOArrayElement();
    }

    @Override
    protected void verifyOutput(GuestId source, GuestIdDTOArrayElement dto, boolean childrenGenerated) {
        if (source != null) {
            assertThat(dto.getId()).isEqualTo(source.getId());
            assertThat(dto.getGuestId()).isEqualTo(source.getGuestId());
            assertThat(Util.toDate(dto.getCreated())).isEqualTo(source.getCreated());
            assertThat(Util.toDate(dto.getUpdated())).isEqualTo(source.getUpdated());

            // No need to assert for translation of attributes field, as that is not present on this
            // version of the DTO.
        }
        else {
            assertThat(dto).isNull();
        }
    }
}
