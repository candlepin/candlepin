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

import org.junit.jupiter.api.Test;

import java.util.UUID;

class DeletedConsumerTest {

    @Test
    void getSetConsumerUuid() {
        DeletedConsumer deletedConsumer = new DeletedConsumer();

        // Verify initial state is as we expect
        assertThat(deletedConsumer.getConsumerUuid()).isNull();

        String expectedConsumerUuid = UUID.randomUUID().toString();

        // Update the field, and ensure we're returning a self-ref
        DeletedConsumer out = deletedConsumer.setConsumerUuid(expectedConsumerUuid);
        assertThat(deletedConsumer).isSameAs(out);

        //Verify final state is as expected
        assertThat(deletedConsumer.getConsumerUuid()).isEqualTo(expectedConsumerUuid);
    }

    @Test
    void getSetConsumerName() {
        DeletedConsumer deletedConsumer = new DeletedConsumer();

        // Verify initial state is as we expect
        assertThat(deletedConsumer.getConsumerName()).isNull();

        String expectedConsumerName = "test-consumer-name";

        // Update the field, and ensure we're returning a self-ref
        DeletedConsumer out = deletedConsumer.setConsumerName(expectedConsumerName);
        assertThat(deletedConsumer).isSameAs(out);

        //Verify final state is as expected
        assertThat(deletedConsumer.getConsumerName()).isEqualTo(expectedConsumerName);
    }

    @Test
    void getSetOwnerId() {
        DeletedConsumer deletedConsumer = new DeletedConsumer();

        // Verify initial state is as we expect
        assertThat(deletedConsumer.getOwnerId()).isNull();

        String expectedOwnerId = "test-owner-id";

        // Update the field, and ensure we're returning a self-ref
        DeletedConsumer out = deletedConsumer.setOwnerId(expectedOwnerId);
        assertThat(deletedConsumer).isSameAs(out);

        //Verify final state is as expected
        assertThat(deletedConsumer.getOwnerId()).isEqualTo(expectedOwnerId);
    }

    @Test
    void getSetOwnerKey() {
        DeletedConsumer deletedConsumer = new DeletedConsumer();

        // Verify initial state is as we expect
        assertThat(deletedConsumer.getOwnerKey()).isNull();

        String expectedOwnerKey = "test-owner-key";

        // Update the field, and ensure we're returning a self-ref
        DeletedConsumer out = deletedConsumer.setOwnerKey(expectedOwnerKey);
        assertThat(deletedConsumer).isSameAs(out);

        //Verify final state is as expected
        assertThat(deletedConsumer.getOwnerKey()).isEqualTo(expectedOwnerKey);
    }

    @Test
    void getSetOwnerDisplayName() {
        DeletedConsumer deletedConsumer = new DeletedConsumer();

        // Verify initial state is as we expect
        assertThat(deletedConsumer.getOwnerDisplayName()).isNull();

        String expectedOwnerDisplayName = "test-owner-display-name";

        // Update the field, and ensure we're returning a self-ref
        DeletedConsumer out = deletedConsumer.setOwnerDisplayName(expectedOwnerDisplayName);
        assertThat(deletedConsumer).isSameAs(out);

        //Verify final state is as expected
        assertThat(deletedConsumer.getOwnerDisplayName()).isEqualTo(expectedOwnerDisplayName);
    }

    @Test
    void getSetPrincipalName() {
        DeletedConsumer deletedConsumer = new DeletedConsumer();

        // Verify initial state is as we expect
        assertThat(deletedConsumer.getPrincipalName()).isNull();

        String expectedPrincipalName = "test-principal-name";

        // Update the field, and ensure we're returning a self-ref
        DeletedConsumer out = deletedConsumer.setPrincipalName(expectedPrincipalName);
        assertThat(deletedConsumer).isSameAs(out);

        //Verify final state is as expected
        assertThat(deletedConsumer.getPrincipalName()).isEqualTo(expectedPrincipalName);
    }
}
