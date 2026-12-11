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

import org.candlepin.model.AbstractHibernateObject;
import org.candlepin.test.TestUtil;
import org.candlepin.util.Util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Date;
import java.util.Iterator;
import java.util.stream.Stream;

/**
 * Test suite for the CandlepinDTO class
 */
class CandlepinDTOTest {

    public static class CandlepinDTOImpl extends CandlepinDTO {
        // Intentionally left empty
    }

    public static class HibernateObjectImpl extends AbstractHibernateObject {
        public String getId() {
            return null;
        }
    }

    @Test
    void getSetCreated() {
        CandlepinDTO dto = new CandlepinDTOImpl();
        Date input = TestUtil.createDate(1, 1, 2015);

        Date output = dto.getCreated();
        assertThat(output).isNull();

        CandlepinDTO output2 = dto.setCreated(input);
        assertThat(dto).isSameAs(output2);

        output = dto.getCreated();
        assertThat(output).isEqualTo(input);
    }

    @Test
    void getSetUpdated() {
        CandlepinDTO dto = new CandlepinDTOImpl();
        Date input = TestUtil.createDate(1, 1, 2015);

        Date output = dto.getUpdated();
        assertThat(output).isNull();

        CandlepinDTO output2 = dto.setUpdated(input);
        assertThat(dto).isSameAs(output2);

        output = dto.getUpdated();
        assertThat(output).isEqualTo(input);
    }

    protected static Stream<Object[]> getValuesForEqualityAndReplication() {
        return Stream.of(
            new Object[] { "Created", TestUtil.createDate(1, 1, 2015), TestUtil.createDate(2, 2, 2015) },
            new Object[] { "Updated", TestUtil.createDate(3, 3, 2016), TestUtil.createDate(4, 4, 2016) }
        );
    }

    protected Method[] getAccessorAndMutator(String methodSuffix, Class mutatorInputClass)
        throws Exception {

        Method accessor = null;
        Method mutator = null;

        try {
            accessor = CandlepinDTO.class.getDeclaredMethod("get" + methodSuffix);
        }
        catch (NoSuchMethodException e) {
            accessor = CandlepinDTO.class.getDeclaredMethod("is" + methodSuffix);
        }

        try {
            mutator = CandlepinDTO.class.getDeclaredMethod("set" + methodSuffix, mutatorInputClass);
        }
        catch (NoSuchMethodException e) {
            if (!Collection.class.isAssignableFrom(mutatorInputClass)) {
                throw e;
            }

            mutator = CandlepinDTO.class.getDeclaredMethod("set" + methodSuffix, Collection.class);
        }

        return new Method[] { accessor, mutator };
    }

    @Test
    void baseEquality() {
        CandlepinDTO lhs = new CandlepinDTOImpl();
        CandlepinDTO rhs = new CandlepinDTOImpl();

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

        CandlepinDTO lhs = new CandlepinDTOImpl();
        CandlepinDTO rhs = new CandlepinDTOImpl();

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

        CandlepinDTO base = new CandlepinDTOImpl();

        mutator.invoke(base, value1);

        CandlepinDTO clone = (CandlepinDTO) base.clone();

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

        CandlepinDTO base = new CandlepinDTOImpl();
        CandlepinDTO source = new CandlepinDTOImpl();

        mutator.invoke(source, value1);
        base.populate(source);

        // Verify only the specified field was set
        for (Method method : CandlepinDTOImpl.class.getDeclaredMethods()) {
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

    protected static Stream<Object[]> getValuesPopulationByEntity() {
        return Stream.of(
            new Object[] { "Created", TestUtil.createDate(1, 1, 2015), null },
            new Object[] { "Updated", TestUtil.createDate(2, 2, 2016), null }
        );
    }

    @ParameterizedTest
    @MethodSource("getValuesPopulationByEntity")
    void populateWithEntity(String valueName, Object input, Object defaultValue) throws Exception {
        Method accessor = null;
        Method mutator = null;

        try {
            accessor = CandlepinDTO.class.getDeclaredMethod("get" + valueName);
        }
        catch (NoSuchMethodException e) {
            accessor = CandlepinDTO.class.getDeclaredMethod("is" + valueName);
        }

        try {
            mutator = AbstractHibernateObject.class.getDeclaredMethod("set" + valueName, input.getClass());
        }
        catch (NoSuchMethodException e) {
            if (Collection.class.isAssignableFrom(input.getClass())) {
                mutator = AbstractHibernateObject.class.getDeclaredMethod("set" + valueName,
                    Collection.class);
            }
            else if (Boolean.class.isAssignableFrom(input.getClass())) {
                mutator = AbstractHibernateObject.class.getDeclaredMethod("set" + valueName, boolean.class);
            }
            else {
                throw e;
            }
        }

        CandlepinDTO base = new CandlepinDTOImpl();
        AbstractHibernateObject source = new HibernateObjectImpl();

        mutator.invoke(source, input);
        base.populate(source);

        // Verify only the specified field was set
        for (Method method : CandlepinDTO.class.getDeclaredMethods()) {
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
