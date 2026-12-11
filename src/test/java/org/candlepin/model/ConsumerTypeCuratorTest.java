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
package org.candlepin.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.candlepin.model.ConsumerType.ConsumerTypeEnum;
import org.candlepin.test.DatabaseTestFixture;

import org.junit.jupiter.api.Test;


/**
 * Test suite for the ConsumerTypeCurator
 */
class ConsumerTypeCuratorTest extends DatabaseTestFixture {
    @Test
    void getConsumerType() {
        ConsumerType ctype = this.createConsumerType();
        Consumer consumer = new Consumer();

        consumer.setTypeId(ctype.getId());

        ConsumerType test = this.consumerTypeCurator.getConsumerType(consumer);
        assertThat(test).isSameAs(ctype);
    }

    @Test
    void getConsumerTypeRequiresConsumer() {
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> consumerTypeCurator.getConsumerType(null));
    }

    @Test
    void getConsumerTypeRequiresConsumerWithType() {
        ConsumerType ctype = this.createConsumerType();
        Consumer consumer = new Consumer();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> consumerTypeCurator.getConsumerType(consumer));
    }

    @Test
    void getConsumerTypeExpectsValidConsumerTypeId() {
        ConsumerType ctype = this.createConsumerType();
        Consumer consumer = new Consumer();

        consumer.setTypeId("bad-type-id");

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> consumerTypeCurator.getConsumerType(consumer));
    }

    @Test
    void testgetByLabel() {
        String label = "test-label";
        ConsumerType ctype = this.createConsumerType(label, false);

        ConsumerType test = this.consumerTypeCurator.getByLabel(label);
        assertThat(test).isSameAs(ctype);
    }

    @Test
    void testgetByLabelForBadLabel() {
        String label = "test-label";
        ConsumerType ctype = this.createConsumerType(label, false);

        ConsumerType test = this.consumerTypeCurator.getByLabel("bad_label");
        assertThat(test).isNull();
    }

    @Test
    void testgetByLabelExistingTypeWithCreation() {
        String label = "test-label";
        ConsumerType ctype = this.createConsumerType(label, false);

        ConsumerType test = this.consumerTypeCurator.getByLabel(label, true);
        assertThat(test).isSameAs(ctype);
    }

    @Test
    void testgetByLabelNewTypeWithCreation() {
        String label = "new-ctype";
        ConsumerType ctype = this.createConsumerType("test-type", true);

        ConsumerType test = this.consumerTypeCurator.getByLabel(label, true);
        assertThat(test).isNotNull();
        assertThat(test).isNotSameAs(ctype);

        assertThat(test.getLabel()).isEqualTo(label);
    }

    @Test
    void testgetByLabelNewTypeFromEnumWithCreation() {
        ConsumerTypeEnum cte = ConsumerTypeEnum.CANDLEPIN;
        ConsumerType ctype = this.createConsumerType("test-type", true);

        ConsumerType test = this.consumerTypeCurator.getByLabel(cte.getLabel(), true);
        assertThat(test).isNotNull();
        assertThat(test).isNotSameAs(ctype);

        assertThat(test.getLabel()).isEqualTo(cte.getLabel());
        assertThat(test.isManifest()).isEqualTo(cte.isManifest());
    }

    @Test
    void testgetByLabelWithNullLabel() {
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> consumerTypeCurator.getByLabel(null));
    }

    @Test
    void testgetByLabelWithNullLabelAndCreation() {
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> consumerTypeCurator.getByLabel(null, true));
    }

    @Test
    void testgetByLabelWithEmptyLabel() {
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> consumerTypeCurator.getByLabel(""));
    }

    @Test
    void testgetByLabelWithEmptyLabelAndCreation() {
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> consumerTypeCurator.getByLabel("", true));
    }
}
