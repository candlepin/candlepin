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
package org.candlepin.controller.refresher.mappers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.candlepin.controller.refresher.nodes.AbstractNode;
import org.candlepin.controller.refresher.nodes.EntityNode;
import org.candlepin.model.AbstractHibernateObject;
import org.candlepin.model.Content;
import org.candlepin.model.Owner;
import org.candlepin.model.Pool;
import org.candlepin.model.Product;
import org.candlepin.service.model.ContentInfo;
import org.candlepin.service.model.ProductInfo;
import org.candlepin.service.model.ServiceAdapterModel;
import org.candlepin.test.TestUtil;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;


/**
 * Test suite for the NodeMapper class
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class NodeMapperTest {

    private <E extends AbstractHibernateObject, I extends ServiceAdapterModel> EntityNode<E, I>
        buildEntityNode(Owner owner, Class<E> cls, String id) {

        return new AbstractNode<E, I>(owner, id) {
            @Override
            public Class<E> getEntityClass() {
                return cls;
            }
        };
    }

    @Test
    void addNode() {
        Owner owner = TestUtil.createOwner();
        EntityNode<Product, ProductInfo> node = this.buildEntityNode(owner, Product.class, "test_id");

        NodeMapper mapper = new NodeMapper();

        boolean result = mapper.addNode(node);
        assertThat(result).isTrue();

        // Repeated additions should return false
        result = mapper.addNode(node);
        assertThat(result).isFalse();
    }

    @Test
    void addNodeWithNullNode() {
        NodeMapper mapper = new NodeMapper();
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> mapper.addNode(null));
    }

    @Test
    void getNodeDifferentiatesByClass() {
        String id = "shared_id";
        Owner owner = TestUtil.createOwner();
        EntityNode<Product, ProductInfo> node1 = this.buildEntityNode(owner, Product.class, id);
        EntityNode<Content, ContentInfo> node2 = this.buildEntityNode(owner, Content.class, id);

        NodeMapper mapper = new NodeMapper();

        // Ensure our target nodes are added successfully
        assertThat(mapper.addNode(node1)).isTrue();
        assertThat(mapper.addNode(node2)).isTrue();

        EntityNode output = mapper.getNode(Product.class, id);
        assertThat(output).isNotNull();
        assertThat(node1).isSameAs(output);

        output = mapper.getNode(Content.class, id);
        assertThat(output).isNotNull();
        assertThat(node2).isSameAs(output);
    }

    @Test
    void getNodeDifferentiatesById() {
        Class<Product> cls = Product.class;
        Owner owner = TestUtil.createOwner();
        EntityNode<Product, ProductInfo> node1 = this.buildEntityNode(owner, cls, "id-1");
        EntityNode<Product, ProductInfo> node2 = this.buildEntityNode(owner, cls, "id-2");

        NodeMapper mapper = new NodeMapper();

        // Ensure our target nodes are added successfully
        assertThat(mapper.addNode(node1)).isTrue();
        assertThat(mapper.addNode(node2)).isTrue();

        EntityNode output = mapper.getNode(cls, "id-1");
        assertThat(output).isNotNull();
        assertThat(node1).isSameAs(output);

        output = mapper.getNode(cls, "id-2");
        assertThat(output).isNotNull();
        assertThat(node2).isSameAs(output);
    }

    @Test
    void getNodeWithUnmappedClass() {
        Owner owner = TestUtil.createOwner();
        EntityNode<Product, ProductInfo> node1 = this.buildEntityNode(owner, Product.class, "id-1");
        EntityNode<Content, ContentInfo> node2 = this.buildEntityNode(owner, Content.class, "id-2");

        NodeMapper mapper = new NodeMapper();

        // Ensure our target nodes are added successfully
        assertThat(mapper.addNode(node1)).isTrue();
        assertThat(mapper.addNode(node2)).isTrue();

        EntityNode output = mapper.getNode(Pool.class, "id-1");
        assertThat(output).isNull();
    }

    @Test
    void getNodeWithNullClass() {
        Owner owner = TestUtil.createOwner();
        EntityNode<Product, ProductInfo> node1 = this.buildEntityNode(owner, Product.class, "id-1");
        EntityNode<Content, ContentInfo> node2 = this.buildEntityNode(owner, Content.class, "id-2");

        NodeMapper mapper = new NodeMapper();

        // Ensure our target nodes are added successfully
        assertThat(mapper.addNode(node1)).isTrue();
        assertThat(mapper.addNode(node2)).isTrue();

        EntityNode output = mapper.getNode(null, "id-1");
        assertThat(output).isNull();
    }

    @Test
    void getNodeWithUnmappedId() {
        Owner owner = TestUtil.createOwner();
        EntityNode<Product, ProductInfo> node1 = this.buildEntityNode(owner, Product.class, "id-1");
        EntityNode<Content, ContentInfo> node2 = this.buildEntityNode(owner, Content.class, "id-2");

        NodeMapper mapper = new NodeMapper();

        // Ensure our target nodes are added successfully
        assertThat(mapper.addNode(node1)).isTrue();
        assertThat(mapper.addNode(node2)).isTrue();

        EntityNode output = mapper.getNode(Product.class, "unmapped_id");
        assertThat(output).isNull();
    }

    @Test
    void getNodeWithNullId() {
        Owner owner = TestUtil.createOwner();
        EntityNode<Product, ProductInfo> node1 = this.buildEntityNode(owner, Product.class, "id-1");
        EntityNode<Content, ContentInfo> node2 = this.buildEntityNode(owner, Content.class, "id-2");

        NodeMapper mapper = new NodeMapper();

        // Ensure our target nodes are added successfully
        assertThat(mapper.addNode(node1)).isTrue();
        assertThat(mapper.addNode(node2)).isTrue();

        EntityNode output = mapper.getNode(Product.class, null);
        assertThat(output).isNull();
    }

    /**
     * Builds a set of trees that looks like the following:
     *
     *          tier1a          tier1b
     *         /      \            |
     *      tier2a   tier2b     tier2c
     *     /      \                |
     *  tier3a   tier3b         tier3c
     *
     * @return
     *  an array of collections, where element 0 is the collection of root nodes, and element 1
     *  is a collection of all nodes
     */
    private Collection<EntityNode> buildNodeTrees(NodeMapper mapper) {
        Owner owner = TestUtil.createOwner();

        EntityNode<Product, ProductInfo> tier1a = this.buildEntityNode(owner, Product.class, "tier1a");
        EntityNode<Product, ProductInfo> tier1b = this.buildEntityNode(owner, Product.class, "tier1b");

        EntityNode<Product, ProductInfo> tier2a = this.buildEntityNode(owner, Product.class, "tier2a");
        EntityNode<Product, ProductInfo> tier2b = this.buildEntityNode(owner, Product.class, "tier2b");
        EntityNode<Product, ProductInfo> tier2c = this.buildEntityNode(owner, Product.class, "tier2c");

        EntityNode<Product, ProductInfo> tier3a = this.buildEntityNode(owner, Product.class, "tier3a");
        EntityNode<Product, ProductInfo> tier3b = this.buildEntityNode(owner, Product.class, "tier3b");
        EntityNode<Product, ProductInfo> tier3c = this.buildEntityNode(owner, Product.class, "tier3c");

        tier1a.addChildNode(tier2a)
            .addChildNode(tier2b);

        tier1b.addChildNode(tier2c);

        tier2a.addChildNode(tier3a)
            .addChildNode(tier3b);

        tier2c.addChildNode(tier3c);

        List<EntityNode> nodes = List.of(tier1a, tier1b, tier2a, tier2b, tier2c, tier3a, tier3b, tier3c);
        for (EntityNode node : nodes) {
            assertThat(mapper.addNode(node)).isTrue();
        }

        return nodes;
    }

    @Test
    void getNodeIterator() {
        NodeMapper mapper = new NodeMapper();
        Collection<EntityNode> expected = this.buildNodeTrees(mapper);

        Stream<EntityNode<?, ?>> stream = mapper.getNodeStream();
        assertThat(stream).isNotNull();

        // Collect all the values in the iterator into an array so we can verify the
        // count and values returned
        List<EntityNode> collected = stream.collect(Collectors.toList());

        // Verify the collected values
        assertThat(collected).hasSize(expected.size());
        for (EntityNode node : expected) {
            assertThat(collected).contains(node);
        }
    }

    @Test
    void getRootNodeStream() {
        NodeMapper mapper = new NodeMapper();
        List<EntityNode> expected = this.buildNodeTrees(mapper).stream()
            .filter(EntityNode::isRootNode)
            .collect(Collectors.toList());

        Stream<EntityNode<?, ?>> stream = mapper.getRootNodeStream();
        assertThat(stream).isNotNull();

        // Collect all the values in the iterator into an array so we can verify the
        // count and values returned
        List<EntityNode> collected = stream.collect(Collectors.toList());

        // Verify the collected values
        assertThat(collected).hasSize(expected.size());
        for (EntityNode node : expected) {
            assertThat(collected).contains(node);
        }
    }

    @Test
    void getLeafNodeStream() {
        NodeMapper mapper = new NodeMapper();
        List<EntityNode> expected = this.buildNodeTrees(mapper).stream()
            .filter(EntityNode::isLeafNode)
            .collect(Collectors.toList());

        Stream<EntityNode<?, ?>> stream = mapper.getLeafNodeStream();
        assertThat(stream).isNotNull();

        // Collect all the values in the iterator into an array so we can verify the
        // count and values returned
        List<EntityNode> collected = stream.collect(Collectors.toList());

        // Verify the collected values
        assertThat(collected).hasSize(expected.size());
        for (EntityNode node : expected) {
            assertThat(collected).contains(node);
        }
    }
}
