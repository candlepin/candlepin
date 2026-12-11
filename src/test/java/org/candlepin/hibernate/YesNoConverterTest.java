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
package org.candlepin.hibernate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

class YesNoConverterTest {

    private static final String[] VALUES = {"n", "y"};

    private static Stream<Arguments> caseInsensitiveYesNoMapping() {
        return Stream.of(
            Arguments.of('y', true),
            Arguments.of('n', false),
            Arguments.of('Y', true),
            Arguments.of('N', false)
        );
    }

    @Test
    void toDomainValueWithNullCharacter() {
        YesNoConverter converter = new YesNoConverter();

        assertThat(converter.toDomainValue(null)).isNull();
    }

    @ParameterizedTest
    @MethodSource("caseInsensitiveYesNoMapping")
    void toDomainValue(char character, boolean expected) {
        YesNoConverter converter = new YesNoConverter();

        assertThat(converter.toDomainValue(character))
            .isEqualTo(expected);
    }

    @Test
    void toDomainValueWithUnknownCharacter() {
        YesNoConverter converter = new YesNoConverter();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> converter.toDomainValue('k'));
    }

    @Test
    void toRelationalValueWithNullDomainForm() {
        YesNoConverter converter = new YesNoConverter();

        assertThat(converter.toRelationalValue(null)).isNull();
    }

    @ParameterizedTest
    @MethodSource("caseInsensitiveYesNoMapping")
    void toRelationalValue(char expected, boolean domainForm) {
        YesNoConverter converter = new YesNoConverter();

        assertThat(converter.toRelationalValue(domainForm))
            .isEqualTo(Character.toLowerCase(expected));
    }

    @Test
    void getValues() {
        YesNoConverter converter = new YesNoConverter();

        assertThat(converter.getValues())
            .isEqualTo(VALUES);
    }

}

