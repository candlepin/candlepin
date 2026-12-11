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
package org.candlepin.paging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;


class ReflectionFieldComparatorFactoryTest {

    private <T> ReflectionFieldComparatorFactory<T> buildFactory(Class<T> type, String defaultFieldName) {
        return new ReflectionFieldComparatorFactory<>(type, defaultFieldName);
    }

    private <T> ReflectionFieldComparatorFactory<T> buildFactory(Class<T> type) {
        return this.buildFactory(type, null);
    }

    @Test
    void factoryRequiresTypeAtBuildTime() {
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> new ReflectionFieldComparatorFactory<>(null, "default field name"));
    }

    @Test
    void factoryPermitsNullDefaultFieldName() {
        assertDoesNotThrow(() -> new ReflectionFieldComparatorFactory<>(Object.class, null));
    }

    @ParameterizedTest
    @ValueSource(strings = { "myField", "MyField" })
    void methodFoundWithGetPrefix(String fieldName) {
        Object obj = new Object() {
            public String getMyField() {
                return "some value";
            }
        };

        ReflectionFieldComparatorFactory<?> factory = this.buildFactory(obj.getClass());
        assertThat(factory.getComparator(fieldName)).isNotNull();
    }

    @ParameterizedTest
    @ValueSource(strings = { "isPresent", "IsPresent" })
    void methodFoundWithIsPrefix(String fieldName) {
        Object obj = new Object() {
            public Boolean getIsPresent() {
                return true;
            }
        };

        ReflectionFieldComparatorFactory<?> factory = this.buildFactory(obj.getClass());
        assertThat(factory.getComparator(fieldName)).isNotNull();
    }

    @ParameterizedTest
    @ValueSource(strings = { "hasMoreFields", "HasMoreFields" })
    void methodFoundWithHasPrefix(String fieldName) {
        Object obj = new Object() {
            public Boolean getHasMoreFields() {
                return false;
            }
        };

        ReflectionFieldComparatorFactory<?> factory = this.buildFactory(obj.getClass());
        assertThat(factory.getComparator(fieldName)).isNotNull();
    }

    @ParameterizedTest
    @ValueSource(strings = { "a", "A" })
    void methodNameMayBeReallyShort(String fieldName) {
        Object obj = new Object() {
            public String getA() {
                return "A";
            }
        };

        ReflectionFieldComparatorFactory<?> factory = this.buildFactory(obj.getClass());
        assertThat(factory.getComparator(fieldName)).isNotNull();
    }

    @Test
    void methodMustNotRequireParameters() {
        Object obj = new Object() {
            public Boolean hasMethodWithParams(String p1) {
                return true;
            }
        };

        ReflectionFieldComparatorFactory<?> factory = this.buildFactory(obj.getClass());
        assertThat(factory.getComparator("MethodWithParams")).isNull();
    }

    @Test
    void methodMustReturnAValue() {
        Object obj = new Object() {
            public void hasVoidMethod() {
                // empty
            }
        };

        ReflectionFieldComparatorFactory<?> factory = this.buildFactory(obj.getClass());
        assertThat(factory.getComparator("VoidMethod")).isNull();
    }

    @Test
    void methodMustReturnComparableValue() {
        Object obj = new Object() {
            public Object getNonConformingValue() {
                return true;
            }
        };

        ReflectionFieldComparatorFactory<?> factory = this.buildFactory(obj.getClass());
        assertThat(factory.getComparator("NonConformingValue")).isNull();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = { "", " ", "   " })
    void factoryIgnoresDefaultForStandardLookup(String emptyFieldName) {
        Object obj = new Object() {
            public String getFieldTwo() {
                return "field two";
            }
        };

        ReflectionFieldComparatorFactory<?> factory = this.buildFactory(obj.getClass(), "FieldTwo");
        assertThat(factory.getComparator(emptyFieldName)).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = { "myField", "MyField" })
    void defaultMethodFoundWithGetPrefix(String fieldName) {
        Object obj = new Object() {
            public String getMyField() {
                return "some value";
            }
        };

        ReflectionFieldComparatorFactory<?> factory = this.buildFactory(obj.getClass(), fieldName);
        assertThat(factory.getDefaultComparator()).isNotNull();
    }

    @ParameterizedTest
    @ValueSource(strings = { "isPresent", "IsPresent" })
    void defaultMethodFoundWithIsPrefix(String fieldName) {
        Object obj = new Object() {
            public Boolean getIsPresent() {
                return true;
            }
        };

        ReflectionFieldComparatorFactory<?> factory = this.buildFactory(obj.getClass(), fieldName);
        assertThat(factory.getDefaultComparator()).isNotNull();
    }

    @ParameterizedTest
    @ValueSource(strings = { "hasMoreFields", "HasMoreFields" })
    void defaultMethodFoundWithHasPrefix(String fieldName) {
        Object obj = new Object() {
            public Boolean getHasMoreFields() {
                return false;
            }
        };

        ReflectionFieldComparatorFactory<?> factory = this.buildFactory(obj.getClass(), fieldName);
        assertThat(factory.getDefaultComparator()).isNotNull();
    }

    @ParameterizedTest
    @ValueSource(strings = { "a", "A" })
    void defaultMethodNameMayBeReallyShort(String fieldName) {
        Object obj = new Object() {
            public String getA() {
                return "A";
            }
        };

        ReflectionFieldComparatorFactory<?> factory = this.buildFactory(obj.getClass(), fieldName);
        assertThat(factory.getDefaultComparator()).isNotNull();
    }

    @Test
    void defaultMethodMustNotRequireParameters() {
        Object obj = new Object() {
            public Boolean hasMethodWithParams(String p1) {
                return true;
            }
        };

        ReflectionFieldComparatorFactory<?> factory = this.buildFactory(obj.getClass(), "MethodWithParams");
        assertThat(factory.getDefaultComparator()).isNull();
    }

    @Test
    void defaultMethodMustReturnAValue() {
        Object obj = new Object() {
            public void hasVoidMethod() {
                // empty
            }
        };

        ReflectionFieldComparatorFactory<?> factory = this.buildFactory(obj.getClass(), "VoidMethod");
        assertThat(factory.getDefaultComparator()).isNull();
    }

    @Test
    void defaultMethodMustReturnComparableValue() {
        Object obj = new Object() {
            public Object getNonConformingValue() {
                return true;
            }
        };

        ReflectionFieldComparatorFactory<?> factory = this.buildFactory(obj.getClass(), "NonConformingValue");
        assertThat(factory.getDefaultComparator()).isNull();
    }

}
