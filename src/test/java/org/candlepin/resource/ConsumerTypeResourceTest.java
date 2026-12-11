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
package org.candlepin.resource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.candlepin.dto.api.server.v1.ConsumerTypeDTO;
import org.candlepin.exceptions.BadRequestException;
import org.candlepin.exceptions.NotFoundException;
import org.candlepin.model.ConsumerType;
import org.candlepin.test.DatabaseTestFixture;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


/**
 * ConsumerTypeResourceTest
 */
class ConsumerTypeResourceTest extends DatabaseTestFixture {
    private ConsumerTypeResource consumerTypeResource;

    private ConsumerType testType;

    @BeforeEach
    void setup() {
        consumerTypeResource = injector.getInstance(ConsumerTypeResource.class);
        this.testType = new ConsumerType();
        this.testType.setLabel("test_type-" + System.currentTimeMillis());
        this.testType.setManifest(true);

        this.testType = this.consumerTypeCurator.create(this.testType);

        this.consumerTypeCurator.flush();
        this.consumerTypeCurator.clear();
    }

    @Test
    void retrieveType() {
        ConsumerTypeDTO output = this.consumerTypeResource.getConsumerType(this.testType.getId());

        assertThat(output).isNotNull();
        assertThat(output.getLabel()).isEqualTo(this.testType.getLabel());
        assertThat(output.getManifest()).isEqualTo(this.testType.isManifest());
    }

    @Test
    void retrieveTypeWithBadId() {
        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> this.consumerTypeResource.getConsumerType("some bad id"));
    }

    @Test
    void retrieveTypeWithNullId() {
        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> this.consumerTypeResource.getConsumerType(null));
    }

    @Test
    void createType() {
        String label = "test_label";
        ConsumerType existing = this.consumerTypeCurator.getByLabel(label);

        // Verify it doesn't exist already
        assertThat(existing).isNull();

        ConsumerTypeDTO dto = new ConsumerTypeDTO();
        dto.setLabel(label);
        dto.setManifest(true);

        // Create the type with our DTO
        ConsumerTypeDTO output = this.consumerTypeResource.createConsumerType(dto);
        assertThat(output).isNotNull();
        assertThat(output.getLabel()).isEqualTo(dto.getLabel());
        assertThat(output.getManifest()).isEqualTo(dto.getManifest());

        // Flush & clear DB state
        this.consumerTypeCurator.flush();
        this.consumerTypeCurator.clear();

        // Ensure the type actually hit the DB
        existing = this.consumerTypeCurator.getByLabel(label);
        assertThat(existing).isNotNull();
        assertThat(existing.getLabel()).isEqualTo(dto.getLabel());
        assertThat(existing.isManifest()).isEqualTo(dto.getManifest());
    }

    @Test
    void createTypeWithBadData() {
        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> this.consumerTypeResource.createConsumerType(new ConsumerTypeDTO()));
    }

    @Test
    void updateTypeUpdatesLabelButNotManifest() {
        String label = "updated_label";
        boolean manifest = this.testType.isManifest();

        ConsumerTypeDTO dto = new ConsumerTypeDTO();
        dto.setId(this.testType.getId());
        dto.setLabel(label);

        // Update the type with our DTO
        ConsumerTypeDTO output = this.consumerTypeResource.updateConsumerType(dto.getId(), dto);
        assertThat(output).isNotNull();
        assertThat(output.getLabel()).isEqualTo(dto.getLabel());
        assertThat(output.getManifest()).isEqualTo(manifest);

        // Flush & clear DB state
        this.consumerTypeCurator.flush();
        this.consumerTypeCurator.clear();

        // Ensure the update actually hit the DB
        ConsumerType existing = this.consumerTypeCurator.getByLabel(label);
        assertThat(existing).isNotNull();
        assertThat(existing.getLabel()).isEqualTo(dto.getLabel());
        assertThat(existing.isManifest()).isEqualTo(manifest);
    }

    @Test
    void updateTypeUpdatesManifestButNotLabel() {
        String label = this.testType.getLabel();
        boolean manifest = !this.testType.isManifest();

        ConsumerTypeDTO dto = new ConsumerTypeDTO();
        dto.setId(this.testType.getId());
        dto.setManifest(manifest);

        // Update the type with our DTO
        ConsumerTypeDTO output = this.consumerTypeResource.updateConsumerType(dto.getId(), dto);
        assertThat(output).isNotNull();
        assertThat(output.getLabel()).isEqualTo(label);
        assertThat(output.getManifest()).isEqualTo(dto.getManifest());

        // Flush & clear DB state
        this.consumerTypeCurator.flush();
        this.consumerTypeCurator.clear();

        // Ensure the update actually hit the DB
        ConsumerType existing = this.consumerTypeCurator.get(this.testType.getId());
        assertThat(existing).isNotNull();
        assertThat(existing.getLabel()).isEqualTo(label);
        assertThat(existing.isManifest()).isEqualTo(dto.getManifest());
    }

    @Test
    void updateTypeUpdatesNothing() {
        String label = this.testType.getLabel();
        boolean manifest = this.testType.isManifest();

        ConsumerTypeDTO dto = new ConsumerTypeDTO();
        dto.setId(this.testType.getId());

        // Update the type with our DTO
        ConsumerTypeDTO output = this.consumerTypeResource.updateConsumerType(dto.getId(), dto);
        assertThat(output).isNotNull();
        assertThat(output.getLabel()).isEqualTo(label);
        assertThat(output.getManifest()).isEqualTo(manifest);

        // Flush & clear DB state
        this.consumerTypeCurator.flush();
        this.consumerTypeCurator.clear();

        // Ensure the update changed nothing in the DB
        ConsumerType existing = this.consumerTypeCurator.get(this.testType.getId());
        assertThat(existing).isNotNull();
        assertThat(existing.getLabel()).isEqualTo(label);
        assertThat(existing.isManifest()).isEqualTo(manifest);
    }

    @Test
    void updateTypeWithBadId() {
        ConsumerTypeDTO dto = new ConsumerTypeDTO();
        dto.setId("some bad id");

        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> this.consumerTypeResource.updateConsumerType(dto.getId(), dto));
    }

    @Test
    void updateTypeWithNullId() {
        ConsumerTypeDTO dto = new ConsumerTypeDTO();

        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> this.consumerTypeResource.updateConsumerType(null, dto));
    }

    @Test
    void deleteType() {
        String id = this.testType.getId();
        assertThat(this.consumerTypeCurator.get(id)).isNotNull();

        this.consumerTypeResource.deleteConsumerType(id);

        // Flush & clear DB state
        this.consumerTypeCurator.flush();
        this.consumerTypeCurator.clear();

        // Verify the type no longer exists
        assertThat(this.consumerTypeCurator.get(id)).isNull();
    }

    @Test
    void deleteTypeWithBadId() {
        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> this.consumerTypeResource.deleteConsumerType("some bad id"));
    }

    @Test
    void deleteTypeWithNullId() {
        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> this.consumerTypeResource.deleteConsumerType(null));
    }

}
