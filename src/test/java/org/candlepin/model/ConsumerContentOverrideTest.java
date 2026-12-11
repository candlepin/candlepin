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

import org.junit.jupiter.api.Test;


/**
 * Test suite for the ConsumerContentOverride class
 */
class ConsumerContentOverrideTest extends ContentOverrideTest<ConsumerContentOverride> {

    /**
     * {@inheritDoc}
     */
    @Override
    protected ConsumerContentOverride getTestInstance() {
        return new ConsumerContentOverride();
    }

    @Test
    void getSetConsumer() {
        Consumer consumer = new Consumer();
        ConsumerContentOverride override = this.getTestInstance();

        // The getParent method is synonymous with fetching the consumer for EnvContentOverrides
        assertThat(override.getConsumer()).isNull();
        assertThat(override.getParent()).isNull();

        ConsumerContentOverride output = override.setConsumer(consumer);
        assertThat(output).isSameAs(override);

        assertThat(output.getConsumer()).isEqualTo(consumer);
        assertThat(output.getParent()).isEqualTo(consumer);
    }

    @Test
    void getSetNullConsumer() {
        ConsumerContentOverride override = this.getTestInstance();

        // The getParent method is synonymous with fetching the consumer for EnvContentOverrides
        assertThat(override.getConsumer()).isNull();
        assertThat(override.getParent()).isNull();

        ConsumerContentOverride output = override.setConsumer(null);
        assertThat(output).isSameAs(override);

        assertThat(output.getConsumer()).isNull();
        assertThat(output.getParent()).isNull();
    }

}
