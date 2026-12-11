/*
 * Copyright (c) 2009 - 2024 Red Hat, Inc.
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
package org.candlepin.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;


/**
 * Test suite for the ContentOverride tree of objects
 */
public abstract class ContentOverrideTest<T extends ContentOverride> {

    /**
     * Builds and returns a minimally initialized ContentOverride for testing
     */
    protected abstract T getTestInstance();

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { "test_value" })
    public void getSetID(String value) {
        T override = this.getTestInstance();

        assertThat(override.getId()).isNull();

        T output = (T) override.setId(value);
        assertThat(output).isSameAs(override);

        assertThat(output.getId()).isEqualTo(value);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { "test_value" })
    public void getSetContentLabel(String value) {
        T override = this.getTestInstance();

        assertThat(override.getContentLabel()).isNull();

        T output = (T) override.setContentLabel(value);
        assertThat(output).isSameAs(override);

        assertThat(output.getContentLabel()).isEqualTo(value);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { "test_value" })
    public void getSetName(String value) {
        T override = this.getTestInstance();

        assertThat(override.getName()).isNull();

        T output = (T) override.setName(value);
        assertThat(output).isSameAs(override);

        assertThat(output.getName()).isEqualTo(value);
    }

    @ParameterizedTest
    @ValueSource(strings = { "test_value-1", "TEST-VALUE-2", "TeSt_VaLuE-3" })
    public void nameAlwaysStoredAsLowerCase(String value) {
        T override = this.getTestInstance();

        assertThat(override.getName()).isNull();

        T output = (T) override.setName(value);
        assertThat(output).isSameAs(override);

        String expected = value.toLowerCase();
        assertThat(override.getName()).isEqualTo(expected);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { "test_value", "TeSt_ValUe-2" })
    public void getSetValue(String value) {
        T override = this.getTestInstance();

        assertThat(override.getValue()).isNull();

        T output = (T) override.setValue(value);
        assertThat(output).isSameAs(override);

        assertThat(output.getValue()).isEqualTo(value);
    }

}
