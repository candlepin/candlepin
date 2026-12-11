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
package org.candlepin.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import org.candlepin.model.Branding;
import org.candlepin.model.Consumer;
import org.candlepin.model.Content;
import org.candlepin.model.Entitlement;
import org.candlepin.model.Owner;
import org.candlepin.model.Pool;
import org.candlepin.model.Product;
import org.candlepin.model.activationkeys.ActivationKey;
import org.candlepin.service.model.ProductInfo;
import org.candlepin.test.DatabaseTestFixture;
import org.candlepin.test.TestUtil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;


/**
 * ProductManagerTest
 */
class ProductManagerTest extends DatabaseTestFixture {

    private EntitlementCertificateService mockEntCertService;
    private ContentAccessManager mockContentAccessManager;
    private ProductManager productManager;

    @BeforeEach
    void setup() {
        this.mockEntCertService = mock(EntitlementCertificateService.class);
        this.mockContentAccessManager = mock(ContentAccessManager.class);

        this.productManager = new ProductManager(this.mockContentAccessManager, this.mockEntCertService,
            this.productCurator, this.contentCurator, this.activationKeyCurator);
    }

    @Test
    void testCreateProduct() {
        Owner owner = this.createOwner("test-owner", "Test Owner");
        Date initialLastContentUpdate = owner.getLastContentUpdate();
        ProductInfo productInfo = TestUtil.createProductInfo("p1", "prod1");

        assertThat(this.productCurator.getProductById(owner.getKey(), productInfo.getId())).isNull();

        Product output = this.productManager.createProduct(owner, productInfo);

        assertThat(this.productCurator.getProductById(owner.getKey(), productInfo.getId())).isEqualTo(output);
        assertThat(owner.getLastContentUpdate()).isNotEqualTo(initialLastContentUpdate);
    }

    @Test
    void createProductThatAlreadyExists() {
        Owner owner = this.createOwner("test-owner", "Test Owner");

        ProductInfo productInfo = TestUtil.createProductInfo("p1", "prod1");
        Product output = this.productManager.createProduct(owner, productInfo);

        assertThat(output).isNotNull();
        assertThat(this.productCurator.getProductById(owner.getKey(), productInfo.getId())).isEqualTo(output);

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() ->
            this.productManager.createProduct(owner, productInfo));
    }

    @Test
    void createProductInOrgUsingLongKey() {
        Owner owner = this.createOwner("test_owner".repeat(25));
        ProductInfo productInfo = TestUtil.createProductInfo("p1", "prod1");

        assertThat(this.productCurator.getProductById(owner.getKey(), productInfo.getId())).isNull();

        Product output = this.productManager.createProduct(owner, productInfo);

        assertThat(this.productCurator.getProductById(owner.getKey(), productInfo.getId())).isEqualTo(output);
    }

    @Test
    void updateProductNoChange() {
        Owner owner = this.createOwner("test-owner", "Test Owner");
        Product product = TestUtil.createProduct("p1", "prod1")
            .setNamespace(owner.getKey());
        this.createProduct(product);

        Product clone = (Product) product.clone();
        clone.setUuid(null);

        Product output = this.productManager.updateProduct(owner, product, clone, true);

        assertThat(product.getUuid()).isEqualTo(output.getUuid());
        assertThat(product).isEqualTo(output);

        verifyNoInteractions(this.mockEntCertService);
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @ValueSource(strings = { "false", "true" })
    void updateProduct(boolean regenCerts) {
        Owner owner = this.createOwner("test-owner", "Test Owner");
        Date initialLastContentUpdate = owner.getLastContentUpdate();
        Product product = TestUtil.createProduct("p1", "prod1")
            .setNamespace(owner.getKey());
        this.createProduct(product);

        ProductInfo update = TestUtil.createProductInfo("p1", "new product name");

        Product output = this.productManager.updateProduct(owner, product, update, regenCerts);

        assertThat(update.getName()).isEqualTo(output.getName());
        assertThat(owner.getLastContentUpdate()).isNotEqualTo(initialLastContentUpdate);

        if (regenCerts) {
            verify(this.mockEntCertService, times(1))
                .regenerateCertificatesOf(eq(owner), eq(product.getId()), eq(true));
        }
        else {
            verifyNoInteractions(this.mockEntCertService);
        }
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @ValueSource(strings = { "false", "true" })
    void addContentToProductViaUpdate(boolean regenCerts) {
        Owner owner = this.createOwner("test-owner-1", "Test Owner 1");
        Product product = TestUtil.createProduct("p1", "prod1")
            .setNamespace(owner.getKey());
        Content content = this.createContent("c1", "content1")
            .setNamespace(owner.getKey());

        this.productCurator.create(product);
        this.contentCurator.create(content);

        Product update = (Product) product.clone();
        update.setUuid(null);

        update.addContent(content, true);

        assertThat(product.hasContent(content.getId())).isFalse();

        Product output = this.productManager.updateProduct(owner, product, update, regenCerts);

        assertThat(output.hasContent(content.getId())).isTrue();

        if (regenCerts) {
            verify(this.mockEntCertService, times(1))
                .regenerateCertificatesOf(eq(owner), eq(product.getId()), eq(true));
        }
        else {
            verifyNoInteractions(this.mockEntCertService);
        }
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @ValueSource(strings = { "false", "true" })
    void removeContentFromProductViaUpdate(boolean regenCerts) {
        Owner owner = this.createOwner("test-owner", "Test Owner");
        Content content = TestUtil.createContent("c1");
        Product product = TestUtil.createProduct("p1", "prod1")
            .setNamespace(owner.getKey());
        product.addContent(content, true);
        this.contentCurator.create(content);
        this.productCurator.create(product);

        Product clone = (Product) product.clone();
        clone.setUuid(null);
        clone.removeContent(content.getId());

        Product output = this.productManager.updateProduct(owner, product, clone, regenCerts);
        assertThat(output.hasContent(content.getId())).isFalse();

        if (regenCerts) {
            verify(this.mockEntCertService, times(1))
                .regenerateCertificatesOf(eq(owner), eq(product.getId()), eq(true));
        }
        else {
            verifyNoInteractions(this.mockEntCertService);
        }
    }

    @Test
    void updateProductThatDoesntExist() {
        Owner owner = this.createOwner("test-owner", "Test Owner");
        Product product = TestUtil.createProduct("p1", "new_name")
            .setNamespace(owner.getKey());
        ProductInfo updateInfo = TestUtil.createProductInfo("p1", "new_name");

        Throwable throwable = assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> this.productManager.updateProduct(owner, product, updateInfo, false)).actual();

        assertThat(throwable.getMessage())
            .isNotNull()
            .isEqualTo("product is not a managed entity");
    }

    @Test
    void removeProduct() {
        Owner owner = this.createOwner("test-owner-1", "Test Owner 1");
        Date initialLastContentUpdate = owner.getLastContentUpdate();

        Product product = TestUtil.createProduct("p1", "prod1")
            .setNamespace(owner.getKey());
        this.productCurator.create(product);

        assertThat(product.getUuid()).isNotNull();

        this.productManager.removeProduct(owner, product);

        assertThat(this.productCurator.get(product.getUuid())).isNull();
        assertThat(owner.getLastContentUpdate()).isNotEqualTo(initialLastContentUpdate);
    }

    @Test
    void removeProductWontRemoveDerivedProductWithSingleParent() {
        Owner owner = this.createOwner("test-owner", "Test Owner");
        Product product = TestUtil.createProduct("p1", "prod1")
            .setNamespace(owner.getKey());
        this.productCurator.create(product);

        Product parent = this.createProduct().setDerivedProduct(product);
        this.productCurator.merge(parent);

        Throwable throwable = assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> this.productManager.removeProduct(owner, product)).actual();

        assertThat(throwable.getMessage())
            .contains("Product is referenced by one or more parent products");

        // Verify the content was not removed
        assertThat(this.productCurator.get(product.getUuid())).isNotNull();
    }

    @Test
    void removeProductWontRemoveDerivedProductWithMultipleParents() {
        Owner owner = this.createOwner("test-owner", "Test Owner");
        Product product = TestUtil.createProduct("p1", "prod1")
            .setNamespace(owner.getKey());
        this.productCurator.create(product);

        Product parent1 = this.createProduct().setDerivedProduct(product);
        this.productCurator.merge(parent1);
        Product parent2 = this.createProduct().setDerivedProduct(product);
        this.productCurator.merge(parent2);

        Throwable throwable = assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> this.productManager.removeProduct(owner, product)).actual();

        assertThat(throwable.getMessage())
            .contains("Product is referenced by one or more parent products");

        // Verify the content was not removed
        assertThat(this.productCurator.get(product.getUuid())).isNotNull();
    }

    @Test
    void removeProductWontRemoveProvidedProductWithSingleParent() {
        Owner owner = this.createOwner("test-owner", "Test Owner");
        Product product = TestUtil.createProduct("p1", "prod1")
            .setNamespace(owner.getKey());
        this.productCurator.create(product);

        Product parent = this.createProduct();
        parent.addProvidedProduct(product);
        this.productCurator.merge(parent);

        Throwable throwable = assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> this.productManager.removeProduct(owner, product)).actual();

        assertThat(throwable.getMessage())
            .contains("Product is referenced by one or more parent products");

        // Verify the content was not removed
        assertThat(this.productCurator.get(product.getUuid())).isNotNull();
    }

    @Test
    void removeProductWontRemoveProvidedProductWithMultipleParents() {
        Owner owner = this.createOwner("test-owner", "Test Owner");
        Product product = TestUtil.createProduct("p1", "prod1")
            .setNamespace(owner.getKey());
        this.productCurator.create(product);

        Product parent1 = this.createProduct();
        parent1.addProvidedProduct(product);
        this.productCurator.merge(parent1);

        Product parent2 = this.createProduct();
        parent2.addProvidedProduct(product);
        this.productCurator.merge(parent2);

        Throwable throwable = assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> this.productManager.removeProduct(owner, product)).actual();

        assertThat(throwable.getMessage())
            .contains("Product is referenced by one or more parent products");

        // Verify the content was not removed
        assertThat(this.productCurator.get(product.getUuid())).isNotNull();
    }

    @Test
    void removeProductWontRemoveProductWithMultipleParents() {
        Owner owner = this.createOwner("test-owner", "Test Owner");
        Product product = TestUtil.createProduct("p1", "prod1")
            .setNamespace(owner.getKey());
        this.productCurator.create(product);

        Product parent1 = this.createProduct().setDerivedProduct(product);
        this.productCurator.merge(parent1);
        Product parent2 = this.createProduct().setDerivedProduct(product);
        this.productCurator.merge(parent2);

        Product parent3 = this.createProduct();
        parent3.addProvidedProduct(product);
        this.productCurator.merge(parent3);

        Product parent4 = this.createProduct();
        parent4.addProvidedProduct(product);
        this.productCurator.merge(parent4);

        Throwable throwable = assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> this.productManager.removeProduct(owner, product)).actual();

        assertThat(throwable.getMessage())
            .contains("Product is referenced by one or more parent products");

        // Verify the content was not removed
        assertThat(this.productCurator.get(product.getUuid())).isNotNull();
    }

    @Test
    void removeProductDoesntAffectUnrelatedProductEntitlements() {
        Owner owner = this.createOwner("test-owner-1", "Test Owner 1");
        Consumer consumer = this.createConsumer(owner);

        Product product = TestUtil.createProduct("p1", "prod1")
            .setNamespace(owner.getKey());
        this.productCurator.create(product);

        Product product2 = TestUtil.createProduct("p2", "prod2")
            .setNamespace(owner.getKey());
        this.productCurator.create(product2);

        long now = System.currentTimeMillis();
        Pool pool = this.createPool(owner, product2, 1L, new Date(now - 86400), new Date(now + 86400));
        Entitlement entitlement = this.createEntitlement(owner, consumer, pool);

        assertThat(product.getUuid()).isNotNull();

        this.productManager.removeProduct(owner, product);

        assertThat(this.productCurator.get(product.getUuid())).isNull();
        assertThat(this.productCurator.get(product2.getUuid())).isNotNull();
    }

    @Test
    void removeProductThatDoesntExist() {
        Owner owner = this.createOwner("test-owner", "Test Owner");
        Product product = TestUtil.createProduct("p1", "prod1")
            .setNamespace(owner.getKey());

        Throwable throwable = assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> this.productManager.removeProduct(owner, product)).actual();

        assertThat(throwable.getMessage())
            .isNotNull()
            .isEqualTo("product is not a managed entity");
    }

    @Test
    void removeProductWithSubscriptions() {
        long now = System.currentTimeMillis();

        Owner owner = this.createOwner("test-owner", "Test Owner");
        Product product = this.createProduct("p1", "prod1");
        Pool pool = this.createPool(owner, product, 1L, new Date(now - 86400), new Date(now + 86400));

        Throwable throwable = assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> this.productManager.removeProduct(owner, product)).actual();

        assertThat(throwable.getMessage())
            .contains("Product is referenced by one or more subscriptions");

        // Verify the product was not removed
        assertThat(this.productCurator.get(product.getUuid())).isNotNull();
    }

    @Test
    void removeProductRemovesActivationKeyReferences() {
        Owner owner = this.createOwner("test-owner", "Test Owner");

        Product product = TestUtil.createProduct("p1", "prod1")
            .setNamespace(owner.getKey());

        product = this.productCurator.create(product);

        ActivationKey actkey = new ActivationKey()
            .setOwner(owner)
            .setName("A Test Key");
        actkey.addProduct(product);

        actkey = this.activationKeyCurator.create(actkey);

        assertThat(actkey.getProductIds()).isEqualTo(Set.of(product.getId()));

        this.productManager.removeProduct(owner, product);

        this.activationKeyCurator.refresh(actkey);

        assertThat(actkey.getProductIds()).isEqualTo(Set.of());
    }

    @Test
    void createProductWithBranding() {
        Owner owner = this.createOwner("test-owner", "Test Owner");
        Product product = TestUtil.createProduct("p1", "prod1");
        product.addBranding(TestUtil.createBranding("eng_prod_id", "brand_name"));

        assertThat(this.productCurator.getProductById(owner.getKey(), "p1")).isNull();

        Product output = this.productManager.createProduct(owner, product);

        Product fetched = this.productCurator.getProductById(owner.getKey(), "p1");
        assertThat(fetched).isEqualTo(output);
        assertThat(fetched.getBranding()).hasSize(1);
    }

    @Test
    void updateProductWithBranding() {
        Owner owner = this.createOwner("test-owner", "Test Owner");
        Product product = TestUtil.createProduct("p1", "prod1");
        product.addBranding(TestUtil.createBranding("eng_prod_id", "brand_name"));

        Product output = this.productManager.createProduct(owner, product);

        assertThat(output.getBranding()).hasSize(1);

        Product clone = (Product) output.clone();
        clone.setUuid(null);
        clone.addBranding(TestUtil.createBranding("eng_prod_id2", "brand_name2"));

        output = this.productManager.updateProduct(owner, output, clone, false);
        assertThat(output.getBranding()).hasSize(2);
    }

    @Test
    void isChangedByDTOIsTrueWhenBrandingAdded() {
        Product product = TestUtil.createProduct("p1", "prod1");

        Product clone = (Product) product.clone();
        clone.setUuid(null);
        clone.setBranding(new HashSet<>());
        clone.addBranding(TestUtil.createBranding("prod_id", "Brand Name"));

        assertThat(ProductManager.isChangedBy(product, clone)).isTrue();
    }

    @Test
    void isChangedByDTOIsTrueWhenBrandingUpdated() {
        Branding branding = new Branding("prod_id", "Brand Name", "OS");

        Product product = TestUtil.createProduct("p1", "prod1");
        product.addBranding(branding);

        Product clone = (Product) product.clone();
        clone.setUuid(null);

        clone.removeBranding(branding);
        clone.addBranding(new Branding("prod_id", "Brand New Name", "OS"));

        assertThat(ProductManager.isChangedBy(product, clone)).isTrue();
    }

    @Test
    void isChangedByDTOIsTrueWhenBrandingRemoved() {
        Product product = TestUtil.createProduct("p1", "prod1");
        product.addBranding(new Branding("prod_id", "Brand Name", "OS"));

        Product clone = (Product) product.clone();
        clone.setUuid(null);
        clone.getBranding().clear();

        assertThat(ProductManager.isChangedBy(product, clone)).isTrue();
    }

    @Test
    void isChangedByDTOIsFalseWithoutAnyBranding() {
        Product product = TestUtil.createProduct("p1", "prod1");

        Product clone = (Product) product.clone();
        clone.setUuid(null);

        assertThat(ProductManager.isChangedBy(product, clone)).isFalse();
    }

    @Test
    void isChangedByDTOIsFalseWhenBrandingWasNotRemovedOrAdded() {
        Product product = TestUtil.createProduct("p1", "prod1");
        product.addBranding(new Branding("prod_id", "Brand Name", "OS"));

        Product clone = (Product) product.clone();
        clone.setUuid(null);

        assertThat(ProductManager.isChangedBy(product, clone)).isFalse();
    }

    @Test
    void isChangedByProductInfoIsTrueWhenBrandingAdded() {
        Product existingProduct = TestUtil.createProduct("p1", "prod1");
        Product newProduct = (Product) existingProduct.clone();

        newProduct.addBranding(new Branding("prod_id", "Brand Name", "OS"));

        assertThat(ProductManager.isChangedBy(existingProduct, newProduct)).isTrue();
    }

    @Test
    void isChangedByProductInfoIsTrueWhenBrandingUpdated() {
        Branding oldBranding = new Branding("prod_id", "Brand Name", "OS");

        Product existingProduct = TestUtil.createProduct("p1", "prod1");
        existingProduct.addBranding(oldBranding);

        Product newProduct = (Product) existingProduct.clone();

        newProduct.removeBranding(oldBranding);
        newProduct.addBranding(new Branding("prod_id", "Brand New Name", "OS"));

        assertThat(ProductManager.isChangedBy(existingProduct, newProduct)).isTrue();
    }

    @Test
    void isChangedByProductInfosTrueWhenBrandingRemoved() {
        Branding oldBranding = new Branding("prod_id", "Brand Name", "OS");

        Product existingProduct = TestUtil.createProduct("p1", "prod1");
        existingProduct.addBranding(oldBranding);

        Product newProduct = (Product) existingProduct.clone();
        newProduct.removeBranding(oldBranding);

        assertThat(ProductManager.isChangedBy(existingProduct, newProduct)).isTrue();
    }

    @Test
    void isChangedByProductInfoIsFalseWithEmptyBranding() {
        Product existingProduct = TestUtil.createProduct("p1", "prod1");

        Product newProduct = (Product) existingProduct.clone();

        assertThat(ProductManager.isChangedBy(existingProduct, newProduct)).isFalse();
    }

    @Test
    void isChangedByProductInfoIsFalseWithNullBranding() {
        Product existingProduct = TestUtil.createProduct("p1", "prod1");

        Product newProduct = (Product) existingProduct.clone();
        newProduct.setBranding(null);

        assertThat(ProductManager.isChangedBy(existingProduct, newProduct)).isFalse();
    }

    @Test
    void isChangedByProductInfoIsFalseWhenBrandingWasNotRemovedAddedOrUpdated() {
        Branding oldBranding = new Branding("prod_id", "Brand Name", "OS");

        Product existingProduct = TestUtil.createProduct("p1", "prod1");
        existingProduct.addBranding(oldBranding);

        Product newProduct = (Product) existingProduct.clone();

        assertThat(ProductManager.isChangedBy(existingProduct, newProduct)).isFalse();
    }

    @Test
    void createProductWithProvidedProduct() {
        Owner owner = this.createOwner("test-owner", "Test Owner");
        Product product = TestUtil.createProduct("p1", "prod1");
        Product prov1 = TestUtil.createProduct("prodID2", "OS");
        this.productManager.createProduct(owner, prov1);
        product.addProvidedProduct(prov1);

        assertThat(this.productCurator.getProductById(owner.getKey(), "p1")).isNull();

        Product output = this.productManager.createProduct(owner, product);

        assertThat(this.productCurator.getProductById(owner.getKey(), "p1")).isEqualTo(output);
        assertThat(this.productCurator.getProductById(owner.getKey(), "p1")
            .getProvidedProducts()).hasSize(1);
    }

    @Test
    void isChangedByTrueWhenProvidedProductsAdded() {
        Product product = TestUtil.createProduct("p1", "prod1");
        Product clone = (Product) product.clone();
        Product prov1 = TestUtil.createProduct("prodID2", "OS");
        clone.addProvidedProduct(prov1);

        assertThat(ProductManager.isChangedBy(product, clone)).isTrue();
    }

    @Test
    void isChangedByDTOIsTrueWhenProvidedProductRemoved() {
        Product product = TestUtil.createProduct("p1", "prod1");
        Product providedProduct = TestUtil.createProduct("providedProd", "pp");
        product.addProvidedProduct(providedProduct);
        Product clone = (Product) product.clone();
        clone.getProvidedProducts().clear();

        assertThat(ProductManager.isChangedBy(product, clone)).isTrue();
    }

    @Test
    void updateProductWithProvidedProduct() {
        Owner owner = this.createOwner("test-owner", "Test Owner");

        // Creating actual provided Products
        Product prov1 = TestUtil.createProduct("providedId1", "OS1")
            .setNamespace(owner.getKey());
        this.productManager.createProduct(owner, prov1);

        Product prov2 = TestUtil.createProduct("anotherProvidedProductID", "ProvName")
            .setNamespace(owner.getKey());
        this.productManager.createProduct(owner, prov2);

        Product product = TestUtil.createProduct("p1", "prod1");
        product.addProvidedProduct(prov1);

        product = this.productManager.createProduct(owner, product);

        assertThat(product.getProvidedProducts()).hasSize(1);

        Product clone = (Product) product.clone();
        clone.addProvidedProduct(prov2);

        product = this.productManager.updateProduct(owner, product, clone, false);

        assertThat(product.getProvidedProducts()).hasSize(2);
    }

    @Test
    void createProductFiltersNullValuedAttributes() {
        Owner owner = this.createOwner("test-owner", "Test Owner");
        ProductInfo pinfo = mock(ProductInfo.class);

        Map<String, String> attributes = new HashMap<>();
        attributes.put("attrib-1", "value 1");
        attributes.put("attrib-2", null);
        attributes.put("attrib-3", "value 3");

        doReturn(attributes).when(pinfo).getAttributes();
        doReturn("p1").when(pinfo).getId();
        doReturn("prod1").when(pinfo).getName();

        Product entity = this.productManager.createProduct(owner, pinfo);

        assertThat(entity).isNotNull();
        assertThat(entity.getAttributes()).isNotNull();

        for (Map.Entry<String, String> entry : attributes.entrySet()) {
            if (entry.getValue() != null) {
                assertThat(entity.hasAttribute(entry.getKey())).as("expected attribute is not present: " +
                    entry.getKey()).isTrue();

                assertThat(entity.getAttributeValue(entry.getKey())).isEqualTo(entry.getValue());
            }
            else {
                assertThat(entity.hasAttribute(entry.getKey())).as("unexpected attribute is present: " +
                    entry.getKey()).isFalse();
            }
        }
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @ValueSource(strings = { "false", "true" })
    void updateProductFiltersNullValuedAttributes(boolean regenCerts) {
        Owner owner = this.createOwner("test-owner", "Test Owner");
        Product base = TestUtil.createProduct("p1", "prod1")
            .setNamespace(owner.getKey())
            .setAttributes(Map.of("attrib-1", "original value"));

        this.createProduct(base);

        ProductInfo pinfo = mock(ProductInfo.class);

        Map<String, String> attributes = new HashMap<>();
        attributes.put("attrib-1", "value 1");
        attributes.put("attrib-2", null);
        attributes.put("attrib-3", "value 3");

        doReturn(attributes).when(pinfo).getAttributes();
        doReturn(base.getId()).when(pinfo).getId();
        doReturn(base.getName()).when(pinfo).getName();

        Product entity = this.productManager.updateProduct(owner, base, pinfo, regenCerts);

        assertThat(entity).isNotNull();
        assertThat(entity.getAttributes()).isNotNull();

        for (Map.Entry<String, String> entry : attributes.entrySet()) {
            if (entry.getValue() != null) {
                assertThat(entity.hasAttribute(entry.getKey())).as("expected attribute is not present: " +
                    entry.getKey()).isTrue();

                assertThat(entity.getAttributeValue(entry.getKey())).isEqualTo(entry.getValue());
            }
            else {
                assertThat(entity.hasAttribute(entry.getKey())).as("unexpected attribute is present: " +
                    entry.getKey()).isFalse();
            }
        }
    }

    @Test
    void getFullParentProductGraphWithNullOrEmptyProductAndContentUuids() {
        Set<String> actual = productManager.getFullParentProductGraph(null, null);

        assertThat(actual)
            .as("verify null product and content UUID collections")
            .isEmpty();

        actual = productManager.getFullParentProductGraph(List.of(), List.of());

        assertThat(actual)
            .as("verify empty product and content UUID collections")
            .isEmpty();
    }

    @Test
    void getFullParentProductGraphWithSKUProduct() {
        Product skuProduct1 = this.createProduct(TestUtil.randomString("sku-prod-1-"));
        this.createProduct(TestUtil.randomString("sku-prod-2-"));

        List<String> expected = List.of(skuProduct1.getUuid());

        Set<String> actual = this.productManager
            .getFullParentProductGraph(List.of(skuProduct1.getUuid()), null);

        assertThat(actual)
            .containsExactlyInAnyOrderElementsOf(expected);
    }

    @Test
    void getFullParentProductGraphWithDerivedProduct() {
        Product providedProd1 = createProduct(TestUtil.randomString("provided-prod-1-"));
        Product providedProd2 = createProduct(TestUtil.randomString("provided-prod-2-"));

        Product derivedProd = TestUtil.createProduct(TestUtil.randomString("derived-prod-1-"));
        derivedProd.addProvidedProduct(providedProd1);
        derivedProd.addProvidedProduct(providedProd2);
        derivedProd = this.createProduct(derivedProd);

        Product skuProduct = TestUtil.createProduct(TestUtil.randomString("sku-prod-2-"));
        skuProduct.setDerivedProduct(derivedProd);
        skuProduct = this.createProduct(skuProduct);

        List<String> expected = List.of(
            providedProd2.getUuid(),
            derivedProd.getUuid(),
            skuProduct.getUuid()
        );

        Set<String> actual = this.productManager
            .getFullParentProductGraph(List.of(providedProd2.getUuid()), null);

        assertThat(actual)
            .containsExactlyInAnyOrderElementsOf(expected);
    }

    @Test
    void getFullParentProductGraphWithSharedProvidedProduct() {
        Product providedProd = this.createProduct(TestUtil.randomString("provided-prod-1-"));

        Product skuProduct1 = TestUtil.createProduct(TestUtil.randomString("sku-prod-1-"));
        skuProduct1.addProvidedProduct(providedProd);
        skuProduct1 = this.createProduct(skuProduct1);

        Product skuProduct2 = TestUtil.createProduct(TestUtil.randomString("sku-prod-2-"));
        skuProduct2.addProvidedProduct(providedProd);
        skuProduct2 = this.createProduct(skuProduct2);

        // SKU product 1 and 2 share provided product providedProd1, so we should get both parent SKU products
        List<String> expected = List.of(
            providedProd.getUuid(),
            skuProduct1.getUuid(),
            skuProduct2.getUuid()
        );

        Set<String> actual = this.productManager
            .getFullParentProductGraph(List.of(providedProd.getUuid()), null);

        assertThat(actual)
            .containsExactlyInAnyOrderElementsOf(expected);
    }

    @Test
    void getFullParentProductGraphWithSharedDerivedProduct() {
        Product providedProd = this.createProduct(TestUtil.randomString("provided-prod-1-"));

        Product derivedProd1 = TestUtil.createProduct(TestUtil.randomString("derived-prod-1-"));
        derivedProd1.addProvidedProduct(providedProd);
        derivedProd1 = this.createProduct(derivedProd1);

        Product skuProduct1 = TestUtil.createProduct(TestUtil.randomString("sku-prod-1-"));
        skuProduct1.setDerivedProduct(derivedProd1);
        skuProduct1 = this.createProduct(skuProduct1);

        Product skuProduct2 = TestUtil.createProduct(TestUtil.randomString("sku-prod-2-"));
        skuProduct2.setDerivedProduct(derivedProd1);
        skuProduct2 = this.createProduct(skuProduct2);

        // SKU product 1 and 2 share derived product derivedProd1, so we should get both parent SKU products
        List<String> expected = List.of(
            providedProd.getUuid(),
            derivedProd1.getUuid(),
            skuProduct1.getUuid(),
            skuProduct2.getUuid()
        );

        Set<String> actual = this.productManager
            .getFullParentProductGraph(List.of(providedProd.getUuid()), null);

        assertThat(actual)
            .containsExactlyInAnyOrderElementsOf(expected);
    }

    @Test
    void getFullParentProductGraphWithDisjointGraphs() {
        Product providedProd1 = this.createProduct(TestUtil.randomString("provided-prod-1-"));
        Product providedProd2 = this.createProduct(TestUtil.randomString("provided-prod-2-"));

        Product skuProduct1 = TestUtil.createProduct(TestUtil.randomString("sku-prod-1-"));
        skuProduct1.addProvidedProduct(providedProd1);
        skuProduct1 = this.createProduct(skuProduct1);

        Product skuProduct2 = TestUtil.createProduct(TestUtil.randomString("sku-prod-2-"));
        skuProduct2.addProvidedProduct(providedProd2);
        skuProduct2 = this.createProduct(skuProduct2);

        // First make sure we only retrieve the graph for provided product 1

        Set<String> actual = this.productManager
            .getFullParentProductGraph(List.of(providedProd1.getUuid()), null);

        assertThat(actual)
            .containsExactlyInAnyOrderElementsOf(List.of(providedProd1.getUuid(), skuProduct1.getUuid()));

        // Now retrieve both graphs

        List<String> expected = List.of(
            providedProd1.getUuid(),
            providedProd2.getUuid(),
            skuProduct1.getUuid(),
            skuProduct2.getUuid()
        );

        actual = this.productManager
            .getFullParentProductGraph(List.of(providedProd1.getUuid(), providedProd2.getUuid()), null);

        assertThat(actual)
            .containsExactlyInAnyOrderElementsOf(expected);
    }

    @Test
    void getFullParentProductGraphDoesNotIncludeChildren() {
        Product providedProd1 = createProduct(TestUtil.randomString("provided-prod-1-"));
        Product providedProd2 = createProduct(TestUtil.randomString("provided-prod-2-"));

        Product derivedProd = TestUtil.createProduct(TestUtil.randomString("derived-prod-1-"));
        derivedProd.addProvidedProduct(providedProd1);
        derivedProd.addProvidedProduct(providedProd2);
        derivedProd = this.createProduct(derivedProd);

        Product skuProduct = TestUtil.createProduct(TestUtil.randomString("sku-prod-2-"));
        skuProduct.setDerivedProduct(derivedProd);
        skuProduct = this.createProduct(skuProduct);

        // We should not get provided product 1 or provided product 2 back because they are children to the
        // derived product
        List<String> expected = List.of(
            derivedProd.getUuid(),
            skuProduct.getUuid()
        );

        Set<String> actual = this.productManager
            .getFullParentProductGraph(List.of(derivedProd.getUuid()), null);

        assertThat(actual)
            .containsExactlyInAnyOrderElementsOf(expected);
    }

    @Test
    void getFullParentProductGraphWithNullOrEmptyContentUuids() {
        Product providedProd1 = this.createProduct(TestUtil.randomString("provided-prod-1-"));
        Product providedProd2 = this.createProduct(TestUtil.randomString("provided-prod-2-"));

        Product skuProduct1 = TestUtil.createProduct(TestUtil.randomString("sku-prod-1-"));
        skuProduct1.addProvidedProduct(providedProd1);
        skuProduct1 = this.createProduct(skuProduct1);

        Product skuProduct2 = TestUtil.createProduct(TestUtil.randomString("sku-prod-2-"));
        skuProduct2.addProvidedProduct(providedProd2);
        skuProduct2 = this.createProduct(skuProduct2);

        List<String> expected = List.of(
            providedProd1.getUuid(),
            skuProduct1.getUuid()
        );

        Set<String> actual = this.productManager
            .getFullParentProductGraph(List.of(providedProd1.getUuid()), null);

        assertThat(actual)
            .as("verify with null content UUIDs")
            .containsExactlyInAnyOrderElementsOf(expected);

        actual = this.productManager.getFullParentProductGraph(List.of(providedProd1.getUuid()), List.of());

        assertThat(actual)
            .as("verify with empty content UUIDs")
            .containsExactlyInAnyOrderElementsOf(expected);
    }

    @Test
    void getFullParentProductGraphWithOnlyContentUuids() {
        Content content1 = this.createContent();
        Content content2 = this.createContent();

        Product providedProd1 = TestUtil.createProduct(TestUtil.randomString("provided-prod-1-"));
        providedProd1.addContent(content1, true);
        providedProd1 = this.createProduct(providedProd1);

        Product providedProd2 = TestUtil.createProduct(TestUtil.randomString("provided-prod-2-"));
        providedProd2.addContent(content2, true);
        providedProd2 = this.createProduct(providedProd2);

        Product skuProduct1 = TestUtil.createProduct(TestUtil.randomString("sku-prod-1-"));
        skuProduct1.addProvidedProduct(providedProd1);
        skuProduct1 = this.createProduct(skuProduct1);

        Product skuProduct2 = TestUtil.createProduct(TestUtil.randomString("sku-prod-2-"));
        skuProduct2.addProvidedProduct(providedProd2);
        skuProduct2 = this.createProduct(skuProduct2);

        Set<String> actual = this.productManager
            .getFullParentProductGraph(null, List.of(content1.getUuid()));

        assertThat(actual)
            .containsExactlyInAnyOrderElementsOf(List.of(providedProd1.getUuid(), skuProduct1.getUuid()));
    }

    @Test
    void getFullParentProductGraphWithContentUuids() {
        Content content1 = this.createContent();
        Content content2 = this.createContent();

        Product providedProd1 = TestUtil.createProduct(TestUtil.randomString("provided-prod-1-"));
        providedProd1.addContent(content1, true);
        providedProd1 = this.createProduct(providedProd1);

        Product providedProd2 = TestUtil.createProduct(TestUtil.randomString("provided-prod-2-"));
        providedProd2.addContent(content2, true);
        providedProd2 = this.createProduct(providedProd2);

        Product providedProd3 = TestUtil.createProduct(TestUtil.randomString("provided-prod-3-"));
        providedProd3.addContent(content2, true);
        providedProd3 = this.createProduct(providedProd3);

        Product skuProduct1 = TestUtil.createProduct(TestUtil.randomString("sku-prod-1-"));
        skuProduct1.addProvidedProduct(providedProd1);
        skuProduct1 = this.createProduct(skuProduct1);

        Product skuProduct2 = TestUtil.createProduct(TestUtil.randomString("sku-prod-2-"));
        skuProduct2.addProvidedProduct(providedProd2);
        skuProduct2 = this.createProduct(skuProduct2);

        Product skuProduct3 = TestUtil.createProduct(TestUtil.randomString("sku-prod-3-"));
        skuProduct3.addProvidedProduct(providedProd3);
        skuProduct3 = this.createProduct(skuProduct3);

        // By provided content2's UUID, we should also get the graph of skuProduct2 and skuProduct3 because
        // they both have provided products that use this content
        List<String> expected = List.of(
            providedProd1.getUuid(),
            providedProd2.getUuid(),
            providedProd3.getUuid(),
            skuProduct1.getUuid(),
            skuProduct2.getUuid(),
            skuProduct3.getUuid()
        );

        Set<String> actual = this.productManager
            .getFullParentProductGraph(List.of(providedProd1.getUuid()), List.of(content2.getUuid()));

        assertThat(actual)
            .containsExactlyInAnyOrderElementsOf(expected);
    }

}

