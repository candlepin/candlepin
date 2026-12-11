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
package org.candlepin.jackson;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.json.JsonMapper;

import java.io.StringWriter;
import java.time.OffsetDateTime;


/**
 * Basic test for OffsetDateTimeSerializer
 */
class OffsetDateTimeSerializerTest {

    @Test
    void offsetDateTimeSerializer() throws Exception {
        OffsetDateTimeSerializer serializer = new OffsetDateTimeSerializer();
        StringWriter stringWriter = new StringWriter();
        JsonMapper mapper = JsonMapper.builder().build();
        JsonGenerator jsonGenerator = mapper.tokenStreamFactory().createGenerator(stringWriter);

        OffsetDateTime dateTime = OffsetDateTime.parse("2021-01-24T13:30:30.382+01:00");
        serializer.serialize(dateTime, jsonGenerator, null);
        jsonGenerator.flush();
        assertThat(stringWriter).hasToString("\"2021-01-24T13:30:30+0100\"");
    }
}
