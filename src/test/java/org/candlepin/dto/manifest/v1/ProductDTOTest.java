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
package org.candlepin.dto.manifest.v1;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.candlepin.dto.AbstractDTOTest;
import org.candlepin.util.Util;

import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.Map;
import java.util.Set;


/**
 * Test suite for the ProductDTO (manifest import/export) class
 */
public class ProductDTOTest extends AbstractDTOTest<ProductDTO> {

    protected ContentDTOTest contentDTOTest = new ContentDTOTest();

    protected Map<String, Object> values;

    public ProductDTOTest() {
        super(ProductDTO.class);

        Collection<ProductDTO.ProductContentDTO> productContent = new LinkedList<>();

        for (int i = 0; i < 5; ++i) {
            ContentDTO content = this.contentDTOTest.getPopulatedDTOInstance();
            content.setId(content.getId() + "-" + i);

            productContent.add(new ProductDTO.ProductContentDTO(content, i % 2 != 0));
        }

        Map<String, String> attributes = new HashMap<>();

        for (int i = 0; i < 5; ++i) {
            attributes.put("attrib-" + i, "value-" + i);
        }

        Collection<String> dependentProductIds = new LinkedList<>();

        for (int i = 0; i < 5; ++i) {
            dependentProductIds.add("dependentProdId" + i);
        }

        Collection<BrandingDTO> brandings = new HashSet<>();
        for (int i = 0; i < 5; ++i) {
            BrandingDTO branding = new BrandingDTO();
            branding.setProductId("prod_id_" + i);
            branding.setType("OS");
            branding.setName("Brand Name" + i);
            brandings.add(branding);
        }

        Set<ProductDTO> providedProd = Util.asSet(
            new ProductDTO().setId("pp1").setName("providedProduct1"),
            new ProductDTO().setId("pp2").setName("providedProduct2"),
            new ProductDTO().setId("pp3").setName("providedProduct3")
        );

        ProductDTO derivedProduct = new ProductDTO()
            .setId("derived_product")
            .setName("derived_product");

        this.values = new HashMap<>();
        this.values.put("Id", "test_value");
        this.values.put("Uuid", "test_value");
        this.values.put("Multiplier", 3L);
        this.values.put("Name", "test_value");
        this.values.put("Locked", Boolean.TRUE);
        this.values.put("ProductContent", productContent);
        this.values.put("Attributes", attributes);
        this.values.put("DependentProductIds", dependentProductIds);
        this.values.put("Branding", brandings);
        this.values.put("Created", new Date());
        this.values.put("Updated", new Date());
        this.values.put("ProvidedProducts", providedProd);
        this.values.put("DerivedProduct", derivedProduct);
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
        ProductDTO dto = new ProductDTO();
        assertThat(dto.hasAttribute("attrib")).isFalse();
    }

    @Test
    void hasAttributeWithPresentAttribute() {
        ProductDTO dto = new ProductDTO();
        dto.setAttribute("attrib", "value");

        assertThat(dto.hasAttribute("attrib")).isTrue();
    }

    @Test
    void attributeCRUDOps() {
        ProductDTO dto = new ProductDTO();
        String attrib = "test-attrib";

        assertThat(dto.hasAttribute(attrib)).isFalse();
        String value = dto.getAttributeValue(attrib);
        assertThat(value).isNull();

        dto.setAttribute(attrib, "val");

        assertThat(dto.hasAttribute(attrib)).isTrue();
        value = dto.getAttributeValue(attrib);
        assertThat(value).isEqualTo("val");

        dto.setAttribute(attrib, null);

        assertThat(dto.hasAttribute(attrib)).isTrue();
        value = dto.getAttributeValue(attrib);
        assertThat(value).isNull();

        dto.removeAttribute(attrib);

        assertThat(dto.hasAttribute(attrib)).isFalse();
        value = dto.getAttributeValue(attrib);
        assertThat(value).isNull();
    }

    @Test
    void getAttributeWithNullAttribute() {
        ProductDTO dto = new ProductDTO();
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> dto.getAttributeValue(null));
    }

    @Test
    void setAttributeWithNullAttribute() {
        ProductDTO dto = new ProductDTO();
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> dto.setAttribute(null, "value"));
    }

    @Test
    void hasAttributeWithNullAttribute() {
        ProductDTO dto = new ProductDTO();
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> dto.hasAttribute(null));
    }

    @Test
    void removeAttributeWithNullAttribute() {
        ProductDTO dto = new ProductDTO();
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> dto.removeAttribute(null));
    }

    @Test
    void addBrandingWithAbsentBranding() {
        ProductDTO dto = new ProductDTO();

        BrandingDTO branding = new BrandingDTO();
        branding.setProductId("test-branding-product-id-1");
        branding.setName("test-branding-name-1");
        branding.setType("test-branding-type-1");
        assertThat(dto.addBranding(branding)).isTrue();
    }

    @Test
    void addBrandingWithPresentBranding() {
        ProductDTO dto = new ProductDTO();

        BrandingDTO branding = new BrandingDTO();
        branding.setProductId("test-branding-product-id-2");
        branding.setName("test-branding-name-2");
        branding.setType("test-branding-type-2");
        assertThat(dto.addBranding(branding)).isTrue();

        BrandingDTO branding2 = new BrandingDTO();
        branding2.setProductId("test-branding-product-id-2");
        branding2.setName("test-branding-name-2");
        branding2.setType("test-branding-type-2");
        assertThat(dto.addBranding(branding2)).isFalse();
    }

    @Test
    void addBrandingWithNullInput() {
        ProductDTO dto = new ProductDTO();
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> dto.addBranding(null));
    }

    @Test
    void addBrandingWithEmptyProductId() {
        ProductDTO dto = new ProductDTO();

        BrandingDTO branding = new BrandingDTO();
        branding.setProductId("");
        branding.setName("test-branding-name-3");
        branding.setType("test-branding-type-3");
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> dto.addBranding(branding));
    }

    @Test
    void addBrandingWithEmptyName() {
        ProductDTO dto = new ProductDTO();

        BrandingDTO branding = new BrandingDTO();
        branding.setProductId("test-branding-product-id-4");
        branding.setName("");
        branding.setType("test-branding-type-4");
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> dto.addBranding(branding));
    }

    @Test
    void addBrandingWithEmptyType() {
        ProductDTO dto = new ProductDTO();

        BrandingDTO branding = new BrandingDTO();
        branding.setProductId("test-branding-product-id-5");
        branding.setName("test-branding-name-5");
        branding.setType("");
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> dto.addBranding(branding));
    }
}
