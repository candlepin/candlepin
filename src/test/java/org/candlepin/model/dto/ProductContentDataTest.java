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

import org.candlepin.model.Content;
import org.candlepin.model.ProductContent;
import org.candlepin.util.Util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.stream.Stream;

/**
 * Test suite for the ProductContentData class
 */
class ProductContentDataTest {

    @Test
    void getSetContent() {
        ProductContentData dto = new ProductContentData();
        ContentData input = new ContentData("id", "name", "type", "label", "vendor");

        ContentData output = dto.getContent();
        assertThat(output).isNull();

        ProductContentData output2 = dto.setContent(input);
        assertThat(dto).isSameAs(output2);

        output = dto.getContent();
        assertThat(output).isEqualTo(input);
    }

    @Test
    void getSetEnabled() {
        ProductContentData dto = new ProductContentData();
        Boolean input = Boolean.TRUE;

        Boolean output = dto.isEnabled();
        assertThat(output).isNull();

        ProductContentData output2 = dto.setEnabled(input);
        assertThat(dto).isSameAs(output2);

        output = dto.isEnabled();
        assertThat(output).isEqualTo(input);
    }

    protected static Stream<Object[]> getValuesForEqualityAndReplication() {
        ContentData input1 = new ContentData("id1", "name1", "type1", "label1", "vendor1");
        ContentData input2 = new ContentData("id2", "name2", "type2", "label2", "vendor2");

        return Stream.of(
            new Object[] { "Content", input1, input2 },
            new Object[] { "Enabled", Boolean.TRUE, Boolean.FALSE }
        );
    }

    protected Method[] getAccessorAndMutator(String methodSuffix, Class mutatorInputClass)
        throws Exception {

        Method accessor = null;
        Method mutator = null;

        try {
            accessor = ProductContentData.class.getDeclaredMethod("get" + methodSuffix);
        }
        catch (NoSuchMethodException e) {
            accessor = ProductContentData.class.getDeclaredMethod("is" + methodSuffix);
        }

        try {
            mutator = ProductContentData.class.getDeclaredMethod("set" + methodSuffix, mutatorInputClass);
        }
        catch (NoSuchMethodException e) {
            if (!Collection.class.isAssignableFrom(mutatorInputClass)) {
                throw e;
            }

            mutator = ProductContentData.class.getDeclaredMethod("set" + methodSuffix, Collection.class);
        }

        return new Method[] { accessor, mutator };
    }

    @Test
    void baseEquality() {
        ProductContentData lhs = new ProductContentData();
        ProductContentData rhs = new ProductContentData();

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

        ProductContentData lhs = new ProductContentData();
        ProductContentData rhs = new ProductContentData();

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

        ProductContentData base = new ProductContentData();

        mutator.invoke(base, value1);

        ProductContentData clone = (ProductContentData) base.clone();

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

        ProductContentData base = new ProductContentData();
        ProductContentData source = new ProductContentData();

        mutator.invoke(source, value1);
        base.populate(source);

        // Verify only the specified field was set
        for (Method method : ProductContentData.class.getDeclaredMethods()) {
            if (method.getName().matches("^(get|is)\\w+")) {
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

    @Test
    void populateWithEntityContent() {
        Content contentEntity = new Content("id1")
            .setName("name1")
            .setType("type1")
            .setLabel("label1")
            .setVendor("vendor1");

        ContentData contentData = contentEntity.toDTO();

        ProductContentData base = new ProductContentData();
        ProductContent source = new ProductContent(contentEntity, true);

        base.populate(source);

        assertThat(base.getContent()).isEqualTo(contentData);
        assertThat(base.isEnabled()).isTrue();
    }
}
