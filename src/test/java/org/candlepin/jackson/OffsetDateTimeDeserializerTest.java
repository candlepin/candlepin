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
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import tools.jackson.core.JsonParser;

import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;


class OffsetDateTimeDeserializerTest {

    private OffsetDateTimeDeserializer deserializer;

    private JsonParser parser;

    @BeforeEach
    void setup() {
        deserializer = new OffsetDateTimeDeserializer();
        parser = mock(JsonParser.class);
    }

    @Test
    void dateTimeWithOffsetWithColon() throws Exception {
        when(parser.getText()).thenReturn("2021-01-24T13:30:30.382+01:00");
        OffsetDateTime dateTime = deserializer.deserialize(parser, null);
        assertThat(dateTime).hasToString("2021-01-24T13:30:30.382+01:00");
    }

    @Test
    void dateTimeWithOffsetWithoutColon() throws Exception {
        when(parser.getText()).thenReturn("2021-01-24T13:30:30.382+0100");
        OffsetDateTime dateTime = deserializer.deserialize(parser, null);
        assertThat(dateTime).hasToString("2021-01-24T13:30:30.382+01:00");
    }

    @Test
    void dateTimeWithOffsetZeroZ() throws Exception {
        when(parser.getText()).thenReturn("2021-01-24T13:30:30.382Z");
        OffsetDateTime dateTime = deserializer.deserialize(parser, null);
        assertThat(dateTime).hasToString("2021-01-24T13:30:30.382Z");
    }

    @Test
    void dateTimeWithoutOffset() throws Exception {
        when(parser.getText()).thenReturn("2021-01-24T13:30:30.382");
        OffsetDateTime dateTime = deserializer.deserialize(parser, null);
        assertThat(dateTime).hasToString("2021-01-24T13:30:30.382Z");
    }

    @Test
    void dateTimeWithoutOffsetAndMillis() throws Exception {
        when(parser.getText()).thenReturn("2021-01-24T13:30:30");
        OffsetDateTime dateTime = deserializer.deserialize(parser, null);
        assertThat(dateTime).hasToString("2021-01-24T13:30:30Z");
    }

    @Test
    void dateTimeWithoutSeconds() throws Exception {
        when(parser.getText()).thenReturn("2021-01-24T13:30");
        OffsetDateTime dateTime = deserializer.deserialize(parser, null);
        assertThat(dateTime).hasToString("2021-01-24T13:30Z");
    }

    @Test
    void dateTimeWithSpaceSeparatorForTime() throws Exception {
        when(parser.getText()).thenReturn("2021-01-24 13:30:30");
        OffsetDateTime dateTime = deserializer.deserialize(parser, null);
        assertThat(dateTime).hasToString("2021-01-24T13:30:30Z");
    }

    @Test
    void dateTimeWithoutTime() throws Exception {
        when(parser.getText()).thenReturn("2021-01-24");
        OffsetDateTime dateTime = deserializer.deserialize(parser, null);
        assertThat(dateTime).hasToString("2021-01-24T00:00Z");
    }

    @Test
    void dateTimeWithMalformedOffset() throws Exception {
        when(parser.getText()).thenReturn("2021-01-24T13:30:30.382Junk");
        assertThatExceptionOfType(DateTimeParseException.class).isThrownBy(() -> deserializer.deserialize(parser, null));
    }

}
