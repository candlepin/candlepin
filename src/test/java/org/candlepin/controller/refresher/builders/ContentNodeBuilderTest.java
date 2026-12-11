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
import static org.mockito.Mockito.mock;

import org.candlepin.controller.refresher.mappers.ContentMapper;
import org.candlepin.controller.refresher.nodes.EntityNode;
import org.candlepin.model.Content;
import org.candlepin.model.Owner;
import org.candlepin.service.model.ContentInfo;
import org.candlepin.test.TestUtil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;


/**
 * Test suite for the ContentNodeBuilder class
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ContentNodeBuilderTest {

    private NodeFactory mockNodeFactory;
    private ContentMapper contentMapper;

    @BeforeEach
    void init() throws Exception {
        this.mockNodeFactory = mock(NodeFactory.class);
        this.contentMapper = new ContentMapper();
    }

    private ContentNodeBuilder buildNodeBuilder() {
        return new ContentNodeBuilder();
    }

    @Test
    void getEntityClass() {
        ContentNodeBuilder builder = this.buildNodeBuilder();

        Class output = builder.getEntityClass();

        assertThat(output)
                .isNotNull()
                .isEqualTo(Content.class);
    }

    @Test
    void buildNodeForCreation() {
        String id = "test_id";

        Owner owner = TestUtil.createOwner();
        Content existing = TestUtil.createContent(id, "existing");
        ContentInfo imported = TestUtil.createContent(id, "imported");

        this.contentMapper.addImportedEntity(imported);

        ContentNodeBuilder builder = this.buildNodeBuilder();
        EntityNode<Content, ContentInfo> output = builder.buildNode(this.mockNodeFactory, this.contentMapper,
            owner, id);

        assertThat(output).isNotNull();
        assertThat(output.getEntityId()).isEqualTo(id);
        assertThat(output.getOwner()).isEqualTo(owner);

        // The entity class on the node and builder should be the same, non-null value
        assertThat(output.getEntityClass()).isNotNull();
        assertThat(output.getEntityClass()).isEqualTo(builder.getEntityClass());

        // A node for creation should have a null existing entity, and a non-null imported entity,
        // and no updated entity should be created yet
        assertThat(output.getExistingEntity()).isNull();
        assertThat(output.getImportedEntity()).isEqualTo(imported);

        // Content does not have any children, and we do not have parents in this context
        assertThat(output.getParentNodes()).isNotNull();
        assertThat(output.getParentNodes().count()).isZero();

        assertThat(output.getChildrenNodes()).isNotNull();
        assertThat(output.getChildrenNodes().count()).isZero();

        // Its pseudo-state getters should match our expectations
        assertThat(output.isRootNode()).isTrue();
        assertThat(output.isLeafNode()).isTrue();
    }

    @Test
    void buildNodeForUpdate() {
        String id = "test_id";

        Owner owner = TestUtil.createOwner();
        Content existing = TestUtil.createContent(id, "existing");
        ContentInfo imported = TestUtil.createContent(id, "imported");

        this.contentMapper.addExistingEntity(existing);
        this.contentMapper.addImportedEntity(imported);

        ContentNodeBuilder builder = this.buildNodeBuilder();
        EntityNode<Content, ContentInfo> output = builder.buildNode(this.mockNodeFactory, this.contentMapper,
            owner, id);

        assertThat(output).isNotNull();
        assertThat(output.getEntityId()).isEqualTo(id);
        assertThat(output.getOwner()).isEqualTo(owner);

        // The entity class on the node and builder should be the same, non-null value
        assertThat(output.getEntityClass()).isNotNull();
        assertThat(output.getEntityClass()).isEqualTo(builder.getEntityClass());

        // A node for creation should have a null existing entity, and a non-null imported entity,
        // and no updated entity should be created yet
        assertThat(output.getExistingEntity()).isEqualTo(existing);
        assertThat(output.getImportedEntity()).isEqualTo(imported);

        // Content does not have any children, and we do not have parents in this context
        assertThat(output.getParentNodes()).isNotNull();
        assertThat(output.getParentNodes().count()).isZero();

        assertThat(output.getChildrenNodes()).isNotNull();
        assertThat(output.getChildrenNodes().count()).isZero();

        // Its pseudo-state getters should match our expectations
        assertThat(output.isRootNode()).isTrue();
        assertThat(output.isLeafNode()).isTrue();
    }

    @Test
    void buildNodeWithNoImport() {
        String id = "test_id";

        Owner owner = TestUtil.createOwner();
        Content existing = TestUtil.createContent(id, "existing");
        ContentInfo imported = TestUtil.createContent(id, "imported");

        this.contentMapper.addExistingEntity(existing);

        ContentNodeBuilder builder = this.buildNodeBuilder();
        EntityNode<Content, ContentInfo> output = builder.buildNode(this.mockNodeFactory, this.contentMapper,
            owner, id);

        assertThat(output).isNotNull();
        assertThat(output.getEntityId()).isEqualTo(id);
        assertThat(output.getOwner()).isEqualTo(owner);

        // The entity class on the node and builder should be the same, non-null value
        assertThat(output.getEntityClass()).isNotNull();
        assertThat(output.getEntityClass()).isEqualTo(builder.getEntityClass());

        // A node for creation should have a null existing entity, and a non-null imported entity,
        // and no updated entity should be created yet
        assertThat(output.getExistingEntity()).isEqualTo(existing);
        assertThat(output.getImportedEntity()).isNull();

        // Content does not have any children, and we do not have parents in this context
        assertThat(output.getParentNodes()).isNotNull();
        assertThat(output.getParentNodes().count()).isZero();

        assertThat(output.getChildrenNodes()).isNotNull();
        assertThat(output.getChildrenNodes().count()).isZero();

        // Its pseudo-state getters should match our expectations
        assertThat(output.isRootNode()).isTrue();
        assertThat(output.isLeafNode()).isTrue();
    }

    @Test
    void cannotBuildNodeForUnknownId() {
        String id = "test_id";

        Owner owner = TestUtil.createOwner();
        Content existing = TestUtil.createContent(id, "existing");
        ContentInfo imported = TestUtil.createContent(id, "imported");

        this.contentMapper.addExistingEntity(existing);
        this.contentMapper.addImportedEntity(imported);

        ContentNodeBuilder builder = this.buildNodeBuilder();

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() ->
            builder.buildNode(this.mockNodeFactory, this.contentMapper, owner, "invalid_id"));
    }

    @Test
    void cannotBuildNodeWithEmptyId() {
        String id = "test_id";

        Owner owner = TestUtil.createOwner();
        Content existing = TestUtil.createContent(id, "existing");
        ContentInfo imported = TestUtil.createContent(id, "imported");

        this.contentMapper.addExistingEntity(existing);
        this.contentMapper.addImportedEntity(imported);

        ContentNodeBuilder builder = this.buildNodeBuilder();

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() ->
            builder.buildNode(this.mockNodeFactory, this.contentMapper, owner, ""));
    }

    @Test
    void cannotBuildNodeWithNullId() {
        String id = "test_id";

        Owner owner = TestUtil.createOwner();
        Content existing = TestUtil.createContent(id, "existing");
        ContentInfo imported = TestUtil.createContent(id, "imported");

        this.contentMapper.addExistingEntity(existing);
        this.contentMapper.addImportedEntity(imported);

        ContentNodeBuilder builder = this.buildNodeBuilder();

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() ->
            builder.buildNode(this.mockNodeFactory, this.contentMapper, owner, null));
    }

    @Test
    void cannotBuildNodeWithNullOwner() {
        String id = "test_id";

        Owner owner = TestUtil.createOwner();
        Content existing = TestUtil.createContent(id, "existing");
        ContentInfo imported = TestUtil.createContent(id, "imported");

        this.contentMapper.addExistingEntity(existing);
        this.contentMapper.addImportedEntity(imported);

        ContentNodeBuilder builder = this.buildNodeBuilder();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() ->
            builder.buildNode(this.mockNodeFactory, this.contentMapper, null, id));
    }

}
