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
package org.candlepin.dto.rules.v1;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.candlepin.dto.AbstractDTOTest;

import org.junit.jupiter.api.Test;

import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Test suite for the ConsumerDTO class
 */
public class ConsumerDTOTest extends AbstractDTOTest<ConsumerDTO> {


    protected Map<String, Object> values;
    protected OwnerDTOTest ownerDTOTest = new OwnerDTOTest();

    public ConsumerDTOTest() {
        super(ConsumerDTO.class);

        ConsumerTypeDTO type = new ConsumerTypeDTO();
        type.setLabel("type_label");
        type.setManifest(true);

        Map<String, String> facts = new HashMap<>();
        for (int i = 0; i < 5; ++i) {
            facts.put("fact-" + i, "value-" + i);
        }

        Set<String> installedProducts = new HashSet<>();
        for (int i = 0; i < 5; ++i) {
            installedProducts.add("cip-" + i);
        }

        Set<String> capabilityDTOS = new HashSet<>();
        for (int i = 0; i < 5; ++i) {
            capabilityDTOS.add("capability-" + i);
        }

        Set<String> addOns = new HashSet<>();
        for (int i = 0; i < 5; ++i) {
            addOns.add("Add-On-" + i);
        }

        this.values = new HashMap<>();
        this.values.put("Uuid", "test-uuid");
        this.values.put("Username", "test-user-name");
        this.values.put("ServiceLevel", "test-service-level");
        this.values.put("Usage", "test-usage");
        this.values.put("Role", "test-role");
        this.values.put("AddOns", addOns);
        this.values.put("Owner", this.ownerDTOTest.getPopulatedDTOInstance());
        this.values.put("Facts", facts);
        this.values.put("InstalledProducts", installedProducts);
        this.values.put("Capabilities", capabilityDTOS);
        this.values.put("Type", type);
        this.values.put("Created", new Date());
        this.values.put("Updated", new Date());

        this.values.put("addInstalledProduct", "product-id-to-add");
        this.values.put("removeInstalledProduct", "product-id-to-remove");
        this.values.put("ServiceType", "test-service-type");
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
    void addNullToInstalledProducts() {
        ConsumerDTO dto = new ConsumerDTO();
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> dto.addInstalledProduct(null));
    }

    @Test
    void removeNullFromInstalledProducts() {
        ConsumerDTO dto = new ConsumerDTO();
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> dto.removeInstalledProduct(null));
    }

    @Test
    void addToEmptyInstalledProductCollection() {
        ConsumerDTO dto = new ConsumerDTO();
        assertThat(dto.addInstalledProduct("product-id-to-add")).isTrue();

        assertThat(dto.getInstalledProducts()).hasSize(1);
        assertThat(dto.getInstalledProducts().iterator().next()).isEqualTo("product-id-to-add");
    }

    @Test
    void addDuplicateToInstalledProductCollection() {
        ConsumerDTO dto = new ConsumerDTO();
        assertThat(dto.addInstalledProduct("product-id-to-add")).isTrue();

        assertThat(dto.getInstalledProducts()).hasSize(1);
        assertThat(dto.getInstalledProducts().iterator().next()).isEqualTo("product-id-to-add");

        assertThat(dto.addInstalledProduct("product-id-to-add")).isFalse();
        assertThat(dto.getInstalledProducts()).hasSize(1);
        assertThat(dto.getInstalledProducts().iterator().next()).isEqualTo("product-id-to-add");
    }

    @Test
    void removeFromInstalledProductCollectionWhenPresent() {
        ConsumerDTO dto = new ConsumerDTO();
        assertThat(dto.addInstalledProduct("product-id-to-remove")).isTrue();

        assertThat(dto.getInstalledProducts()).hasSize(1);
        assertThat(dto.getInstalledProducts().iterator().next()).isEqualTo("product-id-to-remove");

        assertThat(dto.removeInstalledProduct("product-id-to-remove")).isTrue();
        assertThat(dto.getInstalledProducts()).isEmpty();
    }

    @Test
    void removeFromInstalledProductCollectionWhenAbsent() {
        ConsumerDTO dto = new ConsumerDTO();
        assertThat(dto.addInstalledProduct("product-id-to-remove")).isTrue();

        assertThat(dto.removeInstalledProduct("DNE")).isFalse();

        assertThat(dto.getInstalledProducts()).hasSize(1);
        assertThat(dto.getInstalledProducts().iterator().next()).isEqualTo("product-id-to-remove");
    }
}
