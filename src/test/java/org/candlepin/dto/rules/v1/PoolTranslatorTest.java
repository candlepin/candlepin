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
package org.candlepin.dto.rules.v1;


import static org.assertj.core.api.Assertions.assertThat;

import org.candlepin.dto.AbstractTranslatorTest;
import org.candlepin.dto.ModelTranslator;
import org.candlepin.model.Pool;
import org.candlepin.model.Product;

import java.util.Arrays;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;


/**
 * Test suite for the PoolTranslator (Rules) class.
 */
class PoolTranslatorTest extends AbstractTranslatorTest<Pool, PoolDTO, PoolTranslator> {

    protected PoolTranslator translator = new PoolTranslator();

    @Override
    protected void initModelTranslator(ModelTranslator modelTranslator) {
        modelTranslator.registerTranslator(this.translator, Pool.class, PoolDTO.class);
    }

    @Override
    protected PoolTranslator initObjectTranslator() {
        return this.translator;
    }

    private Product generateProduct(String prefix, int id) {
        return new Product()
            .setId(prefix + "-id-" + id)
            .setName(prefix + "-name-" + id)
            .setAttribute(prefix + "-attrib" + id + "-key", prefix + "-attrb" + id + "-value")
            .setAttribute(prefix + "-attrib" + id + "-key", prefix + "-attrb" + id + "-value")
            .setAttribute(prefix + "-attrib" + id + "-key", prefix + "-attrb" + id + "-value");
    }


    @Override
    protected Pool initSourceObject() {
        Pool source = new Pool();
        source.setId("pool-id");

        source.setQuantity(1L);
        source.setStartDate(new Date());
        source.setEndDate(new Date());

        Map<String, String> attributes = new HashMap<>();
        attributes.put(Pool.Attributes.SOURCE_POOL_ID, "true");
        source.setAttributes(attributes);

        source.setRestrictedToUsername("restricted-to-username-value");
        source.setConsumed(6L);

        Product mktProduct = this.generateProduct("mkt_product", 1);
        Product engProduct1 = this.generateProduct("eng_product", 1);
        Product engProduct2 = this.generateProduct("eng_product", 2);
        Product engProduct3 = this.generateProduct("eng_product", 3);

        Product derProduct = this.generateProduct("derived_product", 1);
        Product derEngProduct1 = this.generateProduct("derived_eng_prod", 1);
        Product derEngProduct2 = this.generateProduct("derived_eng_prod", 2);
        Product derEngProduct3 = this.generateProduct("derived_eng_prod", 3);

        mktProduct.setDerivedProduct(derProduct);
        mktProduct.setProvidedProducts(Arrays.asList(engProduct1, engProduct2, engProduct3));
        derProduct.setProvidedProducts(Arrays.asList(derEngProduct1, derEngProduct2, derEngProduct3));

        source.setProduct(mktProduct);

        return source;
    }

    @Override
    protected PoolDTO initDestinationObject() {
        return new PoolDTO();
    }

    @Override
    protected void verifyOutput(Pool source, PoolDTO dest, boolean childrenGenerated) {
        if (source != null) {
            assertThat(dest.getId()).isEqualTo(source.getId());
            assertThat(dest.getQuantity()).isEqualTo(source.getQuantity());
            assertThat(dest.getStartDate()).isEqualTo(source.getStartDate());
            assertThat(dest.getEndDate()).isEqualTo(source.getEndDate());
            assertThat(dest.getAttributes()).containsExactlyInAnyOrderEntriesOf(source.getAttributes());
            assertThat(dest.getRestrictedToUsername()).isEqualTo(source.getRestrictedToUsername());
            assertThat(dest.getConsumed()).isEqualTo(source.getConsumed());

            // Check data originating from the product
            Product srcProduct = source.getProduct();
            Product srcDerived = null;

            if (srcProduct != null) {
                assertThat(dest.getProductId()).isEqualTo(srcProduct.getId());
                assertThat(dest.getProductAttributes()).containsExactlyInAnyOrderEntriesOf(srcProduct.getAttributes());

                verifyProductCollection(srcProduct.getProvidedProducts(), dest.getProvidedProducts());

                srcDerived = srcProduct.getDerivedProduct();
            }
            else {
                assertThat(dest.getProductId()).isNull();
                assertThat(dest.getProductAttributes()).isNull();

                verifyProductCollection(null, dest.getProvidedProducts());
            }

            if (srcDerived != null) {
                assertThat(dest.getDerivedProductId()).isEqualTo(srcDerived.getId());

                verifyProductCollection(srcDerived.getProvidedProducts(), dest.getDerivedProvidedProducts());
            }
            else {
                assertThat(dest.getDerivedProductId()).isNull();

                verifyProductCollection(null, dest.getDerivedProvidedProducts());
            }
        }
        else {
            assertThat(dest).isNull();
        }
    }

    /**
     * Verifies that collections of products have been properly translated into collections of DTOs.
     *
     * @param source
     *  the source collection of untranslated products
     *
     * @param output
     *  the output collection of translated products
     */
    private static void verifyProductCollection(Collection<Product> source,
        Collection<PoolDTO.ProvidedProductDTO> output) {

        if (source != null) {
            Map<String, Product> srcProductMap = source.stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));

            Map<String, PoolDTO.ProvidedProductDTO> outProductMap = output.stream()
                .collect(Collectors.toMap(PoolDTO.ProvidedProductDTO::getProductId, Function.identity()));

            assertThat(outProductMap.keySet()).isEqualTo(srcProductMap.keySet());

            for (String id : srcProductMap.keySet()) {
                Product srcProduct = srcProductMap.get(id);
                PoolDTO.ProvidedProductDTO outProduct = outProductMap.get(id);

                assertThat(srcProduct).isNotNull();
                assertThat(outProduct).isNotNull();

                assertThat(outProduct.getProductId()).isEqualTo(srcProduct.getId());
                assertThat(outProduct.getProductName()).isEqualTo(srcProduct.getName());
            }
        }
        else {
            assertThat(output).isNull();
        }
    }
}
