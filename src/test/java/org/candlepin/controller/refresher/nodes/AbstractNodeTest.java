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
package org.candlepin.controller.refresher.nodes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.candlepin.model.AbstractHibernateObject;
import org.candlepin.model.Owner;
import org.candlepin.service.model.ServiceAdapterModel;
import org.candlepin.test.TestUtil;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;


/**
 * General tests that apply to all entity nodes. Test suites for specific entity node
 * implementations should extend this class and override the necessary methods.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public abstract class AbstractNodeTest<E extends AbstractHibernateObject, I extends ServiceAdapterModel> {

    /**
     * Builds an EntityNode instance using the provided owner and entity ID
     *
     * @param owner
     *  the owner for the new entity node
     *
     * @param entityId
     *  the ID of the new entity node, and the expected ID of the entities it will contain
     *
     * @return
     *  the newly created EntityNode instance
     */
    protected abstract EntityNode<E, I> buildEntityNode(Owner owner, String entityId);

    /**
     * Builds a new "local" entity to be used for testing.
     *
     * @param owner
     *  the owner for the new local entity
     *
     * @param entityId
     *  the ID for the new entity
     *
     * @return
     *  a new local entity instance
     */
    protected abstract E buildLocalEntity(Owner owner, String entityId);

    /**
     * Builds a new "imported" entity to be used for testing
     *
     * @param owner
     *  the owner for the new imported entity
     *
     * @param entityId
     *  the ID for the new entity
     *
     * @return
     *  a new imported entity instance
     */
    protected abstract I buildImportedEntity(Owner owner, String entityId);

    /**
     * Builds an entity node using a generated owner and entity ID
     *
     * @return
     *  a new entity node
     */
    public EntityNode<E, I> buildEntityNode() {
        return this.buildEntityNode(TestUtil.createOwner(), TestUtil.randomString());
    }

    @Test
    public void getEntityOwner() {
        Owner owner = TestUtil.createOwner();
        EntityNode<E, I> node = this.buildEntityNode(owner, "test_id");

        assertThat(node.getOwner()).isSameAs(owner);
    }

    @Test
    public void getEntityId() {
        Owner owner = TestUtil.createOwner();
        String id = "test_id";
        EntityNode<E, I> node = this.buildEntityNode(owner, "test_id");

        assertThat(node.getEntityId()).isEqualTo(id);
    }

    @Test
    public void parentNodes() {
        Owner owner = TestUtil.createOwner();
        EntityNode<E, I> node = this.buildEntityNode(owner, "node");
        List<EntityNode<E, I>> parentNodes = List.of(
            this.buildEntityNode(owner, "p1"),
            this.buildEntityNode(owner, "p2"),
            this.buildEntityNode(owner, "p3")
        );

        // Verify initial state is an empty collection
        Stream<EntityNode<?, ?>> parents = node.getParentNodes();
        assertThat(parents).isNotNull();

        List<EntityNode<?, ?>> collected = parents.collect(Collectors.toList());
        assertThat(collected).hasSize(0);

        // Add some nodes
        for (int i = 0; i < parentNodes.size(); ++i) {
            EntityNode output = node.addParentNode(parentNodes.get(i));

            assertThat(output).isNotNull();
            assertThat(output).isSameAs(node);

            // Verify the added parent nodes are present in the returned collection
            parents = node.getParentNodes();
            assertThat(parents).isNotNull();

            collected = parents.collect(Collectors.toList());
            assertThat(collected).hasSize(i + 1);

            for (int j = 0; j <= i; ++j) {
                assertThat(collected).contains(parentNodes.get(j));
            }
        }
    }

    @Test
    public void parentNodeRepeatedAdd() {
        EntityNode<E, I> node = this.buildEntityNode();
        EntityNode<E, I> parent = this.buildEntityNode();

        // Verify initial state is an empty collection
        Stream<EntityNode<?, ?>> parents = node.getParentNodes();
        assertThat(parents).isNotNull();

        List<EntityNode<?, ?>> collected = parents.collect(Collectors.toList());
        assertThat(collected).hasSize(0);

        // Add the parent node
        EntityNode output = node.addParentNode(parent);
        assertThat(output).isNotNull();
        assertThat(output).isSameAs(node);

        // Verify the node is present
        parents = node.getParentNodes();
        assertThat(parents).isNotNull();

        collected = parents.collect(Collectors.toList());
        assertThat(collected).hasSize(1);
        assertThat(collected).contains(parent);

        // Add the parent node again
        output = node.addParentNode(parent);
        assertThat(output).isNotNull();
        assertThat(output).isSameAs(node);

        // Verify the parent collection hasn't changed
        parents = node.getParentNodes();
        assertThat(parents).isNotNull();

        collected = parents.collect(Collectors.toList());
        assertThat(collected).hasSize(1);
        assertThat(collected).contains(parent);
    }

    @Test
    public void parentNodeWithNullParent() {
        EntityNode<E, I> node = this.buildEntityNode();
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> node.addParentNode(null));
    }

    @Test
    public void entityNodeCannotBecomeItsOwnParent() {
        EntityNode<E, I> node = this.buildEntityNode();
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> node.addParentNode(node));
    }

    @Test
    public void childredNodes() {
        Owner owner = TestUtil.createOwner();
        EntityNode<E, I> node = this.buildEntityNode(owner, "node");
        List<EntityNode<E, I>> childrenNodes = List.of(
            this.buildEntityNode(owner, "c1"),
            this.buildEntityNode(owner, "c2"),
            this.buildEntityNode(owner, "c3")
        );

        // Verify initial state is an empty collection
        Stream<EntityNode<?, ?>> children = node.getChildrenNodes();
        assertThat(children).isNotNull();

        List<EntityNode<?, ?>> collected = children.collect(Collectors.toList());
        assertThat(collected).hasSize(0);

        // Add some nodes
        for (int i = 0; i < childrenNodes.size(); ++i) {
            EntityNode output = node.addChildNode(childrenNodes.get(i));
            assertThat(output).isNotNull();
            assertThat(output).isSameAs(node);

            // Verify the added child nodes are present in the returned collection
            children = node.getChildrenNodes();
            assertThat(children).isNotNull();

            collected = children.collect(Collectors.toList());
            assertThat(collected).hasSize(i + 1);

            for (int j = 0; j <= i; ++j) {
                assertThat(collected).contains(childrenNodes.get(j));
            }
        }
    }

    @Test
    public void childNodeRepeatedAdd() {
        EntityNode<E, I> node = this.buildEntityNode();
        EntityNode<E, I> child = this.buildEntityNode();

        // Verify initial state is an empty collection
        Stream<EntityNode<?, ?>> children = node.getChildrenNodes();
        assertThat(children).isNotNull();

        List<EntityNode<?, ?>> collected = children.collect(Collectors.toList());
        assertThat(collected).hasSize(0);

        // Add the child node
        EntityNode output = node.addChildNode(child);
        assertThat(output).isNotNull();
        assertThat(output).isSameAs(node);

        // Verify the node is present
        children = node.getChildrenNodes();
        assertThat(children).isNotNull();

        collected = children.collect(Collectors.toList());
        assertThat(collected).hasSize(1);
        assertThat(collected).contains(child);

        // Add the child node again
        output = node.addChildNode(child);
        assertThat(output).isNotNull();
        assertThat(output).isSameAs(node);

        // Verify the child collection hasn't changed
        children = node.getChildrenNodes();
        assertThat(children).isNotNull();

        collected = children.collect(Collectors.toList());
        assertThat(collected).hasSize(1);
        assertThat(collected).contains(child);
    }

    @Test
    public void childNodeWithNullChild() {
        EntityNode<E, I> node = this.buildEntityNode();
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> node.addChildNode(null));
    }

    @Test
    public void entityNodeCannotBecomeItsOwnChild() {
        EntityNode<E, I> node = this.buildEntityNode();
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> node.addChildNode(node));
    }

    @Test
    public void isRootNode() {
        EntityNode<E, I> node = this.buildEntityNode();
        EntityNode<E, I> parent = this.buildEntityNode();

        // Verify initial state is true (no parent == root)
        assertThat(node.isRootNode()).isTrue();

        // Add the parent node
        EntityNode output = node.addParentNode(parent);
        assertThat(output).isNotNull();
        assertThat(output).isSameAs(node);

        // Verify the updated state is false (any parents == not root)
        assertThat(node.isRootNode()).isFalse();
    }

    @Test
    public void isLeafNode() {
        EntityNode<E, I> node = this.buildEntityNode();
        EntityNode<E, I> child = this.buildEntityNode();

        // Verify initial state is true (no children == leaf)
        assertThat(node.isLeafNode()).isTrue();

        // Add the child node
        EntityNode output = node.addChildNode(child);
        assertThat(output).isNotNull();
        assertThat(output).isSameAs(node);

        // Verify the updated state is false (any children == not leaf)
        assertThat(node.isLeafNode()).isFalse();
    }

    @Test
    public void existingEntity() {
        Owner owner = TestUtil.createOwner();
        E entity = this.buildLocalEntity(owner, "test_id");
        EntityNode<E, I> node = this.buildEntityNode(owner, "test_id");

        // Initial state should be null
        assertThat(node.getExistingEntity()).isNull();

        // Set the entity
        EntityNode output = node.setExistingEntity(entity);
        assertThat(output).isNotNull();
        assertThat(output).isSameAs(node);

        // Verify the entity was stored and is returned
        E existing = node.getExistingEntity();
        assertThat(existing)
                .isNotNull()
                .isSameAs(entity);

        // Clear the entity
        output = node.setExistingEntity(null);
        assertThat(output).isNotNull();
        assertThat(output).isSameAs(node);

        // Verify the entity was cleared
        assertThat(node.getExistingEntity()).isNull();
    }

    @Test
    public void importedEntity() {
        Owner owner = TestUtil.createOwner();
        I entity = this.buildImportedEntity(owner, "test_id");
        EntityNode<E, I> node = this.buildEntityNode(owner, "test_id");

        // Initial state should be null
        assertThat(node.getImportedEntity()).isNull();

        // Set the entity
        EntityNode output = node.setImportedEntity(entity);
        assertThat(output).isNotNull();
        assertThat(output).isSameAs(node);

        // Verify the entity was stored and is returned
        I imported = node.getImportedEntity();
        assertThat(imported)
                .isNotNull()
                .isSameAs(entity);

        // Clear the entity
        output = node.setImportedEntity(null);
        assertThat(output).isNotNull();
        assertThat(output).isSameAs(node);

        // Verify the entity was cleared
        assertThat(node.getImportedEntity()).isNull();
    }
}
