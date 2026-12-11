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
package org.candlepin.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.candlepin.model.ModelEntity;

import org.junit.jupiter.api.Test;


class SimpleModelTranslatorTest {

    private static class TestDTOSubclass extends TestDTO {
        // No additional functionality necessary
    }

    private interface TestModelEntity extends ModelEntity {
        // Intentionally left empty
    }

    private interface TestModelEntityB extends ModelEntity {
        // Intentionally left empty
    }

    /**
     * Test ObjectTranslator to use for testing translation functionality
     */
    private static class TestTranslator implements ObjectTranslator<Object, TestDTO> {
        public TestDTO translate(Object source) {
            return this.translate(null, source);
        }

        public TestDTO translate(ModelTranslator modelTranslator, Object source) {
            return new TestDTO(modelTranslator, this, source);
        }

        public TestDTO populate(Object source, TestDTO dest) {
            return this.populate(null, source, dest);
        }

        public TestDTO populate(ModelTranslator modelTranslator, Object source, TestDTO dest) {
            if (dest == null) {
                throw new IllegalArgumentException("dest is null");
            }

            dest.setModelTranslator(modelTranslator);
            dest.setObjectTranslator(this);
            dest.setSourceObject(source);

            return dest;
        }
    }


    @Test
    void registerNewTranslator() {
        ModelTranslator modelTranslator = new SimpleModelTranslator();
        ObjectTranslator translator = new TestTranslator();
        ObjectTranslator output;

        output = modelTranslator.getTranslator(ModelEntity.class, TestDTO.class);
        assertThat(output).isNull();

        output = modelTranslator.registerTranslator(translator, ModelEntity.class, TestDTO.class);
        assertThat(output).isNull();

        output = modelTranslator.getTranslator(ModelEntity.class, TestDTO.class);
        assertThat(translator).isSameAs(output);
    }

    @Test
    void replaceExistingTranslator() {
        ModelTranslator modelTranslator = new SimpleModelTranslator();
        ObjectTranslator translator1 = new TestTranslator();
        ObjectTranslator translator2 = new TestTranslator();
        ObjectTranslator output;

        output = modelTranslator.registerTranslator(translator1, ModelEntity.class, TestDTO.class);
        assertThat(output).isNull();

        output = modelTranslator.getTranslator(ModelEntity.class, TestDTO.class);
        assertThat(translator1).isSameAs(output);

        output = modelTranslator.registerTranslator(translator2, ModelEntity.class, TestDTO.class);
        assertThat(translator1).isSameAs(output);

        output = modelTranslator.getTranslator(ModelEntity.class, TestDTO.class);
        assertThat(translator2).isSameAs(output);
    }

    @Test
    void registerMultipleTranslators() {
        ModelTranslator modelTranslator = new SimpleModelTranslator();
        ObjectTranslator translator1 = new TestTranslator();
        ObjectTranslator translator2 = new TestTranslator();
        ObjectTranslator output;

        output = modelTranslator.getTranslator(ModelEntity.class, TestDTO.class);
        assertThat(output).isNull();

        output = modelTranslator.getTranslator(TestModelEntity.class, TestDTO.class);
        assertThat(output).isNull();

        // Register first translator & check state
        output = modelTranslator.registerTranslator(translator1, ModelEntity.class, TestDTO.class);
        assertThat(output).isNull();

        output = modelTranslator.getTranslator(ModelEntity.class, TestDTO.class);
        assertThat(translator1).isSameAs(output);

        output = modelTranslator.getTranslator(TestModelEntity.class, TestDTO.class);
        assertThat(output).isNull();

        // Register second translator & check state
        output = modelTranslator.registerTranslator(translator2, TestModelEntity.class, TestDTO.class);
        assertThat(output).isNull();

        output = modelTranslator.getTranslator(ModelEntity.class, TestDTO.class);
        assertThat(translator1).isSameAs(output);

        output = modelTranslator.getTranslator(TestModelEntity.class, TestDTO.class);
        assertThat(translator2).isSameAs(output);
    }

    @Test
    void unregisterTranslatorByClass() {
        ModelTranslator modelTranslator = new SimpleModelTranslator();
        ObjectTranslator translator = new TestTranslator();
        ObjectTranslator output;

        output = modelTranslator.registerTranslator(translator, ModelEntity.class, TestDTO.class);
        assertThat(output).isNull();

        output = modelTranslator.getTranslator(ModelEntity.class, TestDTO.class);
        assertThat(translator).isSameAs(output);

        output = modelTranslator.unregisterTranslator(ModelEntity.class, TestDTO.class);
        assertThat(translator).isSameAs(output);

        output = modelTranslator.getTranslator(ModelEntity.class, TestDTO.class);
        assertThat(output).isNull();
    }

    @Test
    void unregisterByClassNonexistentTranslator() {
        ModelTranslator modelTranslator = new SimpleModelTranslator();
        ObjectTranslator output;

        output = modelTranslator.getTranslator(ModelEntity.class, TestDTO.class);
        assertThat(output).isNull();

        // Note that this is not an error case!
        output = modelTranslator.unregisterTranslator(ModelEntity.class, TestDTO.class);
        assertThat(output).isNull();

        output = modelTranslator.getTranslator(ModelEntity.class, TestDTO.class);
        assertThat(output).isNull();
    }

    @Test
    void unregisterTranslatorByClassWrongMapping() {
        ModelTranslator modelTranslator = new SimpleModelTranslator();
        ObjectTranslator translator = new TestTranslator();
        ObjectTranslator output;

        output = modelTranslator.registerTranslator(translator, ModelEntity.class, TestDTO.class);
        assertThat(output).isNull();

        output = modelTranslator.getTranslator(ModelEntity.class, TestDTO.class);
        assertThat(translator).isSameAs(output);

        output = modelTranslator.unregisterTranslator(ModelEntity.class, TestDTOSubclass.class);
        assertThat(output).isNull();

        output = modelTranslator.getTranslator(ModelEntity.class, TestDTO.class);
        assertThat(translator).isSameAs(output);
    }

    @Test
    void unregisterTranslatorByInstance() {
        ModelTranslator modelTranslator = new SimpleModelTranslator();
        ObjectTranslator translator = new TestTranslator();
        ObjectTranslator output;

        output = modelTranslator.registerTranslator(translator, ModelEntity.class, TestDTO.class);
        assertThat(output).isNull();

        output = modelTranslator.getTranslator(ModelEntity.class, TestDTO.class);
        assertThat(translator).isSameAs(output);

        int count = modelTranslator.unregisterTranslator(translator);
        assertThat(count).isOne();

        output = modelTranslator.getTranslator(ModelEntity.class, TestDTO.class);
        assertThat(output).isNull();
    }

    @Test
    void unregisterTranslatorFromMultipleMappingsByInstance() {
        ModelTranslator modelTranslator = new SimpleModelTranslator();
        ObjectTranslator translator = new TestTranslator();
        ObjectTranslator output;

        output = modelTranslator.registerTranslator(translator, ModelEntity.class, TestDTO.class);
        assertThat(output).isNull();

        output = modelTranslator.registerTranslator(translator, ModelEntity.class, TestDTOSubclass.class);
        assertThat(output).isNull();

        output = modelTranslator.getTranslator(ModelEntity.class, TestDTO.class);
        assertThat(translator).isSameAs(output);

        output = modelTranslator.getTranslator(ModelEntity.class, TestDTOSubclass.class);
        assertThat(translator).isSameAs(output);

        int count = modelTranslator.unregisterTranslator(translator);
        assertThat(count).isEqualTo(2);

        output = modelTranslator.getTranslator(ModelEntity.class, TestDTO.class);
        assertThat(output).isNull();

        output = modelTranslator.getTranslator(ModelEntity.class, TestDTOSubclass.class);
        assertThat(output).isNull();
    }

    @Test
    void unregisterByInstanceNonexistentTranslator() {
        ModelTranslator modelTranslator = new SimpleModelTranslator();
        ObjectTranslator translator = new TestTranslator();
        ObjectTranslator output;

        output = modelTranslator.getTranslator(ModelEntity.class, TestDTO.class);
        assertThat(output).isNull();

        // Note that this is not an error case!
        int count = modelTranslator.unregisterTranslator(translator);
        assertThat(count).isZero();

        output = modelTranslator.getTranslator(ModelEntity.class, TestDTO.class);
        assertThat(output).isNull();
    }

    @Test
    void translateWithTranslator() {
        ModelTranslator modelTranslator = new SimpleModelTranslator();
        ObjectTranslator translator = new TestTranslator();
        ObjectTranslator output;

        output = modelTranslator.registerTranslator(translator, ModelEntity.class, TestDTO.class);
        assertThat(output).isNull();

        ModelEntity entity = new TestModelEntity() {};
        TestDTO dto = modelTranslator.translate(entity, TestDTO.class);

        assertThat(dto).isNotNull();
        assertThat(dto.getModelTranslator()).isSameAs(modelTranslator);
        assertThat(dto.getObjectTranslator()).isSameAs(translator);
        assertThat(dto.getSourceObject()).isSameAs(entity);
    }

    @Test
    void translateWithoutTranslator() {
        ModelTranslator modelTranslator = new SimpleModelTranslator();

        ModelEntity entity = new TestModelEntity() {};
        assertThatExceptionOfType(TranslationException.class).isThrownBy(() -> modelTranslator.translate(entity, TestDTO.class));
    }

    @Test
    void translateWithWrongTranslator() {
        ModelTranslator modelTranslator = new SimpleModelTranslator();
        ObjectTranslator translator = new TestTranslator();

        ObjectTranslator output;

        output = modelTranslator.registerTranslator(translator, TestModelEntityB.class, TestDTO.class);
        assertThat(output).isNull();

        ModelEntity entity = new TestModelEntity() {};
        assertThatExceptionOfType(TranslationException.class).isThrownBy(() -> modelTranslator.translate(entity, TestDTO.class));
    }

    @Test
    void translateUsingNearestTranslator() {
        ModelTranslator modelTranslator = new SimpleModelTranslator();
        ObjectTranslator translator1 = new TestTranslator();
        ObjectTranslator translator2 = new TestTranslator();
        ObjectTranslator translator3 = new TestTranslator();

        modelTranslator.registerTranslator(translator1, TestModelEntity.class, TestDTO.class);
        modelTranslator.registerTranslator(translator2, ModelEntity.class, TestDTO.class);
        modelTranslator.registerTranslator(translator3, TestModelEntityB.class, TestDTO.class);

        ModelEntity entity = new TestModelEntity() {};
        TestDTO dto = modelTranslator.translate(entity, TestDTO.class);

        assertThat(dto).isNotNull();
        assertThat(dto.getModelTranslator()).isSameAs(modelTranslator);
        assertThat(dto.getObjectTranslator()).isSameAs(translator1);
        assertThat(dto.getSourceObject()).isSameAs(entity);
    }

}
