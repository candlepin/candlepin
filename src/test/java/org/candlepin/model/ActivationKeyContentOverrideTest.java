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

import org.candlepin.model.activationkeys.ActivationKey;
import org.candlepin.model.activationkeys.ActivationKeyContentOverride;

import org.junit.jupiter.api.Test;


/**
 * Test suite for the ActivationKeyContentOverride class
 */
class ActivationKeyContentOverrideTest extends ContentOverrideTest<ActivationKeyContentOverride> {

    /**
     * {@inheritDoc}
     */
    @Override
    protected ActivationKeyContentOverride getTestInstance() {
        return new ActivationKeyContentOverride();
    }

    @Test
    void getSetKey() {
        ActivationKey key = new ActivationKey();
        ActivationKeyContentOverride override = this.getTestInstance();

        // The getParent method is synonymous with fetching the key for AKContentOverrides
        assertThat(override.getKey()).isNull();
        assertThat(override.getParent()).isNull();

        ActivationKeyContentOverride output = override.setKey(key);
        assertThat(output).isSameAs(override);

        assertThat(output.getKey()).isEqualTo(key);
        assertThat(output.getParent()).isEqualTo(key);
    }

    @Test
    void getSetNullKey() {
        ActivationKeyContentOverride override = this.getTestInstance();

        // The getParent method is synonymous with fetching the key for AKContentOverrides
        assertThat(override.getKey()).isNull();
        assertThat(override.getParent()).isNull();

        ActivationKeyContentOverride output = override.setKey(null);
        assertThat(output).isSameAs(override);

        assertThat(output.getKey()).isNull();
        assertThat(output.getParent()).isNull();
    }

    @Test
    void getSetParent() {
        ActivationKey key = new ActivationKey();
        ActivationKeyContentOverride override = this.getTestInstance();

        // The getParent method is synonymous with fetching the key for AKContentOverrides
        assertThat(override.getParent()).isNull();
        assertThat(override.getKey()).isNull();

        ActivationKeyContentOverride output = override.setParent(key);
        assertThat(output).isSameAs(override);

        assertThat(output.getParent()).isEqualTo(key);
        assertThat(output.getKey()).isEqualTo(key);
    }

    @Test
    void getSetNullParent() {
        ActivationKeyContentOverride override = this.getTestInstance();

        // The getParent method is synonymous with fetching the key for AKContentOverrides
        assertThat(override.getParent()).isNull();
        assertThat(override.getKey()).isNull();

        ActivationKeyContentOverride output = override.setParent(null);
        assertThat(output).isSameAs(override);

        assertThat(output.getParent()).isNull();
        assertThat(output.getKey()).isNull();
    }

    @Test
    void buildConsumerContentOverride() {
        String name = "test_name";
        String label = "test_label";
        String value = "test_value";

        Consumer consumer = new Consumer();

        ActivationKeyContentOverride akco = new ActivationKeyContentOverride()
            .setId("test_id")
            .setName(name)
            .setContentLabel(label)
            .setValue(value);

        ConsumerContentOverride cco = akco.buildConsumerContentOverride(consumer);

        assertThat(cco).isNotNull();
        assertThat(cco.getConsumer()).isEqualTo(consumer);
        assertThat(cco.getParent()).isEqualTo(consumer);
        assertThat(cco.getId()).isNull();
        assertThat(cco.getName()).isEqualTo(name);
        assertThat(cco.getContentLabel()).isEqualTo(label);
        assertThat(cco.getValue()).isEqualTo(value);

        // Munge the data in the original AKCO to verify the generated CCO is not affected
        akco.setId("updated_id")
            .setName("updated_name")
            .setContentLabel("updated_label")
            .setValue("updated_value");

        assertThat(cco.getId()).isNull();
        assertThat(cco.getName()).isEqualTo(name);
        assertThat(cco.getContentLabel()).isEqualTo(label);
        assertThat(cco.getValue()).isEqualTo(value);
    }
}
