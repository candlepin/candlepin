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
package org.candlepin.controller.refresher.builders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import org.candlepin.controller.refresher.mappers.EntityMapper;
import org.candlepin.controller.refresher.mappers.NodeMapper;
import org.candlepin.controller.refresher.mappers.ProductMapper;
import org.candlepin.controller.refresher.nodes.EntityNode;
import org.candlepin.model.AbstractHibernateObject;
import org.candlepin.model.Content;
import org.candlepin.model.Owner;
import org.candlepin.model.Product;
import org.candlepin.service.model.ServiceAdapterModel;
import org.candlepin.test.TestUtil;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;


/**
 * Test suite for the NodeFactory class
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class NodeFactoryTest {

    private EntityNode mockEntityNode(Owner owner, Class<? extends AbstractHibernateObject> cls, String id) {
        EntityNode node = mock(EntityNode.class);

        AbstractHibernateObject existing = mock(cls);
        ServiceAdapterModel imported = mock(ServiceAdapterModel.class);

        doReturn(owner).when(node).getOwner();
        doReturn(cls).when(node).getEntityClass();
        doReturn(id).when(node).getEntityId();

        doReturn(id).when(existing).getId();

        doReturn(existing).when(node).getExistingEntity();
        doReturn(imported).when(node).getImportedEntity();

        return node;
    }

    private NodeBuilder mockNodeBuilder(Class cls) {
        NodeBuilder builder = mock(NodeBuilder.class);

        doReturn(cls).when(builder).getEntityClass();

        doAnswer(iom -> {
            Owner owner = (Owner) iom.getArguments()[2];
            String id = (String) iom.getArguments()[3];

            return mockEntityNode(owner, cls, id);
        }).when(builder).buildNode(Mockito.any(NodeFactory.class), Mockito.any(EntityMapper.class),
            Mockito.any(Owner.class), anyString());

        return builder;
    }

    @Test
    void addBuilder() {
        NodeBuilder builder = mock(NodeBuilder.class);

        NodeFactory factory = new NodeFactory();
        NodeFactory output = factory.addBuilder(builder);

        assertThat(output).isNotNull();
        assertThat(output).isEqualTo(factory);
    }

    @Test
    void addBuilderRejectsNullBuilders() {
        NodeFactory factory = new NodeFactory();
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> factory.addBuilder(null));
    }

    @Test
    void setNodeMapper() {
        NodeMapper mapper = mock(NodeMapper.class);

        NodeFactory factory = new NodeFactory();
        NodeFactory output = factory.setNodeMapper(mapper);

        assertThat(output).isNotNull();
        assertThat(output).isEqualTo(factory);
    }

    @Test
    void setNodeMapperRejectsNullMappers() {
        NodeFactory factory = new NodeFactory();
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> factory.setNodeMapper(null));
    }

    @Test
    void buildNode() {
        Owner owner = TestUtil.createOwner();
        Class cls = Product.class;
        String id = "test_id";

        NodeBuilder builder = this.mockNodeBuilder(cls);
        NodeMapper nodeMapper = new NodeMapper();
        EntityMapper entityMapper = new ProductMapper();

        NodeFactory factory = new NodeFactory()
            .setNodeMapper(nodeMapper)
            .addMapper(entityMapper)
            .addBuilder(builder);

        EntityNode output = factory.buildNode(owner, cls, id);

        // Verify the node isn't null and came from our builder
        assertThat(output).isNotNull();
        verify(builder, times(1)).buildNode(eq(factory), eq(entityMapper), eq(owner), eq(id));

        // Verify that it was persisted in the node mapper
        EntityNode mapped = nodeMapper.getNode(cls, id);

        assertThat(mapped).isNotNull();
        assertThat(mapped).isEqualTo(output);
    }

    @Test
    void buildNodeUsesMapperCache() {
        Owner owner = TestUtil.createOwner();
        Class cls = Product.class;
        String id = "test_id";

        NodeBuilder builder = this.mockNodeBuilder(cls);
        EntityNode node = this.mockEntityNode(owner, cls, id);

        NodeMapper mapper = new NodeMapper();
        mapper.addNode(node);

        NodeFactory factory = new NodeFactory()
            .setNodeMapper(mapper)
            .addBuilder(builder);

        EntityNode output = factory.buildNode(owner, cls, id);

        // Verify the node isn't null and came from our mapper
        assertThat(output).isNotNull();
        assertThat(output).isSameAs(node);

        verify(builder, never()).buildNode(eq(factory), Mockito.any(EntityMapper.class), eq(owner), eq(id));
    }

    @Test
    void buildNodeRequiresMapper() {
        Owner owner = TestUtil.createOwner();
        Class cls = Product.class;
        String id = "test_id";

        NodeFactory factory = new NodeFactory();
        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> factory.buildNode(owner, cls, id));
    }

    @Test
    void buildNodeRequiresBuilder() {
        Owner owner = TestUtil.createOwner();
        Class cls = Product.class;
        String id = "test_id";

        NodeMapper mapper = mock(NodeMapper.class);

        NodeFactory factory = new NodeFactory()
            .setNodeMapper(mapper);

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> factory.buildNode(owner, cls, id));
    }

    @Test
    void buildNodeRequiresBuilderForEntityClass() {
        Owner owner = TestUtil.createOwner();
        Class cls = Product.class;
        String id = "test_id";

        NodeMapper mapper = mock(NodeMapper.class);
        NodeBuilder builder = mock(NodeBuilder.class);

        doReturn(Content.class).when(builder).getEntityClass();

        NodeFactory factory = new NodeFactory()
            .setNodeMapper(mapper)
            .addBuilder(builder);

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> factory.buildNode(owner, cls, id));
        verify(builder, never()).buildNode(Mockito.any(NodeFactory.class), Mockito.any(EntityMapper.class),
            Mockito.any(Owner.class), anyString());
    }

    @Test
    void buildNodeRequiresBuildersToReturnValidNode() {
        Owner owner = TestUtil.createOwner();
        Class cls = Product.class;
        String id = "test_id";

        NodeMapper nodeMapper = mock(NodeMapper.class);
        EntityMapper entityMapper = new ProductMapper();
        NodeBuilder builder = mock(NodeBuilder.class);

        doReturn(Product.class).when(builder).getEntityClass();

        NodeFactory factory = new NodeFactory()
            .setNodeMapper(nodeMapper)
            .addMapper(entityMapper)
            .addBuilder(builder);

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> factory.buildNode(owner, cls, id));
        verify(builder, times(1)).buildNode(eq(factory), eq(entityMapper), eq(owner), eq(id));
    }

}
