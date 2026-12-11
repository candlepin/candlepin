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
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.candlepin.util.Util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;


/**
 * ProductTest
 */
class ProductTest {

    protected static Content buildContent(String id, String name, String type, String label, String vendor) {
        return new Content(id)
            .setName(name)
            .setType(type)
            .setLabel(label)
            .setVendor(vendor);
    }

    protected static Stream<Object[]> getValuesForEqualityAndReplication() {
        Map<String, String> attributes1 = new HashMap<>();
        attributes1.put("a1", "v1");
        attributes1.put("a2", "v2");
        attributes1.put("a3", "v3");

        Map<String, String> attributes2 = new HashMap<>();
        attributes2.put("a4", "v4");
        attributes2.put("a5", "v5");
        attributes2.put("a6", "v6");

        Content[] content = new Content[] {
            buildContent("c1", "content-1", "test_type", "test_label-1", "test_vendor-1"),
            buildContent("c2", "content-2", "test_type", "test_label-2", "test_vendor-2"),
            buildContent("c3", "content-3", "test_type", "test_label-3", "test_vendor-3"),
            buildContent("c4", "content-4", "test_type", "test_label-4", "test_vendor-4"),
            buildContent("c5", "content-5", "test_type", "test_label-5", "test_vendor-5"),
            buildContent("c6", "content-6", "test_type", "test_label-6", "test_vendor-6")
        };

        for (Content cobj : content) {
            cobj.setUuid(cobj.getId() + "_uuid");
        }

        Collection<ProductContent> productContent1 = Arrays.asList(
            new ProductContent(content[0], true),
            new ProductContent(content[1], false),
            new ProductContent(content[2], true)
        );

        Collection<ProductContent> productContent2 = Arrays.asList(
            new ProductContent(content[3], true),
            new ProductContent(content[4], false),
            new ProductContent(content[5], true)
        );

        Set<Branding> brandings1 = Set.of(
            new Branding("eng_prod_id_1", "eng_prod_name_1", "OS"),
            new Branding("eng_prod_id_2", "eng_prod_name_2", "OS"),
            new Branding("eng_prod_id_3", "eng_prod_name_3", "OS"));

        Set<Branding> brandings2 = Set.of(
            new Branding("eng_prod_id_4", "eng_prod_name_4", "OS"),
            new Branding("eng_prod_id_5", "eng_prod_name_5", "OS"),
            new Branding("eng_prod_id_6", "eng_prod_name_6", "OS"));

        Set<Product> provProducts1 = Set.of(
            new Product("prov_prod-1", "prov_prod-1", "var1", "ver1", "arch1", "type1").setUuid("pp_uuid-1"),
            new Product("prov_prod-2", "prov_prod-2", "var2", "ver2", "arch2", "type2").setUuid("pp_uuid-2"),
            new Product("prov_prod-3", "prov_prod-3", "var3", "ver3", "arch3", "type3"));

        Set<Product> provProducts2 = Set.of(
            new Product("prov_prod-4", "prov_prod-4", "var4", "ver4", "arch4", "type4").setUuid("pp_uuid-4"),
            new Product("prov_prod-5", "prov_prod-5", "var5", "ver5", "arch5", "type5").setUuid("pp_uuid-5"),
            new Product("prov_prod-6", "prov_prod-6", "var6", "ver6", "arch6", "type6"));

        Product derivedProd1 = new Product()
            .setUuid("dp_uuid-1")
            .setId("derived_product-1")
            .setName("derived product 1");

        Product derivedProd2 = new Product()
            .setUuid("dp_uuid-2")
            .setId("derived_product-2")
            .setName("derived product 2");

        Product derivedProd3 = new Product()
            .setId("derived_product-3")
            .setName("derived product 3");

        return Stream.of(
            new Object[] { "Id", "test_value", "alt_value" },
            new Object[] { "Name", "test_value", "alt_value" },
            new Object[] { "Multiplier", 1234L, 4567L },
            new Object[] { "Attributes", attributes1, attributes2 },
            new Object[] { "ProductContent", productContent1, productContent2 },
            new Object[] { "DependentProductIds", Arrays.asList("1", "2", "3"), Arrays.asList("4", "5") },
            new Object[] { "Branding", brandings1, brandings2 },
            new Object[] { "DerivedProduct", derivedProd1, derivedProd2, derivedProd3 },
            new Object[] { "ProvidedProducts", provProducts1, provProducts2 }
        );
    }

    protected Method[] getAccessorAndMutator(String methodSuffix, Class mutatorInputClass)
        throws Exception {

        Method accessor = null;
        Method mutator = null;

        try {
            accessor = Product.class.getDeclaredMethod("get" + methodSuffix);
        }
        catch (NoSuchMethodException e) {
            accessor = Product.class.getDeclaredMethod("is" + methodSuffix);
        }

        try {
            mutator = Product.class.getDeclaredMethod("set" + methodSuffix, mutatorInputClass);
        }
        catch (NoSuchMethodException e) {
            if (Collection.class.isAssignableFrom(mutatorInputClass)) {
                mutator = Product.class.getDeclaredMethod("set" + methodSuffix, Collection.class);
            }
            else if (Map.class.isAssignableFrom(mutatorInputClass)) {
                mutator = Product.class.getDeclaredMethod("set" + methodSuffix, Map.class);
            }
            else if (Boolean.class.isAssignableFrom(mutatorInputClass)) {
                mutator = Product.class.getDeclaredMethod("set" + methodSuffix, boolean.class);
            }
            else {
                throw e;
            }
        }

        return new Method[] { accessor, mutator };
    }

    @Test
    void baseEquality() {
        Product lhs = new Product();
        Product rhs = new Product();

        assertThat(lhs).isNotEqualTo(null);
        assertThat(lhs).isEqualTo(lhs);
        assertThat(rhs).isEqualTo(rhs);
        assertThat(rhs).isEqualTo(lhs);
        assertThat(lhs).isEqualTo(rhs);
    }

    @ParameterizedTest(name = "{displayName} {index}: {0} => {1}, {2}")
    @MethodSource("getValuesForEqualityAndReplication")
    void equality(String valueName, Object value1, Object value2) throws Exception {
        Method[] methods = this.getAccessorAndMutator(valueName, value1.getClass());
        Method accessor = methods[0];
        Method mutator = methods[1];

        Product lhs = new Product();
        Product rhs = new Product();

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

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @MethodSource("getValuesForEqualityAndReplication")
    void testClone(String valueName, Object value1, Object value2) throws Exception {
        Method[] methods = this.getAccessorAndMutator(valueName, value1.getClass());
        Method accessor = methods[0];
        Method mutator = methods[1];

        Product base = new Product();

        mutator.invoke(base, value1);

        Product clone = (Product) base.clone();

        if (value1 instanceof Collection) {
            assertThat(Util.collectionsAreEqual(
                (Collection) accessor.invoke(base), (Collection) accessor.invoke(clone)
            )).isTrue();
        }
        else {
            assertThat(accessor.invoke(clone)).isEqualTo(accessor.invoke(base));
        }

        assertThat(clone).isEqualTo(base);
        assertThat(clone).hasSameHashCodeAs(base);
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @ValueSource(strings = { "1", "3", "5" })
    void setDerivedProductChecksForCyclesOnDerivedProducts(int depth) {
        Product parent = new Product();

        Product chain = new Product();
        Product tail = chain;

        for (int cd = 1; cd < depth; ++cd) {
            Product next = new Product();
            tail.setDerivedProduct(next);
            tail = next;
        }

        tail.setDerivedProduct(parent);

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> parent.setDerivedProduct(chain));
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @ValueSource(strings = { "1", "3", "5" })
    void setDerivedProductChecksForCyclesOnProvidedProducts(int depth) {
        Product parent = new Product();

        Product chain = new Product();
        Product tail = chain;

        for (int cd = 1; cd < depth; ++cd) {
            Product next = new Product();
            tail.addProvidedProduct(next);

            // Add some noise on each level
            for (int i = 0; i < 2; ++i) {
                tail.addProvidedProduct(new Product());
            }

            tail = next;
        }

        tail.addProvidedProduct(parent);

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> parent.setDerivedProduct(chain));
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @ValueSource(strings = { "1", "3", "5" })
    void addProvidedProductChecksForCyclesOnDerivedProducts(int depth) {
        Product parent = new Product();

        Product chain = new Product();
        Product tail = chain;

        for (int cd = 1; cd < depth; ++cd) {
            Product next = new Product();
            tail.setDerivedProduct(next);
            tail = next;
        }

        tail.setDerivedProduct(parent);

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> parent.addProvidedProduct(chain));
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @ValueSource(strings = { "1", "3", "5" })
    void addProvidedProductChecksForCyclesOnProvidedProducts(int depth) {
        Product parent = new Product();

        Product chain = new Product();
        Product tail = chain;

        for (int cd = 1; cd < depth; ++cd) {
            Product next = new Product();
            tail.addProvidedProduct(next);

            // Add some noise on each level
            for (int i = 0; i < 2; ++i) {
                tail.addProvidedProduct(new Product());
            }

            tail = next;
        }

        tail.addProvidedProduct(parent);

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> parent.addProvidedProduct(chain));
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @ValueSource(strings = { "1", "3", "5" })
    void setProvidedProductsChecksForCyclesOnDerivedProducts(int depth) {
        Product parent = new Product();

        Product chain = new Product();
        Product tail = chain;

        for (int cd = 1; cd < depth; ++cd) {
            Product next = new Product();
            tail.setDerivedProduct(next);
            tail = next;
        }

        tail.setDerivedProduct(parent);

        List<Product> children = List.of(new Product(), new Product(), chain);
        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> parent.setProvidedProducts(children));
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @ValueSource(strings = { "1", "3", "5" })
    void setProvidedProductsChecksForCyclesOnProvidedProducts(int depth) {
        Product parent = new Product();

        Product chain = new Product();
        Product tail = chain;

        for (int cd = 1; cd < depth; ++cd) {
            Product next = new Product();
            tail.addProvidedProduct(next);

            // Add some noise on each level
            for (int i = 0; i < 2; ++i) {
                tail.addProvidedProduct(new Product());
            }

            tail = next;
        }

        tail.addProvidedProduct(parent);

        List<Product> children = List.of(new Product(), new Product(), chain);
        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> parent.setProvidedProducts(children));
    }

    @Test
    void setProvidedProductsFiltersNullElements() {
        Product product = new Product();
        Product child1 = new Product().setId("child1");
        Product child2 = new Product().setId("child2");

        List<Product> children = new ArrayList<>();
        children.add(child1);
        children.add(null);
        children.add(child2);

        Product output = product.setProvidedProducts(children);
        assertThat(product).isSameAs(output);

        Collection<Product> providedProducts = product.getProvidedProducts();
        assertThat(providedProducts).isNotNull();
        assertThat(providedProducts).hasSize(2);

        assertThat(providedProducts).contains(child1);
        assertThat(providedProducts).contains(child2);
        assertThat(providedProducts).doesNotContain(null);
    }

}
