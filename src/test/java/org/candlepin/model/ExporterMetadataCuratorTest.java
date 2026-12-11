/*
 * Copyright (c) 2009 - 2024 Red Hat, Inc.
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
package org.candlepin.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.candlepin.test.DatabaseTestFixture;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;

import java.util.Date;


/**
 * ExporterMetadataCuratorTest
 */
class ExporterMetadataCuratorTest extends DatabaseTestFixture {

    @Test
    void creation() {
        ExporterMetadata em = new ExporterMetadata();
        em.setType(ExporterMetadata.TYPE_SYSTEM);
        em.setExported(new Date());
        assertThat(em.getId()).isNull();
        ExporterMetadata emdb = exporterMetadataCurator.create(em);
        assertThat(emdb).isNotNull();
        assertThat(emdb.getId()).isNotNull();
        assertThat(emdb.getOwner()).isNull();
    }

    @Test
    void lookup() {
        ExporterMetadata em = new ExporterMetadata();
        em.setType(ExporterMetadata.TYPE_SYSTEM);
        em.setExported(new Date());
        assertThat(em.getId()).isNull();
        ExporterMetadata emdb = exporterMetadataCurator.create(em);
        ExporterMetadata emfound = exporterMetadataCurator.get(emdb.getId());
        assertThat(emfound).isNotNull();
        assertThat(emfound.getId()).isNotNull();
        assertThat(emfound.getId()).isEqualTo(emdb.getId());
    }

    @ParameterizedTest
    @NullAndEmptySource
    void getByTypeWithInvalidType(String type) {
        assertThat(exporterMetadataCurator.getByType(type)).isNull();
    }

    @Test
    void getByType() {
        ExporterMetadata em = new ExporterMetadata();
        em.setType(ExporterMetadata.TYPE_SYSTEM);
        em.setExported(new Date());
        assertThat(em.getId()).isNull();
        ExporterMetadata emdb = exporterMetadataCurator.create(em);

        assertThat(exporterMetadataCurator.getByType(ExporterMetadata.TYPE_PER_USER)).isNull();
        assertThat(exporterMetadataCurator.getByType(ExporterMetadata.TYPE_SYSTEM)).isEqualTo(emdb);
    }

    @Test
    void setOwner() {
        ExporterMetadata em = new ExporterMetadata();
        em.setType(ExporterMetadata.TYPE_PER_USER);
        em.setExported(new Date());
        em.setOwner(createOwner());
        ExporterMetadata emdb = exporterMetadataCurator.create(em);
        assertThat(emdb).isNotNull();
        assertThat(emdb.getOwner()).isNotNull();
        assertThat(emdb.getOwner().getId()).isNotNull();
    }

    @ParameterizedTest
    @NullAndEmptySource
    void getByTypeAndOwnerWithInvalidType(String type) {
        Owner owner = createOwner();
        assertThat(exporterMetadataCurator.getByTypeAndOwner(type, owner)).isNull();
    }

    @Test
    void getByTypeAndOwnerWithNullOwner() {
        assertThat(exporterMetadataCurator.getByTypeAndOwner(ExporterMetadata.TYPE_PER_USER, null)).isNull();
    }

    @Test
    void getByTypeAndOwner() {
        ExporterMetadata em = new ExporterMetadata();
        Owner owner = createOwner();
        em.setType(ExporterMetadata.TYPE_PER_USER);
        em.setExported(new Date());
        em.setOwner(owner);
        ExporterMetadata emdb = exporterMetadataCurator.create(em);

        ExporterMetadata differentTypeMetadata = new ExporterMetadata();
        differentTypeMetadata.setType(ExporterMetadata.TYPE_SYSTEM);
        differentTypeMetadata.setExported(new Date());
        differentTypeMetadata.setOwner(owner);
        exporterMetadataCurator.create(em);

        assertThat(exporterMetadataCurator.getByTypeAndOwner(
            ExporterMetadata.TYPE_PER_USER, owner)).isEqualTo(emdb);

        // Owner with no exporter metadata
        Owner owner2 = createOwner();
        assertThat(exporterMetadataCurator
            .getByTypeAndOwner(ExporterMetadata.TYPE_PER_USER, owner2)).isNull();
    }
}
