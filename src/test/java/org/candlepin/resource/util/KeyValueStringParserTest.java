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
package org.candlepin.resource.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import org.candlepin.exceptions.BadRequestException;

import org.apache.commons.lang3.tuple.Pair;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.xnap.commons.i18n.I18n;
import org.xnap.commons.i18n.I18nFactory;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;


/**
 * Test suite for the JobStateMapper class
 */
@Execution(ExecutionMode.CONCURRENT)
class KeyValueStringParserTest {

    private static I18n i18n;

    @BeforeAll
    static void init() {
        i18n = I18nFactory.getI18n(KeyValueStringParserTest.class, Locale.US, I18nFactory.FALLBACK);
    }

    private KeyValueStringParser buildParser() {
        return new KeyValueStringParser(i18n);
    }

    @Test
    void parseSinglePair() {
        String kvstring = "key:value";

        Optional<Pair<String, String>> output = this.buildParser().parseKeyValuePair(kvstring);
        assertThat(output).isNotNull();
        assertThat(output).isPresent();

        Pair<String, String> pair = output.get();
        assertThat(pair).isNotNull();
        assertThat(pair.getKey()).isEqualTo("key");
        assertThat(pair.getValue()).isEqualTo("value");
    }

    @Test
    void parseSinglePairWithMultipleDelimiters() {
        String kvstring = "key:split:value";

        Optional<Pair<String, String>> output = this.buildParser().parseKeyValuePair(kvstring);
        assertThat(output).isNotNull();
        assertThat(output).isPresent();

        Pair<String, String> pair = output.get();
        assertThat(pair).isNotNull();
        assertThat(pair.getKey()).isEqualTo("key");
        assertThat(pair.getValue()).isEqualTo("split:value");
    }

    @Test
    void parseSinglePairPermitsNullValues() {
        Optional<Pair<String, String>> output = this.buildParser().parseKeyValuePair(null);
        assertThat(output).isNotNull();
        assertThat(output).isNotPresent();
    }

    @Test
    void parseSinglePairPermitsEmptyValues() {
        Optional<Pair<String, String>> output = this.buildParser().parseKeyValuePair("");
        assertThat(output).isNotNull();
        assertThat(output).isNotPresent();
    }

    @Test
    void parseSinglePairRequiresDelimiter() {
        String kvstring = "some value";

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> this.buildParser().parseKeyValuePair(kvstring));
    }

    @Test
    void parseIterablePairs() {
        Iterable<String> kvstrings = List.of(
            "key1:value1",
            "key2:value2",
            "key3:value3");

        Map<String, String> expected = new HashMap<>(Map.of(
            "key1", "value1",
            "key2", "value2",
            "key3", "value3"));

        List<Pair<String, String>> output = this.buildParser().parseKeyValuePairs(kvstrings);
        assertThat(output).isNotNull();
        assertThat(output).hasSize(expected.size());

        for (Pair<String, String> pair : output) {
            assertThat(pair).isNotNull();

            assertThat(expected).containsKey(pair.getKey());
            assertThat(pair.getValue()).isEqualTo(expected.remove(pair.getKey()));
        }
    }

    @Test
    void parseIterablePairsWithMultipleDelimiters() {
        Iterable<String> kvstrings = List.of(
            "key1:value1:extra",
            "key2:value2:split:data",
            "key3:value3:1:2:3");

        Map<String, String> expected = new HashMap<>(Map.of(
            "key1", "value1:extra",
            "key2", "value2:split:data",
            "key3", "value3:1:2:3"));

        List<Pair<String, String>> output = this.buildParser().parseKeyValuePairs(kvstrings);
        assertThat(output).isNotNull();
        assertThat(output).hasSize(expected.size());

        for (Pair<String, String> pair : output) {
            assertThat(pair).isNotNull();

            assertThat(expected).containsKey(pair.getKey());
            assertThat(pair.getValue()).isEqualTo(expected.remove(pair.getKey()));
        }

        assertThat(expected).isEmpty();
    }

    @Test
    void parseIterablePairsPermitsNullCollection() {
        List<Pair<String, String>> output = this.buildParser().parseKeyValuePairs((Iterable) null);
        assertThat(output).isNotNull();
        assertThat(output).isEmpty();
    }

    @Test
    void parseIterablePairsPermitsEmptyCollection() {
        List<Pair<String, String>> output = this.buildParser().parseKeyValuePairs(List.of());
        assertThat(output).isNotNull();
        assertThat(output).isEmpty();
    }

    @Test
    void parseIterableDisallowsNullValuesInCollection() {
        Iterable<String> kvstrings = Arrays.asList("key1:value1", null, "key3:value3");

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> this.buildParser().parseKeyValuePairs(kvstrings));
    }

    @Test
    void parseIterableDisallowsEmptyValuesInCollection() {
        Iterable<String> kvstrings = List.of("key1:value1", "", "key3:value3");

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> this.buildParser().parseKeyValuePairs(kvstrings));
    }

    @Test
    void parseIterableDisallowsMalformedValuesInCollection() {
        Iterable<String> kvstrings = List.of("key1:value1", "notdelimited", "key3:value3");

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> this.buildParser().parseKeyValuePairs(kvstrings));
    }

    @Test
    void parseIterablePairsOutputIsMutable() {
        Pair elem = Pair.of("test", "value");

        List<Pair<String, String>> output1 = this.buildParser().parseKeyValuePairs((Iterable) null);
        assertThat(output1).isNotNull();

        assertDoesNotThrow(() -> output1.add(elem));
        assertThat(output1).hasSize(1);
        assertThat(output1).contains(elem);

        List<Pair<String, String>> output2 = this.buildParser().parseKeyValuePairs(List.of("key:value"));
        assertThat(output2).isNotNull();

        assertDoesNotThrow(() -> output2.add(elem));
        assertThat(output2).hasSize(2);
        assertThat(output2).contains(elem);
    }

    @Test
    void parseArrayPairs() {
        String[] kvstrings = new String[] {
            "key1:value1",
            "key2:value2",
            "key3:value3" };

        Map<String, String> expected = new HashMap<>(Map.of(
            "key1", "value1",
            "key2", "value2",
            "key3", "value3"));

        List<Pair<String, String>> output = this.buildParser().parseKeyValuePairs(kvstrings);
        assertThat(output).isNotNull();
        assertThat(output).hasSize(expected.size());

        for (Pair<String, String> pair : output) {
            assertThat(pair).isNotNull();

            assertThat(expected).containsKey(pair.getKey());
            assertThat(pair.getValue()).isEqualTo(expected.remove(pair.getKey()));
        }

        assertThat(expected).isEmpty();
    }

    @Test
    void parseArrayPairsWithMultipleDelimiters() {
        String[] kvstrings = new String[] {
            "key1:value1:extra",
            "key2:value2:split:data",
            "key3:value3:1:2:3" };

        Map<String, String> expected = new HashMap<>(Map.of(
            "key1", "value1:extra",
            "key2", "value2:split:data",
            "key3", "value3:1:2:3"));

        List<Pair<String, String>> output = this.buildParser().parseKeyValuePairs(kvstrings);
        assertThat(output).isNotNull();
        assertThat(output).hasSize(expected.size());

        for (Pair<String, String> pair : output) {
            assertThat(pair).isNotNull();

            assertThat(expected).containsKey(pair.getKey());
            assertThat(pair.getValue()).isEqualTo(expected.remove(pair.getKey()));
        }

        assertThat(expected).isEmpty();
    }

    @Test
    void parseArrayPairsPermitsNullCollection() {
        List<Pair<String, String>> output = this.buildParser().parseKeyValuePairs((String[]) null);
        assertThat(output).isNotNull();
        assertThat(output).isEmpty();
    }

    @Test
    void parseArrayPairsPermitsEmptyCollection() {
        List<Pair<String, String>> output = this.buildParser().parseKeyValuePairs();
        assertThat(output).isNotNull();
        assertThat(output).isEmpty();
    }

    @Test
    void parseArrayDisallowsNullValuesInCollection() {
        String[] kvstrings = new String[] { "key1:value1", null, "key3:value3" };

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> this.buildParser().parseKeyValuePairs(kvstrings));
    }

    @Test
    void parseArrayDisallowsEmptyValuesInCollection() {
        String[] kvstrings = new String[] { "key1:value1", "", "key3:value3" };

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> this.buildParser().parseKeyValuePairs(kvstrings));
    }

    @Test
    void parseArrayDisallowsMalformedValuesInCollection() {
        String[] kvstrings = new String[] { "key1:value1", "notdelimited", "key3:value3" };

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> this.buildParser().parseKeyValuePairs(kvstrings));
    }

    @Test
    void parseArrayPairsOutputIsMutable() {
        Pair elem = Pair.of("test", "value");

        List<Pair<String, String>> output1 = this.buildParser().parseKeyValuePairs();
        assertThat(output1).isNotNull();

        assertDoesNotThrow(() -> output1.add(elem));
        assertThat(output1).hasSize(1);
        assertThat(output1).contains(elem);

        List<Pair<String, String>> output2 = this.buildParser().parseKeyValuePairs("key:value");
        assertThat(output2).isNotNull();

        assertDoesNotThrow(() -> output2.add(elem));
        assertThat(output2).hasSize(2);
        assertThat(output2).contains(elem);
    }

    @Test
    void parseStreamPairs() {
        Stream<String> kvstrings = Stream.of(
            "key1:value1",
            "key2:value2",
            "key3:value3");

        Map<String, String> expected = new HashMap<>(Map.of(
            "key1", "value1",
            "key2", "value2",
            "key3", "value3"));

        Stream<Pair<String, String>> output = this.buildParser().parseKeyValuePairs(kvstrings);
        assertThat(output).isNotNull();

        output.forEach(pair -> {
            assertThat(pair).isNotNull();

            assertThat(expected).containsKey(pair.getKey());
            assertThat(pair.getValue()).isEqualTo(expected.remove(pair.getKey()));
        });

        assertThat(expected).isEmpty();
    }

    @Test
    void parseStreamPairsWithMultipleDelimiters() {
        Stream<String> kvstrings = Stream.of(
            "key1:value1:extra",
            "key2:value2:split:data",
            "key3:value3:1:2:3");

        Map<String, String> expected = new HashMap<>(Map.of(
            "key1", "value1:extra",
            "key2", "value2:split:data",
            "key3", "value3:1:2:3"));

        Stream<Pair<String, String>> output = this.buildParser().parseKeyValuePairs(kvstrings);
        assertThat(output).isNotNull();

        output.forEach(pair -> {
            assertThat(pair).isNotNull();

            assertThat(expected).containsKey(pair.getKey());
            assertThat(pair.getValue()).isEqualTo(expected.remove(pair.getKey()));
        });

        assertThat(expected).isEmpty();
    }

    @Test
    void parseStreamPairsPermitsNullCollection() {
        Stream<Pair<String, String>> output = this.buildParser().parseKeyValuePairs((Stream) null);
        assertThat(output).isNotNull();
        assertThat(output.count()).isZero();
    }

    @Test
    void parseStreamPairsPermitsEmptyCollection() {
        Stream<Pair<String, String>> output = this.buildParser().parseKeyValuePairs(Stream.empty());
        assertThat(output).isNotNull();
        assertThat(output.count()).isZero();
    }

    @Test
    void parseStreamDisallowsNullValuesInCollection() {
        Stream<String> kvstrings = Stream.of("key1:value1", null, "key3:value3");

        // Impl note: due to how the stream mapper works, this won't trigger an exception until
        // we process the invalid value. We'll trigger one below with a terminal operation.
        Stream<Pair<String, String>> output = this.buildParser().parseKeyValuePairs(kvstrings);

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> output.collect(Collectors.toList()));
    }

    @Test
    void parseStreamDisallowsEmptyValuesInCollection() {
        Stream<String> kvstrings = Stream.of("key1:value1", "", "key3:value3");

        // Impl note: due to how the stream mapper works, this won't trigger an exception until
        // we process the invalid value. We'll trigger one below with a terminal operation.
        Stream<Pair<String, String>> output = this.buildParser().parseKeyValuePairs(kvstrings);

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> output.collect(Collectors.toList()));
    }

    @Test
    void parseStreamDisallowsMalformedValuesInCollection() {
        Stream<String> kvstrings = Stream.of("key1:value1", "notdelimited", "key3:value3");

        // Impl note: due to how the stream mapper works, this won't trigger an exception until
        // we process the invalid value. We'll trigger one below with a terminal operation.
        Stream<Pair<String, String>> output = this.buildParser().parseKeyValuePairs(kvstrings);

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> output.collect(Collectors.toList()));
    }

    @Test
    void mapIterablePairs() {
        Iterable<String> kvstrings = List.of(
            "key1:value1",
            "key2:value2",
            "key3:value3");

        Map<String, String> expected = Map.of(
            "key1", "value1",
            "key2", "value2",
            "key3", "value3");

        Map<String, String> output = this.buildParser().mapKeyValuePairs(kvstrings);
        assertThat(output).isNotNull();
        assertThat(output).containsExactlyInAnyOrderEntriesOf(expected);
    }

    @Test
    void mapIterablePairsWithMultipleDelimiters() {
        Iterable<String> kvstrings = List.of(
            "key1:value1:extra",
            "key2:value2:split:data",
            "key3:value3:1:2:3");

        Map<String, String> expected = Map.of(
            "key1", "value1:extra",
            "key2", "value2:split:data",
            "key3", "value3:1:2:3");

        Map<String, String> output = this.buildParser().mapKeyValuePairs(kvstrings);
        assertThat(output).isNotNull();
        assertThat(output).containsExactlyInAnyOrderEntriesOf(expected);
    }

    @Test
    void mapIterablePairsDeduplicatesKeys() {
        Iterable<String> kvstrings = List.of(
            "key1:value1",
            "key2:value2",
            "key1:value3");

        Map<String, String> expected = Map.of(
            "key1", "value3",
            "key2", "value2");

        Map<String, String> output = this.buildParser().mapKeyValuePairs(kvstrings);
        assertThat(output).isNotNull();
        assertThat(output).containsExactlyInAnyOrderEntriesOf(expected);
    }

    @Test
    void mapIterablePairsPermitsNullCollection() {
        Map<String, String> output = this.buildParser().mapKeyValuePairs((Iterable) null);
        assertThat(output).isNotNull();
        assertThat(output).isEmpty();
    }

    @Test
    void mapIterablePairsPermitsEmptyCollection() {
        Map<String, String> output = this.buildParser().mapKeyValuePairs(List.of());
        assertThat(output).isNotNull();
        assertThat(output).isEmpty();
    }

    @Test
    void mapIterableDisallowsNullValuesInCollection() {
        Iterable<String> kvstrings = Arrays.asList("key1:value1", null, "key3:value3");

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> this.buildParser().mapKeyValuePairs(kvstrings));
    }

    @Test
    void mapIterableDisallowsEmptyValuesInCollection() {
        Iterable<String> kvstrings = List.of("key1:value1", "", "key3:value3");

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> this.buildParser().mapKeyValuePairs(kvstrings));
    }

    @Test
    void mapIterableDisallowsMalformedValuesInCollection() {
        Iterable<String> kvstrings = List.of("key1:value1", "notdelimited", "key3:value3");

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> this.buildParser().mapKeyValuePairs(kvstrings));
    }

    @Test
    void mapIterablePairsOutputIsMutable() {
        Map<String, String> output1 = this.buildParser().mapKeyValuePairs((Iterable) null);
        assertThat(output1).isNotNull();

        assertDoesNotThrow(() -> output1.put("test", "value"));
        assertThat(output1)
                .hasSize(1)
                .containsKey("test")
                .containsEntry("test", "value");

        Map<String, String> output2 = this.buildParser().mapKeyValuePairs(List.of("key:value"));
        assertThat(output2).isNotNull();

        assertDoesNotThrow(() -> output2.put("test", "value"));
        assertThat(output2)
                .hasSize(2)
                .containsKey("test")
                .containsEntry("test", "value");
    }

    @Test
    void mapArrayPairs() {
        String[] kvstrings = new String[] {
            "key1:value1",
            "key2:value2",
            "key3:value3" };

        Map<String, String> expected = Map.of(
            "key1", "value1",
            "key2", "value2",
            "key3", "value3");

        Map<String, String> output = this.buildParser().mapKeyValuePairs(kvstrings);
        assertThat(output).isNotNull();
        assertThat(output).containsExactlyInAnyOrderEntriesOf(expected);
    }

    @Test
    void mapArrayPairsWithMultipleDelimiters() {
        String[] kvstrings = new String[] {
            "key1:value1:extra",
            "key2:value2:split:data",
            "key3:value3:1:2:3" };

        Map<String, String> expected = Map.of(
            "key1", "value1:extra",
            "key2", "value2:split:data",
            "key3", "value3:1:2:3");

        Map<String, String> output = this.buildParser().mapKeyValuePairs(kvstrings);
        assertThat(output).isNotNull();
        assertThat(output).containsExactlyInAnyOrderEntriesOf(expected);
    }

    @Test
    void mapArrayPairsDeduplicatesKeys() {
        String[] kvstrings = new String[] {
            "key1:value1",
            "key2:value2",
            "key1:value3" };

        Map<String, String> expected = Map.of(
            "key1", "value3",
            "key2", "value2");

        Map<String, String> output = this.buildParser().mapKeyValuePairs(kvstrings);
        assertThat(output).isNotNull();
        assertThat(output).containsExactlyInAnyOrderEntriesOf(expected);
    }

    @Test
    void mapArrayPairsPermitsNullCollection() {
        Map<String, String> output = this.buildParser().mapKeyValuePairs((String[]) null);
        assertThat(output).isNotNull();
        assertThat(output).isEmpty();
    }

    @Test
    void mapArrayPairsPermitsEmptyCollection() {
        Map<String, String> output = this.buildParser().mapKeyValuePairs();
        assertThat(output).isNotNull();
        assertThat(output).isEmpty();
    }

    @Test
    void mapArrayDisallowsNullValuesInCollection() {
        String[] kvstrings = new String[] { "key1:value1", null, "key3:value3" };

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> this.buildParser().mapKeyValuePairs(kvstrings));
    }

    @Test
    void mapArrayDisallowsEmptyValuesInCollection() {
        String[] kvstrings = new String[] { "key1:value1", "", "key3:value3" };

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> this.buildParser().mapKeyValuePairs(kvstrings));
    }

    @Test
    void mapArrayDisallowsMalformedValuesInCollection() {
        String[] kvstrings = new String[] { "key1:value1", "notdelimited", "key3:value3" };

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> this.buildParser().mapKeyValuePairs(kvstrings));
    }

    @Test
    void mapArrayPairsOutputIsMutable() {
        Map<String, String> output1 = this.buildParser().mapKeyValuePairs();
        assertThat(output1).isNotNull();

        assertDoesNotThrow(() -> output1.put("test", "value"));
        assertThat(output1)
                .hasSize(1)
                .containsKey("test")
                .containsEntry("test", "value");

        Map<String, String> output2 = this.buildParser().mapKeyValuePairs("key:value");
        assertThat(output2).isNotNull();

        assertDoesNotThrow(() -> output2.put("test", "value"));
        assertThat(output2)
                .hasSize(2)
                .containsKey("test")
                .containsEntry("test", "value");
    }

}
