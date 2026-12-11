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
package org.candlepin.controller.refresher.visitors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

import org.candlepin.controller.refresher.nodes.ContentNode;
import org.candlepin.controller.refresher.nodes.EntityNode;
import org.candlepin.controller.refresher.nodes.EntityNode.NodeState;
import org.candlepin.controller.refresher.nodes.ProductNode;
import org.candlepin.model.Branding;
import org.candlepin.model.Content;
import org.candlepin.model.Owner;
import org.candlepin.model.Product;
import org.candlepin.service.model.ContentInfo;
import org.candlepin.service.model.ProductInfo;
import org.candlepin.test.DatabaseTestFixture;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;


/**
 * Test suite for the ProductNodeVisitor class
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class ProductNodeVisitorTest extends DatabaseTestFixture {

    public ProductNodeVisitor buildNodeVisitor() {
        return new ProductNodeVisitor(this.productCurator);
    }

    @Test
    void getEntityClassReturnsProperClass() {
        ProductNodeVisitor visitor = this.buildNodeVisitor();
        assertThat(visitor.getEntityClass()).isEqualTo(Product.class);
    }

    @Test
    void processNodeFlagsUnchangedNodesCorrectly() {
        Owner owner = this.createOwner();
        Product existingEntity = this.createProduct("test_prod-1", "Test Product");
        ProductInfo importedEntity = (ProductInfo) existingEntity.clone();

        EntityNode<Product, ProductInfo> pnode = new ProductNode(owner, existingEntity.getId())
            .setExistingEntity(existingEntity)
            .setImportedEntity(importedEntity);

        assertThat(pnode.getNodeState()).isNull();

        ProductNodeVisitor visitor = this.buildNodeVisitor();

        visitor.processNode(pnode);

        assertThat(pnode.getNodeState()).isEqualTo(NodeState.UNCHANGED);
    }

    public static Stream<Arguments> simpleProductDataProvider() {
        List<String> depProductIds = Arrays.asList("a", "b", "c");

        Map<String, String> attributes = Map.of(
            "attrib-1", "value-1",
            "attrib-2", "value-2",
            "attrib-3", "value-3");

        List<Branding> branding = new ArrayList<>();
        for (int i = 1; i <= 3; ++i) {
            branding.add(new Branding("branded_pid-" + i, "branding " + i, "btype"));
        }

        return Stream.of(
            Arguments.of("name", "updated_name"),
            Arguments.of("multiplier", 12345L),
            Arguments.of("dependent_product_ids", depProductIds),
            Arguments.of("attributes", attributes),
            Arguments.of("branding", branding));
    }

    private ProductInfo buildProductInfoMock(String id, String field, Object value) {
        ProductInfo entity = mock(ProductInfo.class);
        doReturn(id).when(entity).getId();

        // Impl note:
        // This is necessary, since the default behavior for mocked methods that return primitive
        // containers is to return a wrapped default primitive value, *NOT* null as one might
        // expect.
        doReturn(null).when(entity).getMultiplier();

        Map<String, Mutator<ProductInfo>> mutators = Map.of(
            "name", (p, v) -> doReturn(v).when(p).getName(),
            "multiplier", (p, v) -> doReturn(v).when(p).getMultiplier(),
            "dependent_product_ids", (p, v) -> doReturn(v).when(p).getDependentProductIds(),
            "attributes", (p, v) -> doReturn(v).when(p).getAttributes(),
            "branding", (p, v) -> doReturn(v).when(p).getBranding());

        if (!mutators.containsKey(field)) {
            throw new IllegalStateException("no mutator for key: " + field);
        }

        mutators.get(field)
            .mutate(entity, value);

        return entity;
    }

    private void updateProductField(Product entity, String field, Object value) {
        Map<String, Mutator<Product>> mutators = Map.of(
            "name", (p, v) -> p.setName((String) v),
            "multiplier", (p, v) -> p.setMultiplier((Long) v),
            "dependent_product_ids", (p, v) -> p.setDependentProductIds((Collection) v),
            "attributes", (p, v) -> p.setAttributes((Map) v),
            "branding", (p, v) -> p.setBranding((Collection) v));

        if (!mutators.containsKey(field)) {
            throw new IllegalStateException("no mutator for key: " + field);
        }

        mutators.get(field)
            .mutate(entity, value);
    }

    @ParameterizedTest
    @MethodSource("simpleProductDataProvider")
    void processNodeFlagsUpdatedNodeCorrectly(String field, Object value) {
        String id = "test_product-1";

        Owner owner = this.createOwner();
        Product existingEntity = new Product()
            .setId(id);

        ProductInfo importedEntity = this.buildProductInfoMock(id, field, value);

        EntityNode<Product, ProductInfo> pnode = new ProductNode(owner, existingEntity.getId())
            .setExistingEntity(existingEntity)
            .setImportedEntity(importedEntity);

        ProductNodeVisitor visitor = this.buildNodeVisitor();
        visitor.processNode(pnode);

        assertThat(pnode.getNodeState()).isEqualTo(NodeState.UPDATED);

        // Since we've not called into applyChanges yet, we should not have any changes applied
    }

    @Test
    void processNodeDetectsChildrenUpdatedOnUnchangedNode() {
        Owner owner = this.createOwner();

        Product product = this.createProduct("test_product-1", "test product");
        Content content = this.createContent("test_content-1", "test content");

        EntityNode<Content, ContentInfo> cnode = new ContentNode(owner, content.getId())
            .setExistingEntity(content)
            .setImportedEntity(content)
            .setNodeState(NodeState.UPDATED);

        EntityNode<Product, ProductInfo> pnode = new ProductNode(owner, product.getId())
            .setExistingEntity(product)
            .setImportedEntity(product)
            .addChildNode(cnode);

        ProductNodeVisitor visitor = this.buildNodeVisitor();
        visitor.processNode(pnode);

        assertThat(pnode.getNodeState()).isEqualTo(NodeState.CHILDREN_UPDATED);
    }

    @Test
    void processNodeDetectsGrandchildrenUpdatedOnUnchangedNode() {
        Owner owner = this.createOwner();

        Product product1 = this.createProduct("test_product-1", "test product");
        Product product2 = this.createProduct("test_product-2", "test child product");
        Content content = this.createContent("test_content-1", "test content");

        EntityNode<Content, ContentInfo> cnode = new ContentNode(owner, content.getId())
            .setExistingEntity(content)
            .setImportedEntity(content)
            .setNodeState(NodeState.UPDATED);

        EntityNode<Product, ProductInfo> pnode2 = new ProductNode(owner, product2.getId())
            .setExistingEntity(product2)
            .setImportedEntity(product2)
            .addChildNode(cnode)
            .setNodeState(NodeState.CHILDREN_UPDATED);

        EntityNode<Product, ProductInfo> pnode1 = new ProductNode(owner, product1.getId())
            .setExistingEntity(product1)
            .setImportedEntity(product1)
            .addChildNode(pnode2);

        ProductNodeVisitor visitor = this.buildNodeVisitor();
        visitor.processNode(pnode1);

        assertThat(pnode1.getNodeState()).isEqualTo(NodeState.CHILDREN_UPDATED);
    }

    @ParameterizedTest
    @MethodSource("simpleProductDataProvider")
    void processNodePrioritizesUpdatedStateOverChildrenUpdated(String field, Object value) {
        Owner owner = this.createOwner();

        Content content = this.createContent("test_content-1", "test content");

        EntityNode<Content, ContentInfo> cnode = new ContentNode(owner, content.getId())
            .setExistingEntity(content)
            .setImportedEntity(content)
            .setNodeState(NodeState.UPDATED);

        Product existingEntity = new Product()
            .setId("test_product-1");

        ProductInfo importedEntity = this.buildProductInfoMock(existingEntity.getId(), field, value);

        EntityNode<Product, ProductInfo> pnode = new ProductNode(owner, existingEntity.getId())
            .setExistingEntity(existingEntity)
            .setImportedEntity(importedEntity)
            .addChildNode(cnode);

        ProductNodeVisitor visitor = this.buildNodeVisitor();
        visitor.processNode(pnode);

        // Even though we have a child that was updated, the expectation is that the local update
        // state is prioritized over the state of any children.
        assertThat(pnode.getNodeState()).isEqualTo(NodeState.UPDATED);
    }

    @ParameterizedTest
    @MethodSource("simpleProductDataProvider")
    void processNodeDoesNotFlagUnchangedNodeForUpdate(String field, Object value) {
        String id = "test_product-1";

        Owner owner = this.createOwner();
        Product existingEntity = new Product()
            .setId(id);

        this.updateProductField(existingEntity, field, value);

        ProductInfo importedEntity = this.buildProductInfoMock(id, field, value);

        EntityNode<Product, ProductInfo> pnode = new ProductNode(owner, existingEntity.getId())
            .setExistingEntity(existingEntity)
            .setImportedEntity(importedEntity);

        ProductNodeVisitor visitor = this.buildNodeVisitor();
        visitor.processNode(pnode);

        assertThat(pnode.getNodeState()).isEqualTo(NodeState.UNCHANGED);
    }

    @Test
    void processNodeFlagsCreatedNodeCorrectly() {
        Owner owner = this.createOwner();
        ProductInfo importedEntity = this.createProduct("test_prod-1", "Test Product");

        EntityNode<Product, ProductInfo> pnode = new ProductNode(owner, importedEntity.getId())
            .setImportedEntity(importedEntity);

        assertThat(pnode.getNodeState()).isNull();

        ProductNodeVisitor visitor = this.buildNodeVisitor();
        visitor.processNode(pnode);

        assertThat(pnode.getNodeState()).isEqualTo(NodeState.CREATED);
    }

    private void validateEntityField(Product entity, String field, Object expected) {
        Map<String, Accessor<ProductInfo>> accessors = Map.of(
            "name", ProductInfo::getName,
            "multiplier", ProductInfo::getMultiplier,
            "dependent_product_ids", ProductInfo::getDependentProductIds,
            "attributes", ProductInfo::getAttributes,
            "branding", ProductInfo::getBranding);

        assertThat(entity).isNotNull();

        if (!accessors.containsKey(field)) {
            throw new IllegalStateException("no accessor for key: " + field);
        }

        Object actual = accessors.get(field)
            .access(entity);

        if (actual instanceof Collection) {
            Collection<Object> expCollection = (Collection<Object>) expected;
            Collection<Object> actCollection = (Collection<Object>) actual;

            assertThat(expCollection).isNotNull();
            assertThat(actCollection).hasSameSizeAs(expCollection);

            for (Object item : expCollection) {
                assertThat(actCollection).contains(item);
            }
        }
        else if (actual instanceof Map) {
            Map<Object, Object> expMap = (Map<Object, Object>) expected;
            Map<Object, Object> actMap = (Map<Object, Object>) actual;

            assertThat(expMap).isNotNull();
            assertThat(actMap).hasSameSizeAs(expMap);

            for (Map.Entry<Object, Object> entry : expMap.entrySet()) {
                assertThat(actMap).containsEntry(entry.getKey(), entry.getValue());
            }
        }
        else {
            assertThat(actual).isEqualTo(expected);
        }
    }

    @ParameterizedTest
    @MethodSource("simpleProductDataProvider")
    void applyChangesUpdatesEntity(String field, Object value) {
        String id = "test_product-1";

        Owner owner = this.createOwner();
        Product existingEntity = new Product()
            .setId(id)
            .setName("test product");

        ProductInfo importedEntity = this.buildProductInfoMock(id, field, value);

        EntityNode<Product, ProductInfo> pnode = new ProductNode(owner, existingEntity.getId())
            .setExistingEntity(existingEntity)
            .setImportedEntity(importedEntity);

        ProductNodeVisitor visitor = this.buildNodeVisitor();
        visitor.processNode(pnode);
        visitor.applyChanges(pnode);

        assertThat(pnode.getNodeState()).isEqualTo(NodeState.UPDATED);
        this.validateEntityField(pnode.getExistingEntity(), field, value);
    }

    @Test
    void applyChangesResolvesContentProperly() {
        String id = "test_product-1";
        Owner owner = this.createOwner();
        Product existingEntity = this.createProduct(id, "test product");

        Content content = this.createContent("test_content-1", "test content");

        Product importedEntity = new Product()
            .setId(id);
        importedEntity.addContent(content, true);

        EntityNode<Content, ContentInfo> cnode = new ContentNode(owner, content.getId())
            .setExistingEntity(content) // Faking the creation step with this
            .setImportedEntity(content)
            .setNodeState(NodeState.CREATED);

        EntityNode<Product, ProductInfo> pnode = new ProductNode(owner, existingEntity.getId())
            .setExistingEntity(existingEntity)
            .setImportedEntity(importedEntity);

        pnode.addChildNode(cnode);

        ProductNodeVisitor visitor = this.buildNodeVisitor();
        visitor.processNode(pnode);
        visitor.applyChanges(pnode);

        assertThat(pnode.getNodeState()).isEqualTo(NodeState.UPDATED);

        assertThat(pnode.getExistingEntity()).isNotNull();
        assertThat(pnode.getExistingEntity().hasContent(content.getId())).isTrue();
    }

    @Test
    void applyChangesResolvesDerivedProductProperly() {
        String id = "test_product-1";
        Owner owner = this.createOwner();
        Product existingEntity = this.createProduct(id, "test product");

        Product derived = this.createProduct("derived_product-1", "derived product");

        ProductInfo importedEntity = new Product()
            .setId(id)
            .setDerivedProduct(derived);

        EntityNode<Product, ProductInfo> cnode = new ProductNode(owner, derived.getId())
            .setExistingEntity(derived) // Faking the creation step with this
            .setImportedEntity(derived)
            .setNodeState(NodeState.CREATED);

        EntityNode<Product, ProductInfo> pnode = new ProductNode(owner, existingEntity.getId())
            .setExistingEntity(existingEntity)
            .setImportedEntity(importedEntity);

        pnode.addChildNode(cnode);

        ProductNodeVisitor visitor = this.buildNodeVisitor();
        visitor.processNode(pnode);
        visitor.applyChanges(pnode);

        assertThat(pnode.getNodeState()).isEqualTo(NodeState.UPDATED);
        assertThat(pnode.getExistingEntity().getDerivedProduct().getId()).isEqualTo(derived.getId());
    }

    @Test
    void applyChangesResolvesProvidedProductProperly() {
        String id = "test_product-1";
        Owner owner = this.createOwner();
        Product existingEntity = this.createProduct(id, "test product");

        Product provided = this.createProduct("provided_product-1", "provided product");

        Product importedEntity = new Product()
            .setId(id);
        importedEntity.addProvidedProduct(provided);

        EntityNode<Product, ProductInfo> cnode = new ProductNode(owner, provided.getId())
            .setExistingEntity(provided) // Faking the creation step with this
            .setImportedEntity(provided)
            .setNodeState(NodeState.CREATED);

        EntityNode<Product, ProductInfo> pnode = new ProductNode(owner, existingEntity.getId())
            .setExistingEntity(existingEntity)
            .setImportedEntity(importedEntity);

        pnode.addChildNode(cnode);

        ProductNodeVisitor visitor = this.buildNodeVisitor();
        visitor.processNode(pnode);
        visitor.applyChanges(pnode);

        assertThat(pnode.getNodeState()).isEqualTo(NodeState.UPDATED);

        assertThat(pnode.getExistingEntity()).isNotNull();
        Collection<Product> providedProducts = pnode.getExistingEntity().getProvidedProducts();

        assertThat(providedProducts).isNotNull();
        assertThat(providedProducts).hasSize(1);
        assertThat(providedProducts.iterator().next().getId()).isEqualTo(provided.getId());
    }

    @Test
    void fullCyclePersistsNewEntity() {
        Owner owner = this.createOwner();

        Product imported = new Product()
            .setId("test_product")
            .setName("test product");

        EntityNode<Product, ProductInfo> pnode = new ProductNode(owner, imported.getId())
            .setImportedEntity(imported);

        assertThat(this.productCurator.getProductById(null, imported.getId())).isNull();

        ProductNodeVisitor visitor = this.buildNodeVisitor();
        visitor.processNode(pnode);
        visitor.applyChanges(pnode);

        assertThat(pnode.getNodeState()).isEqualTo(NodeState.CREATED);

        Product createdEntity = pnode.getExistingEntity();
        assertThat(createdEntity).isNotNull();
        assertThat(createdEntity.getUuid()).isNotNull();

        this.productCurator.flush();
        this.productCurator.clear();

        Product created = this.productCurator.getProductById(null, imported.getId());
        assertThat(created).isNotNull();
    }

    @Test
    void fullCyclePersistsUpdatedEntity() {
        Owner owner = this.createOwner();

        Product existing = this.createProduct("test_product", "product name");

        Product imported = new Product()
            .setId(existing.getId())
            .setName("updated product");

        EntityNode<Product, ProductInfo> pnode = new ProductNode(owner, imported.getId())
            .setExistingEntity(existing)
            .setImportedEntity(imported);

        ProductNodeVisitor visitor = this.buildNodeVisitor();
        visitor.processNode(pnode);
        visitor.applyChanges(pnode);

        assertThat(pnode.getNodeState()).isEqualTo(NodeState.UPDATED);

        Product updatedEntity = pnode.getExistingEntity();
        assertThat(updatedEntity).isNotNull();
        assertThat(updatedEntity.getName()).isEqualTo(imported.getName());

        this.productCurator.flush();
        this.productCurator.clear();

        Product fetchedEntity = this.productCurator.getProductById(null, existing.getId());
        assertThat(fetchedEntity).isNotNull();
        assertThat(fetchedEntity.getName()).isEqualTo(updatedEntity.getName());
    }

}
