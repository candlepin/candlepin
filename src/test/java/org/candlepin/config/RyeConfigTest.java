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

package org.candlepin.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.smallrye.config.SmallRyeConfig;
import io.smallrye.config.SmallRyeConfigBuilder;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;


// TODO: FIXME: This test suite is very weak. Rewrite it.


@Execution(ExecutionMode.CONCURRENT)
public class RyeConfigTest {

    private static final Map<String, String> DEFAULTS = Map.ofEntries(
        Map.entry("test.string", "str"),
        Map.entry("test.string.trim", " a "),
        Map.entry("test.bool", "true"),
        Map.entry("test.int", "123"),
        Map.entry("test.long", Long.toString(Long.MAX_VALUE)),
        Map.entry("test.list", "a,b, c"),
        Map.entry("test.set", "a,b, c, d, a,b")
    );

    public static final String PREFIX = "test";

    @Test
    void valueByPrefixFound() {
        RyeConfig ryeConfig = buildConfig(DEFAULTS);

        Map<String, String> values = ryeConfig.getValuesByPrefix(PREFIX);

        assertThat(values)
            .containsEntry("test.string", "str");
    }

    @Test
    void valueByPrefixEmpty() {
        RyeConfig ryeConfig = buildEmptyConfig();

        Map<String, String> values = ryeConfig.getValuesByPrefix(PREFIX);

        assertThat(values).isEmpty();
    }

    @Test
    void toProperties() {
        RyeConfig ryeConfig = buildConfig(DEFAULTS);

        Properties properties = ryeConfig.toProperties();

        assertThat(properties)
            .containsEntry("test.string", "str");
    }

    @Test
    void toPropertiesEmpty() {
        RyeConfig ryeConfig = buildEmptyConfig();

        Properties properties = ryeConfig.toProperties();

        assertThat(properties).isEmpty();
    }

    @Test
    void listKeys() {
        RyeConfig ryeConfig = buildConfig(DEFAULTS);

        Iterable<String> keys = ryeConfig.getKeys();

        assertThat(keys).contains("test.string");
    }

    @Test
    void listKeysEmpty() {
        RyeConfig ryeConfig = buildEmptyConfig();

        Properties properties = ryeConfig.toProperties();

        assertThat(properties).isEmpty();
    }

    @Test
    void stringValueFound() {
        RyeConfig ryeConfig = buildConfig(DEFAULTS);
        String value = ryeConfig.getString("test.string");

        assertThat(value)
            .isEqualTo("str");
    }

    @Test
    void stringValueEmpty() {
        RyeConfig ryeConfig = buildConfig("test.value", "");
        String value = ryeConfig.getString("test.value");

        assertThat(value)
            .isEmpty();
    }

    @Test
    void stringValueMissing() {
        RyeConfig ryeConfig = buildEmptyConfig();

        assertThatThrownBy(() -> ryeConfig.getString("test.string"))
            .isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void stringValueTrimmed() {
        RyeConfig ryeConfig = buildConfig(DEFAULTS);
        String value = ryeConfig.getString("test.string.trim");

        assertThat(value).isEqualTo("a");
    }

    @ParameterizedTest
    @ValueSource(strings = { "true", "TRUE", "TrUe", "1", "yes", "YES", "yEs" })
    void booleanValuePresentWithTruthyValue(String value) {
        RyeConfig ryeConfig = buildConfig("test.value", value);
        boolean output = ryeConfig.getBoolean("test.value");

        assertThat(output)
            .isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = { "false", "FALSE", "FaLsE", "0", "no", "NO", "nO" })
    void booleanValuePresentWithFalseyValue(String value) {
        RyeConfig ryeConfig = buildConfig("test.value", value);
        boolean output = ryeConfig.getBoolean("test.value");

        assertThat(output)
            .isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = { "asd", "123", "true but not really", "false but not really" })
    void booleanValueFoundWithInvalidValue(String value) {
        RyeConfig ryeConfig = buildConfig("test.value", value);
        boolean output = ryeConfig.getBoolean("test.value");

        // This behavior is trash, btw. Invalid values should trigger an exception. Like they do in other
        // conversions.
        assertThat(output)
            .isFalse();
    }

    @Test
    void boolValueEmpty() {
        RyeConfig ryeConfig = buildConfig("test.value", "");

        assertThatThrownBy(() -> ryeConfig.getBoolean("test.value"))
            .isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void boolValueMissing() {
        RyeConfig ryeConfig = buildEmptyConfig();

        assertThatThrownBy(() -> ryeConfig.getBoolean("test.bool"))
            .isInstanceOf(NoSuchElementException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = { "123", "-123", "2147483647", "-2147483648", "0" })
    void integerValueFoundWithValidValue(String value) {
        int expected = Integer.parseInt(value);

        RyeConfig ryeConfig = buildConfig("test.value", value);
        int output = ryeConfig.getInt("test.value");

        assertThat(output).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = { "asd", "2147483648", "-2147483649" })
    void integerValueFoundWithInvalidValue(String value) {
        RyeConfig ryeConfig = buildConfig("test.value", value);

        assertThatThrownBy(() -> ryeConfig.getInt("test.value"))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void intValueEmpty() {
        RyeConfig ryeConfig = buildConfig("test.value", "");

        assertThatThrownBy(() -> ryeConfig.getInt("test.value"))
            .isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void intValueMissing() {
        RyeConfig ryeConfig = buildEmptyConfig();

        assertThatThrownBy(() -> ryeConfig.getInt("test.int"))
            .isInstanceOf(NoSuchElementException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = { "123", "-123", "9223372036854775807", "-9223372036854775808", "0" })
    void longValueFoundWithValidValue(String value) {
        long expected = Long.parseLong(value);

        RyeConfig ryeConfig = buildConfig("test.value", value);
        long output = ryeConfig.getLong("test.value");

        assertThat(output).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = { "asd", "9223372036854775808", "-9223372036854775809" })
    void longValueFoundWithInvalidValue(String value) {
        RyeConfig ryeConfig = buildConfig("test.value", value);

        assertThatThrownBy(() -> ryeConfig.getLong("test.value"))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void longValueEmpty() {
        RyeConfig ryeConfig = buildConfig("test.value", "");

        assertThatThrownBy(() -> ryeConfig.getLong("test.value"))
            .isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void longValueMissing() {
        RyeConfig ryeConfig = buildEmptyConfig();

        assertThatThrownBy(() -> ryeConfig.getLong("test.long"))
            .isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void listFound() {
        RyeConfig ryeConfig = buildConfig(DEFAULTS);
        List<String> value = ryeConfig.getList("test.list");

        assertThat(value)
            .containsExactly("a", "b", "c");
    }

    @Test
    void listEmpty() {
        RyeConfig ryeConfig = buildConfig("test.value", "");
        List<String> value = ryeConfig.getList("test.value");

        assertThat(value)
            .isEmpty();
    }

    @Test
    void listMissing() {
        RyeConfig ryeConfig = buildEmptyConfig();

        assertThatThrownBy(() -> ryeConfig.getList("test.list"))
            .isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void setFound() {
        RyeConfig ryeConfig = buildConfig(DEFAULTS);
        Set<String> value = ryeConfig.getSet("test.set");

        assertThat(value)
            .containsExactly("a", "b", "c", "d");
    }

    @Test
    void setEmpty() {
        RyeConfig ryeConfig = buildConfig("test.value", "");
        Set<String> value = ryeConfig.getSet("test.value");

        assertThat(value)
            .isEmpty();
    }

    @Test
    void setMissing() {
        RyeConfig ryeConfig = buildEmptyConfig();

        assertThatThrownBy(() -> ryeConfig.getSet("test.set"))
            .isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void optionalStringValueFound() {
        RyeConfig ryeConfig = buildConfig("test.value", "value");
        Optional<String> value = ryeConfig.getOptionalString("test.value");

        assertThat(value)
            .isNotNull().hasValue("value");
    }

    @Test
    void optionalStringValueMissing() {
        RyeConfig ryeConfig = buildEmptyConfig();
        Optional<String> value = ryeConfig.getOptionalString("test.value");

        assertThat(value).isEmpty();
    }

    @Test
    void optionalStringValueEmpty() {
        RyeConfig ryeConfig = buildConfig("test.value", "");
        Optional<String> value = ryeConfig.getOptionalString("test.value");

        assertThat(value)
            .isNotNull().hasValue("");
    }

    @Test
    void optionalStringValueTrimmed() {
        RyeConfig ryeConfig = buildConfig("test.value", "  value  ");
        Optional<String> value = ryeConfig.getOptionalString("test.value");

        assertThat(value)
            .isNotNull().hasValue("value");
    }

    @ParameterizedTest
    @ValueSource(strings = { "true", "TRUE", "TrUe", "1", "yes", "YES", "yEs" })
    void optionalBooleanValueFoundWithTruthyValue(String value) {
        RyeConfig ryeConfig = buildConfig("test.value", value);
        Optional<Boolean> output = ryeConfig.getOptionalBoolean("test.value");

        assertThat(output)
            .isNotNull().hasValue(true);
    }

    @ParameterizedTest
    @ValueSource(strings = { "false", "FALSE", "FaLsE", "0", "no", "NO", "nO" })
    void optionalBooleanValueFoundWithFalseyValue(String value) {
        RyeConfig ryeConfig = buildConfig("test.value", value);
        Optional<Boolean> output = ryeConfig.getOptionalBoolean("test.value");

        assertThat(output)
            .isNotNull().hasValue(false);
    }

    @ParameterizedTest
    @ValueSource(strings = { "asd", "123", "true but not really", "false but not really" })
    void optionalBooleanValueFoundWithInvalidValue(String value) {
        RyeConfig ryeConfig = buildConfig("test.value", value);
        Optional<Boolean> output = ryeConfig.getOptionalBoolean("test.value");

        // This behavior is trash, btw. Invalid values should trigger an exception. Like they do in other
        // conversions.
        assertThat(output)
            .isNotNull().hasValue(false);
    }

    @Test
    void optionalBooleanValueMissing() {
        RyeConfig ryeConfig = buildEmptyConfig();
        Optional<Boolean> value = ryeConfig.getOptionalBoolean("test.value");

        assertThat(value).isEmpty();
    }

    @Test
    void optionalBooleanValueEmpty() {
        RyeConfig ryeConfig = buildConfig("test.value", "");
        Optional<Boolean> value = ryeConfig.getOptionalBoolean("test.value");

        assertThat(value).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = { "123", "-123", "2147483647", "-2147483648", "0" })
    void optionalIntegerValueFoundWithValidValue(String value) {
        int expected = Integer.parseInt(value);

        RyeConfig ryeConfig = buildConfig("test.value", value);
        Optional<Integer> output = ryeConfig.getOptionalInt("test.value");

        assertThat(output)
            .isNotNull().hasValue(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = { "asd", "2147483648", "-2147483649" })
    void optionalIntegerValueFoundWithInvalidValue(String value) {
        RyeConfig ryeConfig = buildConfig("test.value", value);

        assertThatThrownBy(() -> ryeConfig.getOptionalInt("test.value"))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void optionalIntegerValueMissing() {
        RyeConfig ryeConfig = buildEmptyConfig();
        Optional<Integer> value = ryeConfig.getOptionalInt("test.value");

        assertThat(value).isEmpty();
    }

    @Test
    void optionalIntegerValueEmpty() {
        RyeConfig ryeConfig = buildConfig("test.value", "");
        Optional<Integer> value = ryeConfig.getOptionalInt("test.value");

        assertThat(value).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = { "123", "-123", "9223372036854775807", "-9223372036854775808", "0" })
    void optionalLongValueFoundWithValidValue(String value) {
        long expected = Long.parseLong(value);

        RyeConfig ryeConfig = buildConfig("test.value", value);
        Optional<Long> output = ryeConfig.getOptionalLong("test.value");

        assertThat(output)
            .isNotNull().hasValue(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = { "asd", "9223372036854775808", "-9223372036854775809" })
    void optionalLongValueFoundWithInvalidValue(String value) {
        RyeConfig ryeConfig = buildConfig("test.value", value);

        assertThatThrownBy(() -> ryeConfig.getOptionalLong("test.value"))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void optionalLongValueMissing() {
        RyeConfig ryeConfig = buildEmptyConfig();
        Optional<Long> value = ryeConfig.getOptionalLong("test.value");

        assertThat(value).isEmpty();
    }

    @Test
    void optionalLongValueEmpty() {
        RyeConfig ryeConfig = buildConfig("test.value", "");
        Optional<Long> value = ryeConfig.getOptionalLong("test.value");

        assertThat(value).isEmpty();
    }

    @Test
    void optionalListFound() {
        RyeConfig ryeConfig = buildConfig(DEFAULTS);
        Optional<List<String>> output = ryeConfig.getOptionalList("test.list");

        assertThat(output)
            .isPresent()
            .hasValueSatisfying(value -> {
                assertThat(value).containsExactly("a", "b", "c");
            });
    }

    @Test
    void optionalListEmpty() {
        RyeConfig ryeConfig = buildConfig("test.value", "");
        Optional<List<String>> output = ryeConfig.getOptionalList("test.value");

        assertThat(output)
            .isPresent()
            .hasValueSatisfying(value -> {
                assertThat(value).isEmpty();
            });
    }

    @Test
    void optionalListMissing() {
        RyeConfig ryeConfig = buildEmptyConfig();
        Optional<List<String>> output = ryeConfig.getOptionalList("test.value");

        assertThat(output).isEmpty();
    }

    @Test
    void optionalSetFound() {
        RyeConfig ryeConfig = buildConfig(DEFAULTS);
        Optional<Set<String>> output = ryeConfig.getOptionalSet("test.set");

        assertThat(output)
            .isPresent()
            .hasValueSatisfying(value -> {
                assertThat(value).containsExactly("a", "b", "c", "d");
            });
    }

    @Test
    void optionalSetEmpty() {
        RyeConfig ryeConfig = buildConfig("test.value", "");
        Optional<Set<String>> output = ryeConfig.getOptionalSet("test.value");

        assertThat(output)
            .isPresent()
            .hasValueSatisfying(value -> {
                assertThat(value).isEmpty();
            });
    }

    @Test
    void optionalSetMissing() {
        RyeConfig ryeConfig = buildEmptyConfig();
        Optional<Set<String>> output = ryeConfig.getOptionalSet("test.value");

        assertThat(output).isEmpty();
    }

    private static RyeConfig buildConfig(Map<String, String> defaults) {
        SmallRyeConfig smallRyeConfig = new SmallRyeConfigBuilder()
            .withDefaultValues(defaults)
            .build();

        return new RyeConfig(smallRyeConfig);
    }

    private static RyeConfig buildConfig(String key, String value) {
        return buildConfig(Map.of(key, value));
    }

    private static RyeConfig buildEmptyConfig() {
        return buildConfig(Map.of());
    }
}
