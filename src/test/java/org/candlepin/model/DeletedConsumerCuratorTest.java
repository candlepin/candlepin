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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.candlepin.model.ConsumerType.ConsumerTypeEnum;
import org.candlepin.model.DeletedConsumerCurator.DeletedConsumerQueryArguments;
import org.candlepin.test.DatabaseTestFixture;
import org.candlepin.test.TestUtil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;

import java.time.OffsetDateTime;
import java.util.List;



// TODO: FIXME: This entire test suite is very questionable in terms of quality. Deleted consumers on the
// whole is in a very weird/bad state, and at some point both need a major overhaul and/or refactor.

/**
 * DeletedConsumerCuratorTest
 */
public class DeletedConsumerCuratorTest extends DatabaseTestFixture {

    private OffsetDateTime twoResultsDate;
    private OffsetDateTime oneResultDate;
    private Owner owner;
    private ConsumerType ct;

    @BeforeEach
    @Override
    public void init() throws Exception {
        super.init();

        DeletedConsumer dc1 = this.deletedConsumerCurator.create(new DeletedConsumer()
            .setId("test_consumer_1")
            .setConsumerUuid("abcde")
            .setConsumerName("consumerName")
            .setOwnerId("10")
            .setOwnerKey("key")
            .setOwnerDisplayName("name"));

        Thread.sleep(5);

        // save the current time, DCs created after this will have
        // a created timestamp after this time
        this.twoResultsDate = OffsetDateTime.now(); // wtf? seriously?
        DeletedConsumer dc2 = this.deletedConsumerCurator.create(new DeletedConsumer()
            .setId("test_consumer_2")
            .setConsumerUuid("fghij")
            .setConsumerName("consumerName")
            .setOwnerId("10")
            .setOwnerKey("key")
            .setOwnerDisplayName("name"));

        Thread.sleep(5);

        this.oneResultDate = OffsetDateTime.now(); // FIXME: Sigh... this is awful. Remove this.
        DeletedConsumer dc3 = this.deletedConsumerCurator.create(new DeletedConsumer()
            .setId("test_consumer_3")
            .setConsumerUuid("klmno")
            .setConsumerName("consumerName")
            .setOwnerId("20")
            .setOwnerKey("key")
            .setOwnerDisplayName("name"));

        // Why are we creating a global owner instance *after* we go out of way to poorly fake owner data in
        // the above deleted consumer records!?
        this.owner = this.createOwner("test-owner", "Test Owner");
        this.ct = this.consumerTypeCurator.create(new ConsumerType(ConsumerTypeEnum.SYSTEM));
    }

    public void testFindByConsumerId() {
        DeletedConsumer dc1 = this.deletedConsumerCurator.create(new DeletedConsumer()
            .setId("test_consumer_1")
            .setConsumerUuid("abcde")
            .setConsumerName("consumer1")
            .setOwnerId("10")
            .setOwnerKey("owner_key-1")
            .setOwnerDisplayName("owner 1"));

        DeletedConsumer dc2 = this.deletedConsumerCurator.create(new DeletedConsumer()
            .setId("test_consumer_2")
            .setConsumerUuid("abcde")
            .setConsumerName("consumer2")
            .setOwnerId("20")
            .setOwnerKey("owner_key-2")
            .setOwnerDisplayName("owner 2"));

        DeletedConsumer deletedConsumer = this.deletedConsumerCurator.findByConsumerId(dc1.getId());
        assertThat(deletedConsumer)
            .isNotNull()
            .returns(dc1.getId(), DeletedConsumer::getId)
            .returns(dc1.getConsumerUuid(), DeletedConsumer::getConsumerUuid)
            .returns(dc1.getConsumerName(), DeletedConsumer::getConsumerName)
            .returns(dc1.getOwnerId(), DeletedConsumer::getOwnerId)
            .returns(dc1.getOwnerDisplayName(), DeletedConsumer::getOwnerDisplayName)
            .returns(dc1.getOwnerKey(), DeletedConsumer::getOwnerKey);
    }

    @Test
    void findByConsumerIdWithNonExistingDeletedConsumer() {
        assertThat(this.deletedConsumerCurator.findByConsumerId(TestUtil.randomString())).isNull();
    }

    @ParameterizedTest
    @NullAndEmptySource
    void findByConsumerIdWithInvalidConsumerUuid(String id) {
        assertThat(this.deletedConsumerCurator.findByConsumerId(id)).isNull();
    }

    @ParameterizedTest
    @NullAndEmptySource
    void findByConsumerUuidWithInvalidConsumerUuid(String uuid) {
        assertThat(this.deletedConsumerCurator.findByConsumerUuid(uuid))
            .isEmpty();
    }

    @Test
    void findByConsumerUuid() {
        String uuid = "abcde";
        List<DeletedConsumer> found = this.deletedConsumerCurator.findByConsumerUuid(uuid);

        assertThat(found)
            .isNotNull()
            .singleElement()
            .returns(uuid, DeletedConsumer::getConsumerUuid);
    }

    @Test
    void findByConsumerUuidMultipleUuidMatches() {
        String uuid = "test_uuid";

        DeletedConsumer dc1 = this.deletedConsumerCurator.create(new DeletedConsumer()
            .setId(TestUtil.randomString("test_consumer-"))
            .setConsumerUuid(uuid)
            .setConsumerName("consumer_name-1")
            .setOwnerId("test_owner-1")
            .setOwnerKey("test_owner-1")
            .setOwnerDisplayName("Test owner 1"));

        DeletedConsumer dc2 = this.deletedConsumerCurator.create(new DeletedConsumer()
            .setId(TestUtil.randomString("test_consumer-"))
            .setConsumerUuid(uuid)
            .setConsumerName("consumer_name-1")
            .setOwnerId("test_owner-1")
            .setOwnerKey("test_owner-1")
            .setOwnerDisplayName("Test owner 1"));

        DeletedConsumer dc3 = this.deletedConsumerCurator.create(new DeletedConsumer()
            .setId(TestUtil.randomString("test_consumer-"))
            .setConsumerUuid("alt_uuid")
            .setConsumerName("consumer_name-1")
            .setOwnerId("test_owner-1")
            .setOwnerKey("test_owner-1")
            .setOwnerDisplayName("Test owner 1"));

        List<DeletedConsumer> result = this.deletedConsumerCurator.findByConsumerUuid(uuid);

        assertThat(result)
            .containsExactlyInAnyOrder(dc1, dc2);
    }

    @Test
    void findByConsumerUuidWithNonExistingDeletedConsumer() {
        assertThat(this.deletedConsumerCurator.findByConsumerUuid(TestUtil.randomString()))
            .isEmpty();
    }

    @Test
    void byOwnerId() {
        List<DeletedConsumer> found = deletedConsumerCurator.findByOwnerId("10");
        assertThat(found).hasSize(2);
    }

    @Test
    void byOwner() {
        Owner o = mock(Owner.class);
        when(o.getId()).thenReturn("20");
        List<DeletedConsumer> found = deletedConsumerCurator.findByOwner(o);
        assertThat(found).hasSize(1);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void countByConsumerUuidWithInvalidUuid(String uuid) {
        assertThat(deletedConsumerCurator.countByConsumerUuid(uuid)).isZero();
    }

    @Test
    void countByConsumerUuid() {
        assertThat(deletedConsumerCurator.countByConsumerUuid("abcde")).isOne();
        assertThat(deletedConsumerCurator.countByConsumerUuid("dontfind")).isZero();
        assertThat(deletedConsumerCurator.countByConsumerUuid("fghij")).isOne();
    }

    @Test
    void findByDate() throws Exception {
        DeletedConsumerQueryArguments args = new DeletedConsumerQueryArguments();
        args.setOffset(0);
        args.setDate(twoResultsDate);
        assertThat(deletedConsumerCurator.listAll(args)).hasSize(2);
        args.setDate(oneResultDate);
        assertThat(deletedConsumerCurator.listAll(args)).hasSize(1);
        Thread.sleep(2000);
        args.setDate(OffsetDateTime.now());
        assertThat(deletedConsumerCurator.listAll(args)).hasSize(0);
    }

    @Test
    void descOrderByDate() {
        DeletedConsumerQueryArguments args = new DeletedConsumerQueryArguments();
        args.setOffset(0);
        args.addOrder("created", true);
        args.setDate(twoResultsDate);
        DeletedConsumer newest = deletedConsumerCurator.listAll(args).get(0);
        assertThat(newest.getConsumerUuid()).isEqualTo("klmno");
    }


    @Test
    void getDeletedConsumerCount() {
        DeletedConsumerQueryArguments args = new DeletedConsumerQueryArguments();
        args.setDate(twoResultsDate);
        Long result = this.deletedConsumerCurator.getDeletedConsumerCount(args);
        assertThat(result).isEqualTo(2L);
    }

    @Test
    void descOrderByOwnerId() {
        DeletedConsumer newest = deletedConsumerCurator.findByOwnerId("10").get(0);
        assertThat(newest.getConsumerUuid()).isEqualTo("fghij");
    }

    @Test
    void createDeletedConsumers() {
        Consumer consumer1 = this.consumerCurator.create(new Consumer()
            .setName("consumer-1")
            .setUsername("testUser")
            .setOwner(this.owner)
            .setType(this.ct));

        Consumer consumer2 = this.consumerCurator.create(new Consumer()
            .setName("consumer-2")
            .setUsername("testUser")
            .setOwner(this.owner)
            .setType(this.ct));

        int actual = this.deletedConsumerCurator.createDeletedConsumers(
            List.of(consumer1.getId(), consumer2.getId(), "unknown-id"));

        assertThat(actual).isEqualTo(2);

        for (Consumer consumer : List.of(consumer1, consumer2)) {
            DeletedConsumer deletedConsumer = this.deletedConsumerCurator.findByConsumerId(consumer.getId());

            assertThat(deletedConsumer)
                .isNotNull()
                .returns(consumer.getId(), DeletedConsumer::getId)
                .returns(consumer.getUuid(), DeletedConsumer::getConsumerUuid)
                .returns(consumer.getName(), DeletedConsumer::getConsumerName)
                .returns(consumer.getOwner().getId(), DeletedConsumer::getOwnerId)
                .returns(consumer.getOwner().getDisplayName(), DeletedConsumer::getOwnerDisplayName)
                .returns(consumer.getOwner().getKey(), DeletedConsumer::getOwnerKey);
        }
    }

    @Test
    void createDeletedConsumersIsIdempotent() {
        Consumer consumer1 = this.consumerCurator.create(new Consumer()
            .setName("consumer-1")
            .setUsername("testUser")
            .setOwner(this.owner)
            .setType(this.ct));

        Consumer consumer2 = this.consumerCurator.create(new Consumer()
            .setName("consumer-2")
            .setUsername("testUser")
            .setOwner(this.owner)
            .setType(this.ct));

        int result1 = this.deletedConsumerCurator.createDeletedConsumers(
            List.of(consumer1.getId(), consumer2.getId(), "unknown-id"));

        assertThat(result1).isEqualTo(2);

        for (Consumer consumer : List.of(consumer1, consumer2)) {
            DeletedConsumer deletedConsumer = this.deletedConsumerCurator.findByConsumerId(consumer.getId());

            assertThat(deletedConsumer)
                .isNotNull()
                .returns(consumer.getId(), DeletedConsumer::getId)
                .returns(consumer.getUuid(), DeletedConsumer::getConsumerUuid)
                .returns(consumer.getName(), DeletedConsumer::getConsumerName)
                .returns(consumer.getOwner().getId(), DeletedConsumer::getOwnerId)
                .returns(consumer.getOwner().getDisplayName(), DeletedConsumer::getOwnerDisplayName)
                .returns(consumer.getOwner().getKey(), DeletedConsumer::getOwnerKey);
        }

        for (Consumer consumer : List.of(consumer1, consumer2)) {
            List<DeletedConsumer> deletedConsumers = this.deletedConsumerCurator
                .findByConsumerUuid(consumer.getUuid());

            assertThat(deletedConsumers)
                .isNotNull()
                .singleElement()
                .returns(consumer.getId(), DeletedConsumer::getId)
                .returns(consumer.getUuid(), DeletedConsumer::getConsumerUuid)
                .returns(consumer.getName(), DeletedConsumer::getConsumerName)
                .returns(consumer.getOwner().getId(), DeletedConsumer::getOwnerId)
                .returns(consumer.getOwner().getDisplayName(), DeletedConsumer::getOwnerDisplayName)
                .returns(consumer.getOwner().getKey(), DeletedConsumer::getOwnerKey);
        }

        // Change the consumer's names and then add new entries for them (note, the clear is necessary for
        // these changes to be persisted by Hibernate).
        consumer1.setName("consumer_1-updated");
        consumer2.setName("consumer_2-updated");

        this.consumerCurator.flush();
        this.consumerCurator.clear();

        // This deletion should still return 2, and the number of rows for the consumer when looked up by
        // ID or UUID should also only equal 2.
        int result2 = this.deletedConsumerCurator.createDeletedConsumers(
            List.of(consumer1.getId(), consumer2.getId(), "unknown-id"));

        assertThat(result2).isEqualTo(2);

        for (Consumer consumer : List.of(consumer1, consumer2)) {
            DeletedConsumer deletedConsumer = this.deletedConsumerCurator.findByConsumerId(consumer.getId());

            assertThat(deletedConsumer)
                .isNotNull()
                .returns(consumer.getId(), DeletedConsumer::getId)
                .returns(consumer.getUuid(), DeletedConsumer::getConsumerUuid)
                .returns(consumer.getName(), DeletedConsumer::getConsumerName)
                .returns(consumer.getOwner().getId(), DeletedConsumer::getOwnerId)
                .returns(consumer.getOwner().getDisplayName(), DeletedConsumer::getOwnerDisplayName)
                .returns(consumer.getOwner().getKey(), DeletedConsumer::getOwnerKey);
        }

        for (Consumer consumer : List.of(consumer1, consumer2)) {
            List<DeletedConsumer> deletedConsumers = this.deletedConsumerCurator
                .findByConsumerUuid(consumer.getUuid());

            assertThat(deletedConsumers)
                .isNotNull()
                .singleElement()
                .returns(consumer.getId(), DeletedConsumer::getId)
                .returns(consumer.getUuid(), DeletedConsumer::getConsumerUuid)
                .returns(consumer.getName(), DeletedConsumer::getConsumerName)
                .returns(consumer.getOwner().getId(), DeletedConsumer::getOwnerId)
                .returns(consumer.getOwner().getDisplayName(), DeletedConsumer::getOwnerDisplayName)
                .returns(consumer.getOwner().getKey(), DeletedConsumer::getOwnerKey);
        }
    }

    @ParameterizedTest
    @NullAndEmptySource
    void createDeletedConsumersHandlesNullAndEmptyValues(List<String> consumerIds) {
        // This should do nothing, but should not fail
        int actual = this.deletedConsumerCurator.createDeletedConsumers(consumerIds);
        assertThat(actual).isZero();
    }

    private DeletedConsumer createDeletedConsumer(Consumer consumer) {
        DeletedConsumer deletedConsumer = new DeletedConsumer()
            .setId(consumer.getId())
            .setConsumerUuid(consumer.getUuid())
            .setConsumerName(consumer.getName())
            .setOwnerKey(consumer.getOwner().getKey())
            .setOwnerDisplayName(consumer.getOwner().getDisplayName())
            .setOwnerId(consumer.getOwner().getId());

        return this.deletedConsumerCurator.create(deletedConsumer);
    }
}
