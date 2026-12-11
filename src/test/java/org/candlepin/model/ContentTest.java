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
package org.candlepin.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.candlepin.test.DatabaseTestFixture;
import org.candlepin.test.TestUtil;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.stream.Stream;

/**
 * ContentTest
 */
class ContentTest extends DatabaseTestFixture {

    @Test
    void content() {
        Owner owner = this.createOwner("Example-Corporation");

        Content content = TestUtil.createContent("test-content");

        HashSet<String> modifiedProductIds = new HashSet<>();
        modifiedProductIds.add("ProductA");
        modifiedProductIds.add("ProductB");

        content.setModifiedProductIds(modifiedProductIds);
        long metadataExpire = 60 * 60 * 24;
        content.setMetadataExpiration(metadataExpire);

        contentCurator.create(content);

        Content lookedUp = contentCurator.get(content.getUuid());
        assertThat(lookedUp.getContentUrl()).isEqualTo(content.getContentUrl());

        assertThat(lookedUp.getModifiedProductIds()).contains("ProductB");
        assertThat(lookedUp.getMetadataExpiration()).isEqualTo(metadataExpire);
    }

    @Test
    void contentWithArches() {
        Owner owner = this.createOwner("Example-Corporation");

        String arches = "x86_64, i386";
        Content content = TestUtil.createContent("test_content");
        content.setArches(arches);
        contentCurator.create(content);

        Content lookedUp = contentCurator.get(content.getUuid());
        assertThat(arches).isEqualTo(lookedUp.getArches());
    }

    protected static Stream<Arguments> getValuesForEqualityAndReplication() {
        return Stream.of(
            Arguments.of("Type", "test_value", "alt_value"),
            Arguments.of("Label", "test_value", "alt_value"),
            Arguments.of("Name", "test_value", "alt_value"),
            Arguments.of("Vendor", "test_value", "alt_value"),
            Arguments.of("ContentUrl", "test_value", "alt_value"),
            Arguments.of("RequiredTags", "test_value", "alt_value"),
            Arguments.of("ReleaseVersion", "test_value", "alt_value"),
            Arguments.of("GpgUrl", "test_value", "alt_value"),
            Arguments.of("MetadataExpiration", 1234L, 5678L),
            Arguments.of("ModifiedProductIds", Arrays.asList("1", "2", "3"), Arrays.asList("4", "5", "6")),
            Arguments.of("Arches", "test_value", "alt_value"));
    }

    protected Method[] getAccessorAndMutator(String methodSuffix, Class mutatorInputClass)
        throws Exception {

        Method accessor = null;
        Method mutator = null;

        try {
            accessor = Content.class.getDeclaredMethod("get" + methodSuffix);
        }
        catch (NoSuchMethodException e) {
            accessor = Content.class.getDeclaredMethod("is" + methodSuffix);
        }

        try {
            mutator = Content.class.getDeclaredMethod("set" + methodSuffix, mutatorInputClass);
        }
        catch (NoSuchMethodException e) {
            if (Collection.class.isAssignableFrom(mutatorInputClass)) {
                mutator = Content.class.getDeclaredMethod("set" + methodSuffix, Collection.class);
            }
            else if (Boolean.class.isAssignableFrom(mutatorInputClass)) {
                mutator = Content.class.getDeclaredMethod("set" + methodSuffix, boolean.class);
            }
            else {
                throw e;
            }
        }

        return new Method[] { accessor, mutator };
    }

    @Test
    void baseEquality() {
        Content lhs = new Content();
        Content rhs = new Content();

        assertThat(lhs).isNotEqualTo(null);
        assertThat(lhs).isEqualTo(lhs);
        assertThat(rhs).isEqualTo(rhs);
        assertThat(rhs).isEqualTo(lhs);
        assertThat(lhs).isEqualTo(rhs);
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @MethodSource("getValuesForEqualityAndReplication")
    void equality(String valueName, Object value1, Object value2) throws Exception {
        Method[] methods = this.getAccessorAndMutator(valueName, value1.getClass());
        Method accessor = methods[0];
        Method mutator = methods[1];

        Content lhs = new Content();
        Content rhs = new Content();

        mutator.invoke(lhs, value1);
        mutator.invoke(rhs, value1);

        assertThat(accessor.invoke(rhs)).isEqualTo(accessor.invoke(lhs));
        assertThat(rhs).isEqualTo(lhs);
        assertThat(lhs).isEqualTo(rhs);
        assertThat(lhs).isEqualTo(lhs);
        assertThat(rhs).isEqualTo(rhs);

        mutator.invoke(rhs, value2);

        assertThat(accessor.invoke(rhs)).isNotEqualTo(accessor.invoke(lhs));
        assertThat(rhs).isNotEqualTo(lhs);
        assertThat(lhs).isNotEqualTo(rhs);
        assertThat(lhs).isEqualTo(lhs);
        assertThat(rhs).isEqualTo(rhs);
    }

    protected static Stream<Arguments> getValueNamesForNullConversion() {
        return Stream.of(
            Arguments.of("ContentUrl"),
            Arguments.of("RequiredTags"),
            Arguments.of("ReleaseVersion"),
            Arguments.of("GpgUrl"),
            Arguments.of("Arches"));
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @MethodSource("getValueNamesForNullConversion")
    void emptyToNullConversion(String valueName) throws Exception {
        Method[] methods = this.getAccessorAndMutator(valueName, String.class);
        Method accessor = methods[0];
        Method mutator = methods[1];

        Content content = new Content();

        assertThat(accessor.invoke(content)).isNull();
        mutator.invoke(content, "");
        assertThat(accessor.invoke(content)).isNull();
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @MethodSource("getValueNamesForNullConversion")
    void emptyToNullConversionMaintainsEquality(String valueName) throws Exception {
        Method[] methods = this.getAccessorAndMutator(valueName, String.class);
        Method accessor = methods[0];
        Method mutator = methods[1];

        Content lhs = new Content();
        Content rhs = new Content();

        assertThat(rhs).isEqualTo(lhs);
        assertThat(rhs).hasSameHashCodeAs(lhs);

        // Put an empty value in the rhs and verify that the conversion to null maintains
        // equality with the unmodified lhs (which should default to nulls)
        mutator.invoke(rhs, "");

        assertThat(rhs).isEqualTo(lhs);
        assertThat(rhs).hasSameHashCodeAs(lhs);
    }
}
