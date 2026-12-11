/*
 * Copyright (c) 2009 - 2026 Red Hat, Inc.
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
package org.candlepin.resteasy.converter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.lang.annotation.Annotation;
import java.time.OffsetDateTime;
import java.util.Date;
import java.util.Locale;

import jakarta.validation.constraints.Pattern;
import jakarta.ws.rs.ext.ParamConverter;


class OffsetDateTimeParamConverterProviderTest {

    @AfterEach
    void tearDown() {
        Locale.setDefault(Locale.US);
    }

    @Test
    void nowValueParse() {
        ParamConverter<OffsetDateTime> converter = this.createConverter(null);
        OffsetDateTime dateTime = converter.fromString("now");
        assertThat(dateTime).isNotNull();
    }

    @Test
    void dateStringConverterWithPattern() {
        Annotation[] annotations = new Annotation[] {Annotated.class.getAnnotations()[0]};
        ParamConverter<OffsetDateTime> converter = this.createConverter(annotations);
        OffsetDateTime dateTime = converter.fromString("Fri, 13 Mar 2020 13:30:30 EST");
        assertThat(dateTime).hasToString("2020-03-13T13:30:30-04:00");
    }

    @Test
    void dateStringConverterWithoutPattern() {
        ParamConverter<OffsetDateTime> converter = this.createConverter(null);
        OffsetDateTime dateTime = converter.fromString("2021-01-24T13:30:30.382+01:00");
        assertThat(dateTime).hasToString("2021-01-24T13:30:30.382+01:00");
    }

    @Test
    void dateStringConverterWithAustralianEnglishAsSystemLocale() {
        Locale.setDefault(new Locale("en", "AU"));

        Annotation[] annotations = new Annotation[] {Annotated.class.getAnnotations()[0]};
        ParamConverter<OffsetDateTime> converter = this.createConverter(annotations);

        assertDoesNotThrow(() -> converter.fromString("Mon, 11 Jan 2021 15:30:05 EST"));
    }

    @Test
    void dateStringConverterWithNullInputReturnsNull() {
        ParamConverter<OffsetDateTime> converter = this.createConverter(null);
        assertThat(converter.fromString(null)).isNull();
    }

    @Test
    void dateStringConverterWithEmptyInputReturnsNull() {
        ParamConverter<OffsetDateTime> converter = this.createConverter(null);
        assertThat(converter.fromString("")).isNull();
    }

    @Test
    void dateStringConverterWithInvalidDateThrowsException() {
        ParamConverter<OffsetDateTime> converter = this.createConverter(null);
        // invalid date (does not specify timezone code)
        assertThatExceptionOfType(RuntimeException.class).isThrownBy(() -> converter.fromString("Mon, 11 Jan 2021 15:30:05"));
    }

    @Test
    void getConverterWithNonOffsetDateTimeTypeReturnsNull() {
        OffsetDateTimeParamConverterProvider provider = new OffsetDateTimeParamConverterProvider();
        ParamConverter<Date> converter = provider
            .getConverter(Date.class, OffsetDateTime.class, null);
        assertThat(converter).isNull();
    }

    @Test
    void toStringWithNullInputReturnsNull() {
        ParamConverter<OffsetDateTime> converter = this.createConverter(null);
        assertThat(converter.toString(null)).isNull();
    }

    @Test
    void testToString() {
        ParamConverter<OffsetDateTime> converter = this.createConverter(null);
        OffsetDateTime dateTime = OffsetDateTime.now();
        assertThat(converter.toString(dateTime)).isEqualTo(dateTime.toString());
    }

    private ParamConverter<OffsetDateTime> createConverter(Annotation[] annotations) {
        OffsetDateTimeParamConverterProvider provider = new OffsetDateTimeParamConverterProvider();
        return provider.getConverter(OffsetDateTime.class, OffsetDateTime.class, annotations);
    }

    /*
     * Mock class with annotation that we need to test with
     */
    @Pattern(regexp = "EEE, dd MMM yyyy HH:mm:ss z")
    private static class Annotated {}
}
