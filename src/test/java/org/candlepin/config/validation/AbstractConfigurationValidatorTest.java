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
package org.candlepin.config.validation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.candlepin.config.Configuration;
import org.candlepin.test.TestUtil;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;

import java.util.Set;

class AbstractConfigurationValidatorTest {

    @ParameterizedTest
    @NullAndEmptySource
    void constructorWithInvalidKey(String key) {
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> new TestConfigurationValidator(key));
    }

    @Test
    void getKey() {
        String expected = TestUtil.randomString();

        TestConfigurationValidator validator = new TestConfigurationValidator(expected);

        assertThat(validator.getKey())
            .isNotNull()
            .isEqualTo(expected);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void addFailuresWithInvalidMessage(String message) {
        TestConfigurationValidator validator = new TestConfigurationValidator(TestUtil.randomString());

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> validator.addFailure(message));
    }

    @Test
    void getFailures() {
        String message1 = TestUtil.randomString();
        String message2 = TestUtil.randomString();

        TestConfigurationValidator validator = new TestConfigurationValidator(TestUtil.randomString());
        validator.addFailure(message1);
        validator.addFailure(message2);

        assertThat(validator.getFailures())
            .containsExactlyInAnyOrder(message1, message2);
    }

    public class TestConfigurationValidator extends AbstractConfigurationValidator {

        public TestConfigurationValidator(String key) {
            super(key);
        }

        @Override
        public Set<String> validate(Configuration config) {
            throw new UnsupportedOperationException("Unimplemented");
        }
    }
}

