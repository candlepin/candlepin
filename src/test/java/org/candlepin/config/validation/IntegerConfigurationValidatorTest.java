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
import static org.mockito.Mockito.doReturn;

import org.candlepin.config.Configuration;
import org.candlepin.test.TestUtil;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class IntegerConfigurationValidatorTest {

    @Mock
    protected Configuration mockConfig;

    @ParameterizedTest
    @NullAndEmptySource
    void constuctorWithInvalidKey(String key) {
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> new IntegerConfigurationValidator(key));
    }

    @Test
    void validateWithNonIntegerConfigurationValue() {
        String key = TestUtil.randomString();
        doReturn(TestUtil.randomString()).when(mockConfig).getString(key);

        IntegerConfigurationValidator validator = new IntegerConfigurationValidator(key);

        assertThat(validator.validate(mockConfig))
            .isNotNull()
            .singleElement();
    }

    @Test
    void validateWithNullConfigurationValue() {
        String key = TestUtil.randomString();

        IntegerConfigurationValidator validator = new IntegerConfigurationValidator(key);

        assertThat(validator.validate(mockConfig))
            .isNotNull()
            .singleElement();
    }

    @Test
    void validateWithValueGreaterThanMinCriteria() {
        String key = TestUtil.randomString();
        doReturn("100").when(mockConfig).getString(key);

        IntegerConfigurationValidator validator = new IntegerConfigurationValidator(key)
            .min(1);

        assertThat(validator.validate(mockConfig))
            .isEmpty();
    }

    @Test
    void validateWithValueLessThanMinCriteria() {
        String key = TestUtil.randomString();
        doReturn("1").when(mockConfig).getString(key);

        IntegerConfigurationValidator validator = new IntegerConfigurationValidator(key)
            .min(100);

        assertThat(validator.validate(mockConfig))
            .isNotNull()
            .singleElement();
    }

    @Test
    void validateWithValueEqualToMinCriteria() {
        String key = TestUtil.randomString();
        doReturn("100").when(mockConfig).getString(key);

        IntegerConfigurationValidator validator = new IntegerConfigurationValidator(key)
            .min(100);

        assertThat(validator.validate(mockConfig))
            .isEmpty();
    }

    @Test
    void validateWithValueGreaterThanMaxCriteria() {
        String key = TestUtil.randomString();
        doReturn("100").when(mockConfig).getString(key);

        IntegerConfigurationValidator validator = new IntegerConfigurationValidator(key)
            .max(1);

        assertThat(validator.validate(mockConfig))
            .isNotNull()
            .singleElement();
    }

    @Test
    void validateWithValueLessThanMaxCriteria() {
        String key = TestUtil.randomString();
        doReturn("1").when(mockConfig).getString(key);

        IntegerConfigurationValidator validator = new IntegerConfigurationValidator(key)
            .max(100);

        assertThat(validator.validate(mockConfig))
            .isEmpty();
    }

    @Test
    void validateWithValueEqualToMaxCriteria() {
        String key = TestUtil.randomString();
        doReturn("100").when(mockConfig).getString(key);

        IntegerConfigurationValidator validator = new IntegerConfigurationValidator(key)
            .max(100);

        assertThat(validator.validate(mockConfig))
            .isEmpty();
    }

    @Test
    void validateRangeWithValueGreaterThanRange() {
        String key = TestUtil.randomString();
        doReturn("100").when(mockConfig).getString(key);

        IntegerConfigurationValidator validator = new IntegerConfigurationValidator(key)
            .range(1, 10);

        assertThat(validator.validate(mockConfig))
            .isNotNull()
            .singleElement();
    }

    @Test
    void validateRangeWithValueLessThanRange() {
        String key = TestUtil.randomString();
        doReturn("0").when(mockConfig).getString(key);

        IntegerConfigurationValidator validator = new IntegerConfigurationValidator(key)
            .range(1, 10);

        assertThat(validator.validate(mockConfig))
            .isNotNull()
            .singleElement();
    }

    @Test
    void validateRangeWithValueInsideRange() {
        String key = TestUtil.randomString();
        doReturn("5").when(mockConfig).getString(key);

        IntegerConfigurationValidator validator = new IntegerConfigurationValidator(key)
            .range(1, 10);

        assertThat(validator.validate(mockConfig))
            .isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    void validateGreaterThanCriteriaWithInvalidKey(String otherKey) {
        String key = TestUtil.randomString();

        IntegerConfigurationValidator validator = new IntegerConfigurationValidator(key);

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> validator.greaterThan(otherKey));
    }

    @Test
    void validateGreaterThanCriteriaWithMissingOtherValue() {
        String key = TestUtil.randomString();
        String otherKey = TestUtil.randomString();

        doReturn("5").when(mockConfig).getString(key);

        IntegerConfigurationValidator validator = new IntegerConfigurationValidator(key)
            .greaterThan(otherKey);

        assertThat(validator.validate(mockConfig))
            .isNotNull()
            .singleElement();
    }

    @Test
    void validateGreaterThanCriteriaWithLargerOtherValue() {
        String key = TestUtil.randomString();
        String otherKey = TestUtil.randomString();

        doReturn("5").when(mockConfig).getString(key);
        doReturn("1000").when(mockConfig).getString(otherKey);

        IntegerConfigurationValidator validator = new IntegerConfigurationValidator(key)
            .greaterThan(otherKey);

        assertThat(validator.validate(mockConfig))
            .isNotNull()
            .singleElement();
    }

    @Test
    void validateGreaterThanCriteriaWithSmallerOtherValue() {
        String key = TestUtil.randomString();
        String otherKey = TestUtil.randomString();

        doReturn("5").when(mockConfig).getString(key);
        doReturn("1").when(mockConfig).getString(otherKey);

        IntegerConfigurationValidator validator = new IntegerConfigurationValidator(key)
            .greaterThan(otherKey);

        assertThat(validator.validate(mockConfig))
            .isEmpty();
    }

    @Test
    void validateGreaterThanCriteriaWithEqualOtherValue() {
        String key = TestUtil.randomString();
        String otherKey = TestUtil.randomString();

        doReturn("5").when(mockConfig).getString(key);
        doReturn("5").when(mockConfig).getString(otherKey);

        IntegerConfigurationValidator validator = new IntegerConfigurationValidator(key)
            .greaterThan(otherKey);

        assertThat(validator.validate(mockConfig))
            .isEmpty();
    }

    @Test
    void validateMultipleGreaterThanCriteria() {
        String key = TestUtil.randomString();
        String otherKey1 = TestUtil.randomString();
        String otherKey2 = TestUtil.randomString();
        String otherKey3 = TestUtil.randomString();
        String otherKey4 = TestUtil.randomString();

        doReturn("5").when(mockConfig).getString(key);
        doReturn("10").when(mockConfig).getString(otherKey1);
        doReturn("20").when(mockConfig).getString(otherKey2);
        doReturn("1").when(mockConfig).getString(otherKey3);
        doReturn("5").when(mockConfig).getString(otherKey4);

        IntegerConfigurationValidator validator = new IntegerConfigurationValidator(key)
            .greaterThan(otherKey1)
            .greaterThan(otherKey2)
            .greaterThan(otherKey3)
            .greaterThan(otherKey4);

        assertThat(validator.validate(mockConfig))
            .hasSize(2);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void validateLessThanCriteriaWithInvalidKey(String otherKey) {
        String key = TestUtil.randomString();

        IntegerConfigurationValidator validator = new IntegerConfigurationValidator(key);

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> validator.lessThan(otherKey));
    }

    @Test
    void validateLessThanCriteriaWithMissingOtherValue() {
        String key = TestUtil.randomString();
        String otherKey = TestUtil.randomString();

        doReturn("5").when(mockConfig).getString(key);

        IntegerConfigurationValidator validator = new IntegerConfigurationValidator(key)
            .lessThan(otherKey);

        assertThat(validator.validate(mockConfig))
            .isNotNull()
            .singleElement();
    }

    @Test
    void validateLessThanCriteriaWithLargerOtherValue() {
        String key = TestUtil.randomString();
        String otherKey = TestUtil.randomString();

        doReturn("5").when(mockConfig).getString(key);
        doReturn("1000").when(mockConfig).getString(otherKey);

        IntegerConfigurationValidator validator = new IntegerConfigurationValidator(key)
            .lessThan(otherKey);

        assertThat(validator.validate(mockConfig))
            .isEmpty();
    }

    @Test
    void validateLessThanCriteriaWithSmallerOtherValue() {
        String key = TestUtil.randomString();
        String otherKey = TestUtil.randomString();

        doReturn("5").when(mockConfig).getString(key);
        doReturn("1").when(mockConfig).getString(otherKey);

        IntegerConfigurationValidator validator = new IntegerConfigurationValidator(key)
            .lessThan(otherKey);

        assertThat(validator.validate(mockConfig))
            .isNotNull()
            .singleElement();
    }

    @Test
    void validateLessThanCriteriaWithEqualOtherValue() {
        String key = TestUtil.randomString();
        String otherKey = TestUtil.randomString();

        doReturn("5").when(mockConfig).getString(key);
        doReturn("5").when(mockConfig).getString(otherKey);

        IntegerConfigurationValidator validator = new IntegerConfigurationValidator(key)
            .lessThan(otherKey);

        assertThat(validator.validate(mockConfig))
            .isEmpty();
    }

    @Test
    void validateMultipleLessThanCriteria() {
        String key = TestUtil.randomString();
        String otherKey1 = TestUtil.randomString();
        String otherKey2 = TestUtil.randomString();
        String otherKey3 = TestUtil.randomString();
        String otherKey4 = TestUtil.randomString();

        doReturn("5").when(mockConfig).getString(key);
        doReturn("10").when(mockConfig).getString(otherKey1);
        doReturn("2").when(mockConfig).getString(otherKey2);
        doReturn("1").when(mockConfig).getString(otherKey3);
        doReturn("5").when(mockConfig).getString(otherKey4);

        IntegerConfigurationValidator validator = new IntegerConfigurationValidator(key)
            .lessThan(otherKey1)
            .lessThan(otherKey2)
            .lessThan(otherKey3)
            .lessThan(otherKey4);

        assertThat(validator.validate(mockConfig))
            .hasSize(2);
    }

    @Test
    void validateWithMultipleFailures() {
        String key = TestUtil.randomString();
        String greaterThanKey = TestUtil.randomString();
        String lessThanKey = TestUtil.randomString();

        doReturn("100").when(mockConfig).getString(key);
        doReturn("1000").when(mockConfig).getString(greaterThanKey);
        doReturn("10").when(mockConfig).getString(lessThanKey);

        IntegerConfigurationValidator validator = new IntegerConfigurationValidator(key)
            .range(1, 10)
            .greaterThan(greaterThanKey)
            .lessThan(lessThanKey);

        assertThat(validator.validate(mockConfig))
            .hasSize(3);
    }
}

