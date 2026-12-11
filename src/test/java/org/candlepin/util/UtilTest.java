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
package org.candlepin.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.candlepin.util.Util.generateUUID;
import static org.mockito.Mockito.mock;

import org.candlepin.dto.api.server.v1.AttributeDTO;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.core.Appender;

import org.apache.commons.codec.binary.Base64;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;


import java.io.File;
import java.io.FileInputStream;
import java.io.FileWriter;
import java.io.Writer;
import java.text.SimpleDateFormat;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;


/**
 * Test Class for the Util class
 */
public class UtilTest {

    private Logger utilLogger;
    private Appender mockapp;

    @BeforeEach
    void init() {
        LoggerContext lc = (LoggerContext) LoggerFactory.getILoggerFactory();
        utilLogger = lc.getLogger(Util.class);
        mockapp = mock(Appender.class);
        utilLogger.addAppender(mockapp);
        utilLogger.setLevel(Level.DEBUG);
    }

    @Test
    void randomUUIDS() {
        assertThat(generateUUID()).isNotSameAs(generateUUID());
    }

    @Test
    void tomorrow() {
        // Due to the whole doing-stuff-takes-time thing, we need to allow a handful of milliseconds
        // to pass over this test. We'll assume things are functioning correctly if the actual result
        // is within a tolerable amount of milliseconds from our calculated time.
        long tolerance = 500;

        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_MONTH, 1);

        long expected = cal.getTimeInMillis();
        long actual = Util.yesterday().getTime();

        assertThat(actual - expected).isLessThanOrEqualTo(tolerance);
    }

    @Test
    void yesterday() {
        // Due to the whole doing-stuff-takes-time thing, we need to allow a handful of milliseconds
        // to pass over this test. We'll assume things are functioning correctly if the actual result
        // is within a tolerable amount of milliseconds from our calculated time.
        long tolerance = 500;

        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_MONTH, -1);

        long expected = cal.getTimeInMillis();
        long actual = Util.yesterday().getTime();

        assertThat(actual - expected).isLessThanOrEqualTo(tolerance);
    }

    @Test
    void midnight() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MILLISECOND, 0);

        Date expected = cal.getTime();
        Date actual = Util.midnight();

        assertThat(actual).isEqualTo(expected);
    }

    // This is pretty silly - basically doing the same thing the
    // method under test does...
    @Test
    void addDaysToDt() {
        Calendar c = Calendar.getInstance();
        c.setTime(new Date());
        c.add(Calendar.DAY_OF_MONTH, 10);
        int future = c.get(Calendar.DAY_OF_MONTH);
        c.setTime(Util.addDaysToDt(10));
        assertThat(c.get(Calendar.DAY_OF_MONTH)).isEqualTo(future);
    }

    @Test
    void addMinutesToDt() {
        Calendar c = Calendar.getInstance();
        c.setTime(new Date());
        c.add(Calendar.MINUTE, 10);
        int future = c.get(Calendar.MINUTE);
        c.setTime(Util.addMinutesToDt(10));
        assertThat(c.get(Calendar.MINUTE)).isEqualTo(future);
    }

    @Test
    void negativeAddDaysToDt() {
        Calendar c = Calendar.getInstance();
        c.setTime(new Date());
        c.add(Calendar.DAY_OF_MONTH, -10);
        int past = c.get(Calendar.DAY_OF_MONTH);

        c.setTime(Util.addDaysToDt(-10));
        assertThat(c.get(Calendar.DAY_OF_MONTH)).isEqualTo(past);
    }

    @Test
    void equals() {
        assertThat(Util.equals(null, null)).isTrue();
        assertThat(Util.equals("foo", "foo")).isTrue();
        assertThat(Util.equals("foo", "bar")).isFalse();
        assertThat(Util.equals(null, "foo")).isFalse();
    }

    @Test
    void uniquelong() {
        long[] unique = new long[10000];
        for (int i = 0; i < unique.length; i++) {
            unique[i] = Util.generateUniqueLong();
        }

        Set<Long> nodupes = new HashSet<>();
        for (int i = 0; i < unique.length; i++) {
            nodupes.add(unique[i]);
        }

        // if they are truly unique, the original array should
        // not have had any duplicates. Therefore, the Set
        // will have all of the same elements that the original
        // array had.
        assertThat(nodupes).hasSameSizeAs(unique);
    }

    @Test
    void base64() {
        String foo = "this will be cool";
        String basefoo = Util.toBase64(foo.getBytes());
        assertThat(basefoo).isNotNull();
        String decoded = new String(Base64.decodeBase64(basefoo.getBytes()));
        assertThat(foo).isEqualTo(decoded);
    }

    @Test
    void utcformat() {
        SimpleDateFormat sdf = Util.getUTCDateFormat();
        assertThat(sdf).isNotNull();
        assertThat(sdf.getTimeZone().getID()).isEqualTo("UTC");
    }

    @Test
    void readfile() throws Exception {
        File tmpfile = File.createTempFile("utiltest", "tmp");
        Writer out = new FileWriter(tmpfile);
        out.write("you're right");
        out.close();

        // read file appends a newline
        String line = Util.readFile(new FileInputStream(tmpfile));
        assertThat(line).isEqualTo("you're right\n");
        tmpfile.delete();
    }

    @Test
    void json() {
        String test = "I Love JSON";
        String json = Util.toJson(test);
        String result = Util.fromJson(json, String.class);
        assertThat(test).isEqualTo(result);
    }

    @Test
    void className() {
        assertThat(Util.getClassName(this.getClass())).isEqualTo("UtilTest");
    }

    @Test
    void isUuid() {
        assertThat(Util.isUuid("78d7e200-b7d6-4cfe-b7a9-5700e8094df3")).isTrue();
        // Mixed case should work as well
        assertThat(Util.isUuid("78d7E200-b7d6-4cfe-b7a9-5700e8094DF3")).isTrue();
        // Different length should not
        assertThat(Util.isUuid("78d7E200-b7d6-4cfe-b7a9-5700e8094DF34")).isFalse();
        assertThat(Util.isUuid("78d7e200-b7d6-4cf-b7a9-5700e8094df3")).isFalse();
        // No Gs
        assertThat(Util.isUuid("78d7E200-b7d6-4cfe-b7g9-5700e8094DF3")).isFalse();
    }

    @Test
    void reverseEndian() {
        assertThat(Util.reverseEndian("1234")).isEqualTo("3412");
        // Supporting adding zeroes for padding probably isn't necessary,
        // but just in case this method is used elsewhere
        assertThat(Util.reverseEndian("123")).isEqualTo("2301");
        // Test small inputs
        assertThat(Util.reverseEndian("12")).isEqualTo("12");
        // This case might be useful to keep in mind
        assertThat(Util.reverseEndian("1")).isEqualTo("01");
        // Test smaller inputs
        assertThat(Util.reverseEndian("")).isEmpty();
    }

    /*
     * By the time this method has been called, we should have already verified
     * uuidness.  We shouldn't have to worry about length or bad characters
     */
    @Test
    void transformUuid() {
        String uuid = "78d7e200-b7d6-4cfe-b7a9-5700e8094df3";
        String expected = "00e2d778-d6b7-fe4c-b7a9-5700e8094df3";
        assertThat(Util.transformUuid(uuid)).isEqualTo(expected);
    }

    @Test
    void possibleUuids() {
        String uuid = "78d7e200-b7d6-4cfe-b7a9-5700e8094df3";
        String expectedReversed = "00e2d778-d6b7-fe4c-b7a9-5700e8094df3";
        List<String> result = Util.getPossibleUuids(uuid);
        assertThat(result)
                .hasSize(2)
                .contains(uuid)
                .contains(expectedReversed);
    }

    @Test
    void possibleUuidsForcesLowerCase() {
        String uuid = "78d7e200-b7d6-4cfE-b7a9-5700e8094DF3";
        String expectedUuid = "78d7e200-b7d6-4cfe-b7a9-5700e8094df3";
        String expectedReversed = "00e2d778-d6b7-fe4c-b7a9-5700e8094df3";
        List<String> result = Util.getPossibleUuids(uuid);
        assertThat(result)
                .hasSize(2)
                // Both the uuid and endian-reversed id should be lower case
                .contains(expectedUuid)
                .contains(expectedReversed);
    }

    @Test
    void possibleUuidsWithNonUuid() {
        String id = "some_non_uuid";
        List<String> result = Util.getPossibleUuids(id);
        assertThat(result)
                .hasSize(1)
                .contains(id);
    }

    @Test
    void possibleUuidsWithEmptyString() {
        String id = "";
        List<String> result = Util.getPossibleUuids(id);
        assertThat(result)
                .hasSize(1)
                .contains(id);
    }

    @Test
    void possibleUuidsWithNull() {
        String id = null;
        List<String> result = Util.getPossibleUuids(id);
        assertThat(result)
                .hasSize(1)
                .contains(id);
    }

    private interface TestClosable {
        void close();
    }

    @Test
    void getHostname() throws Exception {
        String hostname = Util.getHostname();
        assertThat(hostname).isNotNull();
    }

    @Test
    void parseOffsetDateTimeFromZonedDateTimePattern() {
        DateTimeFormatter formatter = new DateTimeFormatterBuilder()
            .appendPattern("EEE, dd MMM yyyy HH:mm:ss z")
            .toFormatter();
        OffsetDateTime actualDate = Util.parseOffsetDateTime(formatter, "Mon, 11 Jan 2021 15:30:05 EST");
        assertThat(actualDate).hasToString("2021-01-11T15:30:05-05:00");
    }

    @Test
    void parseOffsetDateTimeFromLocalDateTimePattern() {
        DateTimeFormatter formatter = new DateTimeFormatterBuilder()
            .appendPattern("EEE, dd MMM yyyy HH:mm:ss")
            .toFormatter();
        OffsetDateTime actualDate = Util.parseOffsetDateTime(formatter, "Mon, 11 Jan 2021 15:30:05");
        assertThat(actualDate).hasToString("2021-01-11T15:30:05Z");
    }

    @Test
    void parseOffsetDateTimeFromLocalDatePattern() {
        DateTimeFormatter formatter = new DateTimeFormatterBuilder()
            .appendPattern("EEE, dd MMM yyyy")
            .toFormatter();
        OffsetDateTime actualDate = Util.parseOffsetDateTime(formatter, "Mon, 11 Jan 2021");
        assertThat(actualDate).hasToString("2021-01-11T00:00Z");
    }

    @Nested
    class ToListTest {

        @Test
        @DisplayName("A null cannot be split")
        void nullString() {
            assertThat(Util.toList(null)).isEmpty();
        }

        @ParameterizedTest(name = "An invalid value: \"{0}\" cannot be split")
        @ValueSource(strings = {"", " ", " , "})
        void emptyString(String list) {
            assertThat(Util.toList(list)).isEmpty();
        }

        @ParameterizedTest(name = "A valid value: \"{0}\" can be split")
        @ValueSource(strings = {"item1, item2", " item1,item2 ", " item1 , item2 "})
        void validString(String list) {
            List<String> items = Util.toList(list);

            assertThat(items)
                    .hasSize(2)
                    .contains("item1")
                    .contains("item2");
        }
    }


    @Nested
    class ToSetTests {
        private void verifyOutput(Set<String> output, String... expectedElements) {
            assertThat(output)
                .isNotNull()
                .hasSameSizeAs(expectedElements)
                .containsExactlyInAnyOrder(expectedElements);
        }

        @Test
        void nullInputs() {
            assertThat(Util.toSet(null))
                .isEmpty();
        }

        @ParameterizedTest
        @ValueSource(strings = { "", " ", " , ", ",,," })
        void emptyInputs(String input) {
            assertThat(Util.toSet(input))
                .isEmpty();
        }

        @Test
        void commaDelimitedValuesAreConvertedProperly() {
            String input = "v1,v2,v3";

            this.verifyOutput(Util.toSet(input), "v1", "v2", "v3");
        }

        @Test
        void leadingWhitespaceIsDiscarded() {
            String input = "   v1, v2, v3";

            this.verifyOutput(Util.toSet(input), "v1", "v2", "v3");
        }

        @Test
        void trailingWhitespaceIsDiscarded() {
            String input = "v1  ,v2  ,v3   ";

            this.verifyOutput(Util.toSet(input), "v1", "v2", "v3");
        }

        @Test
        void internalWhitespaceisRetained() {
            String input = " v 1 , v 2 , v 3 ";

            this.verifyOutput(Util.toSet(input), "v 1", "v 2", "v 3");
        }

        @ParameterizedTest
        @ValueSource(strings = { ",v1,,v2,,v3,", ",,,v1,,,v2,,,v3,,," })
        void emptyElementsAreDiscarded(String input) {
            this.verifyOutput(Util.toSet(input), "v1", "v2", "v3");
        }

        @ParameterizedTest
        @ValueSource(strings = { " ,v1, , ,v2, , ,v3, ", "   ,v1,   ,v2,   ,v3,   " })
        void blankElementsAreDiscarded(String input) {
            this.verifyOutput(Util.toSet(input), "v1", "v2", "v3");
        }

        @ParameterizedTest
        @ValueSource(strings = { "v1,v2,v2,v1", "v1,v2,v1,v2", "v1,v1,v1,v2,v2,v2" })
        void duplicatedValuesAreDiscarded(String input) {
            this.verifyOutput(Util.toSet(input), "v1", "v2");
        }

        @Test
        void outputIsImmutable() {
            Set<String> output = Util.toSet("1,2,3");
            assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> output.add("4"));
        }
    }

    @Nested
    class EncodeUrlTest {

        @Test
        void nullString() {
            assertThat(Util.encodeUrl(null)).isEmpty();
        }

        @Test
        void encodesSpecialCharacters() {
            String text = "/org!  #$%&'()*+,/123:;=?@[]\"-.<>\\^_`{|}~£円/$env/";
            String expected = "%2Forg%21++%23%24%25%26%27%28%29*%2B%2C%2F123%3A%3B%3D%3F%40%5B%5D%22-." +
                "%3C%3E%5C%5E_%60%7B%7C%7D%7E%C2%A3%E5%86%86%2F%24env%2F";
            assertThat(Util.encodeUrl(text)).isEqualTo(expected);
        }
    }

    public static AttributeDTO buildAttributeDTO(String name, String value) {
        return new AttributeDTO()
            .name(name)
            .value(value);
    }

    @Nested
    class AttributesDTOToMapTests {
        @Test
        void toMap() {
            List<AttributeDTO> attribList = List.of(
                buildAttributeDTO("test_attrib-1", "test_value"),
                buildAttributeDTO("test_attrib-2", "test_value-2"),
                buildAttributeDTO("test_attrib-3", ""));

            Map<String, String> attribMap = Util.toMap(attribList);

            assertThat(attribMap)
                    .isNotNull()
                    .hasSameSizeAs(attribList);

            for (AttributeDTO attrib : attribList) {
                assertThat(attribMap)
                        .containsKey(attrib.getName())
                        .containsEntry(attrib.getName(), attrib.getValue());
            }
        }

        @Test
        void toMapHandlesNullCollections() {
            Map<String, String> attribMap = Util.toMap(null);

            assertThat(attribMap).isNull();
        }

        @Test
        void toMapHandlesEmptyCollections() {
            Map<String, String> attribMap = Util.toMap(Collections.emptyList());

            assertThat(attribMap).isNotNull();
            assertThat(attribMap).isEmpty();
        }

        @Test
        void toMapHandlesDuplicateKeys() {
            String key = "test_attrib";
            String valueA = "test_value-A";
            String valueB = "test_value-B";

            List<AttributeDTO> attribList = List.of(
                buildAttributeDTO(key, valueA),
                buildAttributeDTO("test_attrib-2", "some attribute"),
                buildAttributeDTO(key, valueB));

            Map<String, String> attribMap = Util.toMap(attribList);

            assertThat(attribMap)
                    .hasSize(2)
                    .containsKey(key)
                    .containsEntry(key, valueB);
        }

        @Test
        void toMapDiscardsNullAttributes() {
            List<AttributeDTO> attribList = new ArrayList<>();
            attribList.add(null);
            attribList.add(buildAttributeDTO("test_attrib-1", "test_value"));
            attribList.add(null);
            attribList.add(buildAttributeDTO("test_attrib-2", "another_value"));
            attribList.add(null);

            Map<String, String> attribMap = Util.toMap(attribList);

            assertThat(attribMap)
                    .hasSize(2);

            for (AttributeDTO attrib : attribList) {
                if (attrib == null) {
                    continue;
                }

                assertThat(attribMap)
                        .containsKey(attrib.getName())
                        .containsEntry(attrib.getName(), attrib.getValue());
            }
        }

        @Test
        void toMapDiscardsAttributesWithEmptyKeys() {
            List<AttributeDTO> attribList = List.of(
                buildAttributeDTO("", "test_value"),
                buildAttributeDTO("test_attrib-2", "another_value"),
                buildAttributeDTO("", "dead value"),
                buildAttributeDTO("test_attrib-3", "a third value"),
                buildAttributeDTO("", "also discarded"));

            Map<String, String> attribMap = Util.toMap(attribList);

            assertThat(attribMap)
                    .hasSize(2);

            for (AttributeDTO attrib : attribList) {
                if (attrib.getName().isEmpty()) {
                    continue;
                }

                assertThat(attribMap)
                        .containsKey(attrib.getName())
                        .containsEntry(attrib.getName(), attrib.getValue());
            }
        }

        @Test
        void toMapDiscardsAttributesWithNullKeys() {
            List<AttributeDTO> attribList = List.of(
                buildAttributeDTO(null, "test_value"),
                buildAttributeDTO("test_attrib-2", "another_value"),
                buildAttributeDTO(null, "dead value"),
                buildAttributeDTO("test_attrib-3", "a third value"),
                buildAttributeDTO(null, "also discarded"));

            Map<String, String> attribMap = Util.toMap(attribList);

            assertThat(attribMap)
                    .hasSize(2);

            for (AttributeDTO attrib : attribList) {
                if (attrib.getName() == null) {
                    continue;
                }

                assertThat(attribMap)
                        .containsKey(attrib.getName())
                        .containsEntry(attrib.getName(), attrib.getValue());
            }
        }

        @Test
        void toMapDiscardsAttributesWithNullValues() {
            List<AttributeDTO> attribList = List.of(
                buildAttributeDTO("test_attrib-1", "value 1"),
                buildAttributeDTO("test_attrib-2", null),
                buildAttributeDTO("test_attrib-3", "value 3"),
                buildAttributeDTO("test_attrib-4", null),
                buildAttributeDTO("test_attrib-5", "value 5"));

            Map<String, String> attribMap = Util.toMap(attribList);

            assertThat(attribMap)
                    .hasSize(3);

            for (AttributeDTO attrib : attribList) {
                if (attrib.getValue() != null) {
                    assertThat(attribMap)
                            .containsKey(attrib.getName())
                            .containsEntry(attrib.getName(), attrib.getValue());
                }
                else {
                    assertThat(attribMap).doesNotContainKey(attrib.getName());
                }
            }
        }
    }

    @Test
    void shouldStripPrefix() {
        String text = "candlepin.async.jobs.org.candlepin.schedule";
        String result = Util.stripPrefix(text, "candlepin.async.jobs.");

        assertThat(result).isEqualTo("org.candlepin.schedule");
    }

    @Test
    void shouldStripPrefixIfPresent() {
        String text = "candlepin.async.jobs.org.candlepin.schedule";
        String result = Util.stripPrefix(text, "org.candlepin.async.jobs.");

        assertThat(result).isEqualTo(text);
    }

    @Test
    void isFalse() {
        assertThat(Util.isFalse(null)).isTrue();
        assertThat(Util.isFalse(false)).isTrue();
        assertThat(Util.isFalse(true)).isFalse();
    }

    @Nested
    class ListsAreEqualTests {
        @Test
        void listsAreEqual() {
            List<String> ulist = List.of("a", "b", "c");
            ArrayList<String> arrlist = new ArrayList<>(ulist);
            LinkedList<String> llist = new LinkedList<>(ulist);

            assertThat(Util.listsAreEqual(null, null, String::equals)).isTrue();
            assertThat(Util.listsAreEqual(ulist, ulist, String::equals)).isTrue();
            assertThat(Util.listsAreEqual(ulist, arrlist, String::equals)).isTrue();
            assertThat(Util.listsAreEqual(ulist, llist, String::equals)).isTrue();
            assertThat(Util.listsAreEqual(arrlist, arrlist, String::equals)).isTrue();
            assertThat(Util.listsAreEqual(arrlist, llist, String::equals)).isTrue();
            assertThat(Util.listsAreEqual(llist, llist, String::equals)).isTrue();
        }

        @Test
        void checksElementCount() {
            List<String> list1 = List.of("a", "b", "c");
            List<String> list2 = List.of("a", "b", "c", "d");

            assertThat(Util.listsAreEqual(list1, list2, String::equals)).isFalse();
            assertThat(Util.listsAreEqual(list2, list1, String::equals)).isFalse();
        }

        @Test
        void considersDuplicateElements() {
            List<String> list1 = List.of("a", "b", "b", "c");
            List<String> list2 = List.of("a", "b", "c", "c");

            assertThat(Util.listsAreEqual(list1, list2, String::equals)).isFalse();
            assertThat(Util.listsAreEqual(list2, list1, String::equals)).isFalse();
        }

        @Test
        void considersElementOrder() {
            List<String> list1 = List.of("a", "b", "c");
            List<String> list2 = List.of("c", "b", "a");

            assertThat(Util.listsAreEqual(list1, list2, String::equals)).isFalse();
            assertThat(Util.listsAreEqual(list2, list1, String::equals)).isFalse();
        }

        @Test
        void checksNullElementsForEquality() {
            List<String> list1 = Arrays.asList("a", null, "c");
            List<String> list2 = Arrays.asList("a", "b", "c");

            assertThat(Util.listsAreEqual(list1, list2, String::equals)).isFalse();
            assertThat(Util.listsAreEqual(list2, list1, String::equals)).isFalse();
        }

        @Test
        void checksForNullLists() {
            List<String> list1 = List.of("a", "b", "c");

            assertThat(Util.listsAreEqual(list1, null, String::equals)).isFalse();
            assertThat(Util.listsAreEqual(null, list1, String::equals)).isFalse();
        }

        @Test
        void considersNullElements() {
            List<String> list1 = Arrays.asList("a", null, "c");
            List<String> list2 = Arrays.asList("a", null, "c");

            assertThat(Util.listsAreEqual(list1, list2, String::equals)).isTrue();
            assertThat(Util.listsAreEqual(list2, list1, String::equals)).isTrue();
        }

        @Test
        void requiresElementComparator() {
            List<String> list1 = List.of("a", "b", "c");
            List<String> list2 = List.of("1", "2", "3");

            assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> Util.listsAreEqual(list1, list2, null));
        }
    }

}
