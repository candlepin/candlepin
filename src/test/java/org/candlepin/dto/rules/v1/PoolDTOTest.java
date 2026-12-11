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
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.candlepin.dto.AbstractDTOTest;

import org.junit.jupiter.api.Test;

import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Test suite for the PoolDTO (Rules) class
 */
public class PoolDTOTest extends AbstractDTOTest<PoolDTO> {

    protected Map<String, Object> values;

    public PoolDTOTest() {
        super(PoolDTO.class);

        PoolDTO.ProvidedProductDTO providedProd =
            new PoolDTO.ProvidedProductDTO("provided-product-id", "provided-product-name");

        PoolDTO.ProvidedProductDTO derivedProvidedProd =
            new PoolDTO.ProvidedProductDTO("derived-provided-product-id", "derived-provided-product-name");

        this.values = new HashMap<>();
        this.values.put("Id", "test-id");
        this.values.put("Quantity", 1L);
        this.values.put("StartDate", new Date());
        this.values.put("EndDate", new Date());

        Map<String, String> attributes = new HashMap<>();
        attributes.put("attribute-key-1", "attribute-value-1");
        attributes.put("attribute-key-2", "attribute-value-2");
        this.values.put("Attributes", attributes);

        this.values.put("RestrictedToUsername", "restricted-to-username-value");
        this.values.put("Consumed", 5L);

        this.values.put("ProductId", "product-id-1");

        Map<String, String> productAttributes = new HashMap<>();
        productAttributes.put("prod-attribute-key-1", "prod-attribute-value-1");
        productAttributes.put("prod-attribute-key-2", "prod-attribute-value-2");
        this.values.put("ProductAttributes", productAttributes);

        this.values.put("DerivedProductId", "derived-prod-id-1");

        Set<PoolDTO.ProvidedProductDTO> providedProducts = new HashSet<>();
        providedProducts.add(providedProd);
        this.values.put("ProvidedProducts", providedProducts);

        Set<PoolDTO.ProvidedProductDTO> derivedProvidedProducts = new HashSet<>();
        derivedProvidedProducts.add(derivedProvidedProd);
        this.values.put("DerivedProvidedProducts", derivedProvidedProducts);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected Object getInputValueForMutator(String field) {
        return this.values.get(field);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected Object getOutputValueForAccessor(String field, Object input) {
        // Nothing to do here
        return input;
    }

    @Test
    void hasAttributeWithAbsentAttribute() {
        PoolDTO dto = new PoolDTO();
        assertThat(dto.hasAttribute("attribute-key-1")).isFalse();
    }

    @Test
    void hasAttributeWithPresentAttribute() {
        PoolDTO dto = new PoolDTO();
        Map<String, String> attributes = new HashMap<>();
        attributes.put("attribute-key-2", "attribute-value-2");
        dto.setAttributes(attributes);

        assertThat(dto.hasAttribute("attribute-key-2")).isTrue();
    }

    @Test
    void hasAttributeWithNullInput() {
        PoolDTO dto = new PoolDTO();
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> dto.hasAttribute(null));
    }

    @Test
    void removeAttributeWithAbsentAttribute() {
        PoolDTO dto = new PoolDTO();

        assertThat(dto.removeAttribute("attribute-key-3")).isFalse();

        dto.setAttributes(new HashMap<>());

        assertThat(dto.removeAttribute("attribute-key-3")).isFalse();
    }

    @Test
    void removeAttributeWithPresentAttribute() {
        PoolDTO dto = new PoolDTO();

        Map<String, String> attributes = new HashMap<>();
        attributes.put("attribute-key-4", "attribute-value-4");
        dto.setAttributes(attributes);

        assertThat(dto.removeAttribute("attribute-key-4")).isTrue();
    }

    @Test
    void removeAttributeWithNullInput() {
        PoolDTO dto = new PoolDTO();
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> dto.removeAttribute(null));
    }

    @Test
    void hasProductAttributeWithAbsentProductAttribute() {
        PoolDTO dto = new PoolDTO();
        assertThat(dto.hasProductAttribute("prod-attribute-key-1")).isFalse();
    }

    @Test
    void hasProductAttributeWithPresentProductAttribute() {
        PoolDTO dto = new PoolDTO();
        Map<String, String> productAttributes = new HashMap<>();
        productAttributes.put("prod-attribute-key-2", "prod-attribute-value-2");
        dto.setProductAttributes(productAttributes);

        assertThat(dto.hasProductAttribute("prod-attribute-key-2")).isTrue();
    }

    @Test
    void hasProductAttributeWithNullInput() {
        PoolDTO dto = new PoolDTO();
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> dto.hasAttribute(null));
    }

    @Test
    void addProvidedProductWithAbsentProvidedProduct() {
        PoolDTO dto = new PoolDTO();

        PoolDTO.ProvidedProductDTO product =
            new PoolDTO.ProvidedProductDTO("test-id-provided-product-1", "test-name-provided-product-1");
        assertThat(dto.addProvidedProduct(product)).isTrue();
    }

    @Test
    void addProvidedProductWithPresentProvidedProduct() {
        PoolDTO dto = new PoolDTO();

        PoolDTO.ProvidedProductDTO product =
            new PoolDTO.ProvidedProductDTO("test-id-provided-product-2", "test-name-provided-product-2");
        assertThat(dto.addProvidedProduct(product)).isTrue();

        PoolDTO.ProvidedProductDTO product2 =
            new PoolDTO.ProvidedProductDTO("test-id-provided-product-2", "test-name-provided-product-2");
        assertThat(dto.addProvidedProduct(product2)).isFalse();
    }

    @Test
    void addProvidedProductWithNullInput() {
        PoolDTO dto = new PoolDTO();
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> dto.addProvidedProduct(null));
    }

    @Test
    void providedProductCannotHaveEmptyId() {
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> new PoolDTO.ProvidedProductDTO("", "test-name-provided-product-3"));
    }

    @Test
    @SuppressWarnings("checkstyle:indentation")
    void addDerivedProvidedProductWithAbsentDerivedProvidedProduct() {
        PoolDTO dto = new PoolDTO();

        PoolDTO.ProvidedProductDTO product =
            new PoolDTO.ProvidedProductDTO(
                "test-id-derived-provided-product-1",
                "test-name-derived-provided-product-1");
        assertThat(dto.addDerivedProvidedProduct(product)).isTrue();
    }

    @Test
    @SuppressWarnings("checkstyle:indentation")
    void addDerivedProvidedProductWithPresentDerivedProvidedProduct() {
        PoolDTO dto = new PoolDTO();

        PoolDTO.ProvidedProductDTO product =
            new PoolDTO.ProvidedProductDTO(
                "test-id-derived-provided-product-2",
                "test-name-derived-provided-product-2");
        assertThat(dto.addDerivedProvidedProduct(product)).isTrue();

        PoolDTO.ProvidedProductDTO product2 =
            new PoolDTO.ProvidedProductDTO(
                "test-id-derived-provided-product-2",
                "test-name-derived-provided-product-2");
        assertThat(dto.addDerivedProvidedProduct(product2)).isFalse();
    }

    @Test
    void addDerivedProvidedProductWithNullInput() {
        PoolDTO dto = new PoolDTO();
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> dto.addDerivedProvidedProduct(null));
    }

}
