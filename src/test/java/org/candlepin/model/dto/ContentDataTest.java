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
package org.candlepin.model.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.candlepin.model.Content;
import org.candlepin.util.Util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collection;
import java.util.Iterator;
import java.util.stream.Stream;

/**
 * Test suite for the ContentData class
 */
class ContentDataTest {

    // public .* (?:get|is)(.*)\(\) {\npublic .* set\1\(.*\) {

    // @Test
    // public void testGetSet\1() {
    //     ContentData dto = new ContentData();
    //     String input = "test_value";

    //     String output = dto.get\1();
    //     assertNull(output);

    //     ContentData output2 = dto.set\1(input);
    //     assertSame(output2, dto);

    //     output = dto.get\1();
    //     assertEquals(input, output);
    // }

    protected static Stream<Object> getBadStringValues() {
        return Stream.of(null, "");
    }

    @Test
    void getSetUuid() {
        ContentData dto = new ContentData();
        String input = "test_value";

        String output = dto.getUuid();
        assertThat(output).isNull();

        ContentData output2 = dto.setUuid(input);
        assertThat(dto).isSameAs(output2);

        output = dto.getUuid();
        assertThat(output).isEqualTo(input);
    }

    @Test
    void getSetId() {
        ContentData dto = new ContentData();
        String input = "test_id";

        String output = dto.getId();
        assertThat(output).isNull();

        ContentData output2 = dto.setId(input);
        assertThat(dto).isSameAs(output2);

        output = dto.getId();
        assertThat(output).isEqualTo(input);
    }

    @ParameterizedTest
    @MethodSource("getBadStringValues")
    void getSetIdBadValues(String input) {
        ContentData dto = new ContentData();

        String output = dto.getId();
        assertThat(output).isNull();
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> dto.setId(input));
    }

    @Test
    void getSetType() {
        ContentData dto = new ContentData();
        String input = "test_value";

        String output = dto.getType();
        assertThat(output).isNull();

        ContentData output2 = dto.setType(input);
        assertThat(dto).isSameAs(output2);

        output = dto.getType();
        assertThat(output).isEqualTo(input);
    }

    @Test
    void getSetLabel() {
        ContentData dto = new ContentData();
        String input = "test_value";

        String output = dto.getLabel();
        assertThat(output).isNull();

        ContentData output2 = dto.setLabel(input);
        assertThat(dto).isSameAs(output2);

        output = dto.getLabel();
        assertThat(output).isEqualTo(input);
    }

    @Test
    void getSetName() {
        ContentData dto = new ContentData();
        String input = "test_value";

        String output = dto.getName();
        assertThat(output).isNull();

        ContentData output2 = dto.setName(input);
        assertThat(dto).isSameAs(output2);

        output = dto.getName();
        assertThat(output).isEqualTo(input);
    }

    @Test
    void getSetVendor() {
        ContentData dto = new ContentData();
        String input = "test_value";

        String output = dto.getVendor();
        assertThat(output).isNull();

        ContentData output2 = dto.setVendor(input);
        assertThat(dto).isSameAs(output2);

        output = dto.getVendor();
        assertThat(output).isEqualTo(input);
    }

    @Test
    void getSetContentUrl() {
        ContentData dto = new ContentData();
        String input = "test_value";

        String output = dto.getContentUrl();
        assertThat(output).isNull();

        ContentData output2 = dto.setContentUrl(input);
        assertThat(dto).isSameAs(output2);

        output = dto.getContentUrl();
        assertThat(output).isEqualTo(input);
    }

    @Test
    void getSetRequiredTags() {
        ContentData dto = new ContentData();
        String input = "test_value";

        String output = dto.getRequiredTags();
        assertThat(output).isNull();

        ContentData output2 = dto.setRequiredTags(input);
        assertThat(dto).isSameAs(output2);

        output = dto.getRequiredTags();
        assertThat(output).isEqualTo(input);
    }

    @Test
    void getSetReleaseVersion() {
        ContentData dto = new ContentData();
        String input = "test_value";

        String output = dto.getReleaseVersion();
        assertThat(output).isNull();

        ContentData output2 = dto.setReleaseVersion(input);
        assertThat(dto).isSameAs(output2);

        output = dto.getReleaseVersion();
        assertThat(output).isEqualTo(input);
    }

    @Test
    void getSetGpgUrl() {
        ContentData dto = new ContentData();
        String input = "test_value";

        String output = dto.getGpgUrl();
        assertThat(output).isNull();

        ContentData output2 = dto.setGpgUrl(input);
        assertThat(dto).isSameAs(output2);

        output = dto.getGpgUrl();
        assertThat(output).isEqualTo(input);
    }

    @Test
    void getSetMetadataExpiration() {
        ContentData dto = new ContentData();
        Long input = 12345L;

        Long output = dto.getMetadataExpiration();
        assertThat(output).isNull();

        ContentData output2 = dto.setMetadataExpiration(input);
        assertThat(dto).isSameAs(output2);

        output = dto.getMetadataExpiration();
        assertThat(output).isEqualTo(input);
    }

    @Test
    void getSetModifiedProductIds() {
        ContentData dto = new ContentData();
        Collection<String> input = Arrays.asList("1", "2", "3");

        Collection<String> output = dto.getModifiedProductIds();
        assertThat(output).isNull();

        ContentData output2 = dto.setModifiedProductIds(input);
        assertThat(dto).isSameAs(output2);

        output = dto.getModifiedProductIds();

        assertThat(Util.collectionsAreEqual(input, output)).isTrue();
    }

    @Test
    void addModifiedProductId() {
        ContentData dto = new ContentData();

        Collection<String> pids = dto.getModifiedProductIds();
        assertThat(pids).isNull();

        boolean output = dto.addModifiedProductId("1");
        pids = dto.getModifiedProductIds();

        assertThat(output).isTrue();
        assertThat(pids).isNotNull();
        assertThat(Util.collectionsAreEqual(Arrays.asList("1"), pids)).isTrue();

        output = dto.addModifiedProductId("2");
        pids = dto.getModifiedProductIds();

        assertThat(output).isTrue();
        assertThat(pids).isNotNull();
        assertThat(Util.collectionsAreEqual(Arrays.asList("1", "2"), pids)).isTrue();

        output = dto.addModifiedProductId("1");
        pids = dto.getModifiedProductIds();

        assertThat(output).isFalse();
        assertThat(pids).isNotNull();
        assertThat(Util.collectionsAreEqual(Arrays.asList("1", "2"), pids)).isTrue();
    }

    @Test
    void removeModifiedProductId() {
        ContentData dto = new ContentData();

        Collection<String> pids = dto.getModifiedProductIds();
        assertThat(pids).isNull();

        boolean output = dto.removeModifiedProductId("1");
        pids = dto.getModifiedProductIds();

        assertThat(output).isFalse();
        assertThat(pids).isNull();

        dto.setModifiedProductIds(Arrays.asList("1", "2"));
        pids = dto.getModifiedProductIds();

        assertThat(pids).isNotNull();
        assertThat(Util.collectionsAreEqual(Arrays.asList("1", "2"), pids)).isTrue();

        output = dto.removeModifiedProductId("1");
        pids = dto.getModifiedProductIds();

        assertThat(output).isTrue();
        assertThat(pids).isNotNull();
        assertThat(Util.collectionsAreEqual(Arrays.asList("2"), pids)).isTrue();

        output = dto.removeModifiedProductId("3");
        pids = dto.getModifiedProductIds();

        assertThat(output).isFalse();
        assertThat(pids).isNotNull();
        assertThat(Util.collectionsAreEqual(Arrays.asList("2"), pids)).isTrue();

        output = dto.removeModifiedProductId("2");
        pids = dto.getModifiedProductIds();

        assertThat(output).isTrue();
        assertThat(pids).isNotNull();
        assertThat(Util.collectionsAreEqual(Arrays.<String>asList(), pids)).isTrue();
    }

    @Test
    void getSetArches() {
        ContentData dto = new ContentData();
        String input = "test_value";

        String output = dto.getArches();
        assertThat(output).isNull();

        ContentData output2 = dto.setArches(input);
        assertThat(dto).isSameAs(output2);

        output = dto.getArches();
        assertThat(output).isEqualTo(input);
    }

    protected static Stream<Object[]> getValuesForEqualityAndReplication() {
        return Stream.of(
            new Object[] { "Uuid", "test_value", "alt_value" },
            new Object[] { "Id", "test_value", "alt_value" },
            new Object[] { "Type", "test_value", "alt_value" },
            new Object[] { "Label", "test_value", "alt_value" },
            new Object[] { "Name", "test_value", "alt_value" },
            new Object[] { "Vendor", "test_value", "alt_value" },
            new Object[] { "ContentUrl", "test_value", "alt_value" },
            new Object[] { "RequiredTags", "test_value", "alt_value" },
            new Object[] { "ReleaseVersion", "test_value", "alt_value" },
            new Object[] { "GpgUrl", "test_value", "alt_value" },
            new Object[] { "MetadataExpiration", 1234L, 5678L },
            new Object[] { "ModifiedProductIds", Arrays.asList("1", "2", "3"), Arrays.asList("4", "5", "6") },
            new Object[] { "Arches", "test_value", "alt_value" }
        );
    }

    protected static Method[] getAccessorAndMutator(String methodSuffix, Class mutatorInputClass)
        throws Exception {

        Method accessor = null;
        Method mutator = null;

        try {
            accessor = ContentData.class.getDeclaredMethod("get" + methodSuffix);
        }
        catch (NoSuchMethodException e) {
            accessor = ContentData.class.getDeclaredMethod("is" + methodSuffix);
        }

        try {
            mutator = ContentData.class.getDeclaredMethod("set" + methodSuffix, mutatorInputClass);
        }
        catch (NoSuchMethodException e) {
            if (!Collection.class.isAssignableFrom(mutatorInputClass)) {
                throw e;
            }

            mutator = ContentData.class.getDeclaredMethod("set" + methodSuffix, Collection.class);
        }

        return new Method[] { accessor, mutator };
    }

    @Test
    void baseEquality() {
        ContentData lhs = new ContentData();
        ContentData rhs = new ContentData();

        assertThat(lhs).isNotEqualTo(null);
        assertThat(lhs).isEqualTo(lhs);
        assertThat(rhs).isEqualTo(rhs);
        assertThat(rhs).isEqualTo(lhs);
        assertThat(lhs).isEqualTo(rhs);
    }

    @ParameterizedTest
    @MethodSource("getValuesForEqualityAndReplication")
    void equality(String valueName, Object value1, Object value2) throws Exception {
        Method[] methods = this.getAccessorAndMutator(valueName, value1.getClass());
        Method accessor = methods[0];
        Method mutator = methods[1];

        ContentData lhs = new ContentData();
        ContentData rhs = new ContentData();

        mutator.invoke(lhs, value1);
        mutator.invoke(rhs, value1);

        assertThat(accessor.invoke(rhs)).isEqualTo(accessor.invoke(lhs));
        assertThat(rhs).isEqualTo(lhs);
        assertThat(lhs).isEqualTo(rhs);
        assertThat(lhs).isEqualTo(lhs);
        assertThat(rhs).isEqualTo(rhs);
        assertThat(rhs).hasSameHashCodeAs(lhs);

        mutator.invoke(rhs, value2);

        assertThat(accessor.invoke(rhs)).isNotEqualTo(accessor.invoke(lhs));
        assertThat(rhs).isNotEqualTo(lhs);
        assertThat(lhs).isNotEqualTo(rhs);
        assertThat(lhs).isEqualTo(lhs);
        assertThat(rhs).isEqualTo(rhs);
    }

    @ParameterizedTest
    @MethodSource("getValuesForEqualityAndReplication")
    void testClone(String valueName, Object value1, Object value2) throws Exception {
        Method[] methods = this.getAccessorAndMutator(valueName, value1.getClass());
        Method accessor = methods[0];
        Method mutator = methods[1];

        ContentData base = new ContentData();

        mutator.invoke(base, value1);

        ContentData clone = (ContentData) base.clone();

        assertThat(accessor.invoke(clone)).isEqualTo(accessor.invoke(base));
        assertThat(clone).isEqualTo(base);
        assertThat(clone).hasSameHashCodeAs(base);
    }

    @ParameterizedTest
    @MethodSource("getValuesForEqualityAndReplication")
    void populateWithDTO(String valueName, Object value1, Object value2) throws Exception {
        Method[] methods = this.getAccessorAndMutator(valueName, value1.getClass());
        Method accessor = methods[0];
        Method mutator = methods[1];

        ContentData base = new ContentData();
        ContentData source = new ContentData();

        mutator.invoke(source, value1);
        base.populate(source);

        // Verify only the specified field was set
        for (Method method : ContentData.class.getDeclaredMethods()) {
            if (method.getName().matches("^(get|is)\\w+") &&
                !method.getName().equals("getRequiredProductIds")) {

                // The getRequiredProductIds method is a special case that would require large architectural
                // changes to these tests to handle properly. Basically, it's just another

                Object output = method.invoke(base);

                if (method.getName().equals(accessor.getName())) {
                    if (value1 instanceof Collection) {
                        assertThat(output).isInstanceOf(Collection.class);
                        assertThat(Util.collectionsAreEqual((Collection) value1, (Collection) output)).isTrue();
                    }
                    else {
                        assertThat(output).isEqualTo(value1);
                    }
                }
                else {
                    assertThat(output).isNull();
                }
            }
        }
    }

    protected static Stream<Object[]> getValuesPopulationByEntity() {
        return Stream.of(
            new Object[] { "Uuid", "test_value", null },
            new Object[] { "Type", "test_value", null },
            new Object[] { "Label", "test_value", null },
            new Object[] { "Name", "test_value", null },
            new Object[] { "Vendor", "test_value", null },
            new Object[] { "ContentUrl", "test_value", null },
            new Object[] { "RequiredTags", "test_value", null },
            new Object[] { "ReleaseVersion", "test_value", null },
            new Object[] { "GpgUrl", "test_value", null },
            new Object[] { "MetadataExpiration", 1234L, null },
            new Object[] { "ModifiedProductIds", Arrays.asList("1", "2", "3"), Arrays.asList() },
            new Object[] { "Arches", "test_value", null }
        );
    }

    @ParameterizedTest
    @MethodSource("getValuesPopulationByEntity")
    void populateWithEntity(String valueName, Object input, Object defaultValue) throws Exception {
        Method accessor = null;
        Method mutator = null;

        try {
            accessor = ContentData.class.getDeclaredMethod("get" + valueName);
        }
        catch (NoSuchMethodException e) {
            accessor = ContentData.class.getDeclaredMethod("is" + valueName);
        }

        try {
            mutator = Content.class.getDeclaredMethod("set" + valueName, input.getClass());
        }
        catch (NoSuchMethodException e) {
            if (Collection.class.isAssignableFrom(input.getClass())) {
                mutator = Content.class.getDeclaredMethod("set" + valueName, Collection.class);
            }
            else if (Boolean.class.isAssignableFrom(input.getClass())) {
                mutator = Content.class.getDeclaredMethod("set" + valueName, boolean.class);
            }
            else {
                throw e;
            }
        }

        ContentData base = new ContentData();
        Content source = new Content("test_content");

        mutator.invoke(source, input);
        base.populate(source);

        // Verify only the specified field was set
        for (Method method : ContentData.class.getDeclaredMethods()) {
            if (method.getName().matches("^(get|is)\\w+")) {
                Object output = method.invoke(base);

                if (method.getName().equals(accessor.getName())) {
                    if (input instanceof Collection) {
                        assertThat(output).isInstanceOf(Collection.class);
                        assertThat(Util.collectionsAreEqual((Collection) input, (Collection) output)).isTrue();
                    }
                    else {
                        assertThat(output).isEqualTo(input);
                    }
                }
                else {
                    Iterator<Object[]> i = getValuesPopulationByEntity().iterator();
                    while (i.hasNext()) {
                        Object[] values = i.next();
                        if (method.getName().endsWith((String) values[0])) {
                            if (values[2] instanceof Collection) {
                                assertThat(output).isInstanceOf(Collection.class);
                                assertThat(Util.collectionsAreEqual((Collection) values[2],
                                    (Collection) output)).isTrue();
                            }
                            else {
                                assertThat(output).isEqualTo(values[2]);
                            }
                        }
                    }
                }
            }
        }
    }

}
