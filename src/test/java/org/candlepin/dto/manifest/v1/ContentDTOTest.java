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

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;


/**
 * Test suite for the ContentDTO (manifest import/export) class
 */
public class ContentDTOTest extends AbstractDTOTest<ContentDTO> {

    protected Map<String, Object> values;

    public ContentDTOTest() {
        super(ContentDTO.class);

        this.values = new HashMap<>();
        this.values.put("Id", "test_value");
        this.values.put("Uuid", "test_value");
        this.values.put("MetadataExpiration", 3L);
        this.values.put("Type", "test_value");
        this.values.put("Label", "test_value");
        this.values.put("Name", "test_value");
        this.values.put("Vendor", "test_value");
        this.values.put("ContentUrl", "test_value");
        this.values.put("RequiredTags", "test_value");
        this.values.put("ReleaseVersion", "test_value");
        this.values.put("GpgUrl", "test_value");
        this.values.put("RequiredProductIds", Arrays.asList("1", "2", "3"));
        this.values.put("Arches", "test_value");
        this.values.put("Created", new Date());
        this.values.put("Updated", new Date());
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
    void addRequiredProducts() {
        ContentDTO dto = new ContentDTO();
        dto.setRequiredProductIds(Arrays.asList("1", "2"));
        assertThat(dto.getRequiredProductIds()).isEqualTo(new HashSet<>(Arrays.asList("1", "2")));

        dto.addRequiredProductId("3");
        assertThat(dto.getRequiredProductIds()).isEqualTo(new HashSet<>(Arrays.asList("1", "2", "3")));
    }

    @Test
    void addRequiredProductsNoChange() {
        ContentDTO dto = new ContentDTO();
        dto.setRequiredProductIds(Arrays.asList("1", "2"));
        assertThat(dto.getRequiredProductIds()).isEqualTo(new HashSet<>(Arrays.asList("1", "2")));

        dto.addRequiredProductId("2");
        assertThat(dto.getRequiredProductIds()).isEqualTo(new HashSet<>(Arrays.asList("1", "2")));
    }

    @Test
    void addRequiredProductsWithNullValue() {
        ContentDTO dto = new ContentDTO();
        dto.setRequiredProductIds(Arrays.asList("1", "2"));
        assertThat(dto.getRequiredProductIds()).isEqualTo(new HashSet<>(Arrays.asList("1", "2")));

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> dto.addRequiredProductId(null));
    }

    @Test
    void removeRequiredProducts() {
        ContentDTO dto = new ContentDTO();
        dto.setRequiredProductIds(Arrays.asList("1", "2"));
        assertThat(dto.getRequiredProductIds()).isEqualTo(new HashSet<>(Arrays.asList("1", "2")));

        dto.removeRequiredProductId("3");
        assertThat(dto.getRequiredProductIds()).isEqualTo(new HashSet<>(Arrays.asList("1", "2")));
    }

    @Test
    void removeRequiredProductsNoChange() {
        ContentDTO dto = new ContentDTO();
        dto.setRequiredProductIds(Arrays.asList("1", "2"));
        assertThat(dto.getRequiredProductIds()).isEqualTo(new HashSet<>(Arrays.asList("1", "2")));

        dto.removeRequiredProductId("3");
        assertThat(dto.getRequiredProductIds()).isEqualTo(new HashSet<>(Arrays.asList("1", "2")));
    }

    @Test
    void removeRequiredProductsWithNullValue() {
        ContentDTO dto = new ContentDTO();
        dto.setRequiredProductIds(Arrays.asList("1", "2"));
        assertThat(dto.getRequiredProductIds()).isEqualTo(new HashSet<>(Arrays.asList("1", "2")));

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> dto.removeRequiredProductId(null));
    }
}
