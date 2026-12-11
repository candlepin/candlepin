/*
 * Copyright (c) 2009 - 2026 Red Hat, Inc.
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

import org.candlepin.auth.ConsumerPrincipal;
import org.candlepin.model.exceptions.DuplicateEntryException;
import org.candlepin.model.exceptions.ValueTooLargeException;
import org.candlepin.test.DatabaseTestFixture;
import org.candlepin.test.TestUtil;
import org.candlepin.util.Util;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jakarta.validation.ConstraintViolationException;


class ConsumerTest extends DatabaseTestFixture {

    private Owner owner;
    private Consumer consumer;
    private ConsumerType consumerType;
    private static final String CONSUMER_TYPE_NAME = "test-consumer-type";
    private static final String CONSUMER_NAME = "Test Consumer";
    private static final String USER_NAME = "user33908";

    @BeforeEach
    void setUpTestObjects() {
        owner = this.createOwner("Example Corporation");

        consumerType = new ConsumerType(CONSUMER_TYPE_NAME);
        consumerTypeCurator.create(consumerType);
        consumer = new Consumer()
            .setName(CONSUMER_NAME)
            .setUsername(USER_NAME)
            .setOwner(owner)
            .setType(consumerType)
            .setFact("foo", "bar")
            .setFact("foo1", "bar1");

        consumerCurator.create(consumer);
    }

    @Test
    void consumerTypeRequired() {
        Consumer newConsumer = new Consumer().setUuid(Util.generateUUID());
        newConsumer.setName("cname");
        newConsumer.setOwner(owner);

        assertThatExceptionOfType(ConstraintViolationException.class).isThrownBy(() -> consumerCurator.create(newConsumer));
    }

    @Test
    void consumerNameLengthCreate() {
        String name = "";
        for (int x = 0; x < 300; x++) {
            name += "x";
        }

        Consumer newConsumer = new Consumer().setUuid(Util.generateUUID());
        newConsumer.setName(name);
        newConsumer.setOwner(owner);
        newConsumer.setType(consumerType);

        assertThatExceptionOfType(ConstraintViolationException.class).isThrownBy(() -> consumerCurator.create(newConsumer));
    }

    @Test
    void consumerNameLengthUpdate() {
        String name = "";
        for (int x = 0; x < 300; x++) {
            name += "x";
        }

        Consumer newConsumer = new Consumer().setUuid(Util.generateUUID());
        newConsumer.setName(name);
        newConsumer.setOwner(owner);
        newConsumer.setType(consumerType);

        assertThatExceptionOfType(ConstraintViolationException.class).isThrownBy(() -> consumerCurator.update(newConsumer));
    }

    @Test
    void lookup() {
        Consumer lookedUp = consumerCurator.get(consumer.getId());
        assertThat(lookedUp.getId()).isEqualTo(consumer.getId());
        assertThat(lookedUp.getName()).isEqualTo(consumer.getName());

        ConsumerType ctypeExpected = this.consumerTypeCurator.getConsumerType(consumer);
        ConsumerType ctypeActual = this.consumerTypeCurator.getConsumerType(lookedUp);

        assertThat(ctypeActual.getLabel()).isEqualTo(ctypeExpected.getLabel());
        assertThat(consumer.getUuid()).isNotNull();
    }

    @Test
    void setInitialization() {
        Consumer noFacts = new Consumer()
            .setName(CONSUMER_NAME)
            .setUsername(USER_NAME)
            .setOwner(owner)
            .setType(consumerType);
        consumerCurator.create(noFacts);
        noFacts = consumerCurator.get(noFacts.getId());
        assertThat(noFacts.getFacts()).isNotNull();
        assertThat(noFacts.getInstalledProducts()).isNotNull();
        assertThat(noFacts.getGuestIds()).isNotNull();
    }

    @Test
    void info() {
        Consumer lookedUp = consumerCurator.get(consumer.getId());
        Map<String, String> metadata = lookedUp.getFacts();
        assertThat(metadata.keySet()).hasSize(2);
        assertThat(metadata).containsEntry("foo", "bar");
        assertThat(lookedUp.getFacts()).containsEntry("foo", "bar");
        assertThat(metadata).containsEntry("foo1", "bar1");
        assertThat(lookedUp.getFacts()).containsEntry("foo1", "bar1");
    }

    @Test
    void ensureUpdatedDateChangesOnUpdate() throws Exception {
        // Store the consumer's current last-updated time:
        Date beforeUpdateDate = consumer.getUpdated();

        // Sleep to ensure we don't hit test failures because our backing DB throws milliseconds away
        Thread.sleep(1000);

        // Make some changes to the consumer (note, it has to be changes to the consumer directly; only
        // adding facts is not good enough.
        consumer.setName("updated_name");

        // Ensure those changes will be picked up (this is probably extraneous)
        this.consumerCurator.merge(consumer);

        this.consumerCurator.flush();
        this.consumerCurator.clear();

        Consumer lookedUp = this.consumerCurator.get(consumer.getId());
        assertThat(lookedUp).isNotNull();

        assertThat(lookedUp.getUpdated())
            .isNotNull()
            .isAfter(beforeUpdateDate);
    }

    @Test
    void metadataInfo() {
        Consumer consumer2 = new Consumer()
            .setName("consumer2")
            .setUsername(USER_NAME)
            .setOwner(owner)
            .setType(consumerType)
            .setFact("foo", "bar2");
        consumerCurator.create(consumer2);

        Consumer lookedUp = consumerCurator.get(consumer.getId());
        Map<String, String> metadata = lookedUp.getFacts();
        assertThat(metadata.keySet()).hasSize(2);
        assertThat(metadata).containsEntry("foo", "bar");
        assertThat(lookedUp.getFacts()).containsEntry("foo", "bar");
        assertThat(metadata).containsEntry("foo1", "bar1");
        assertThat(lookedUp.getFacts()).containsEntry("foo1", "bar1");

        Consumer lookedUp2 = consumerCurator.get(consumer2.getId());
        metadata = lookedUp2.getFacts();
        assertThat(metadata.keySet()).hasSize(1);
        assertThat(metadata).containsEntry("foo", "bar2");
    }

    @Test
    void modifyMetadata() {
        consumer.setFact("foo", "notbar");
        consumerCurator.merge(consumer);

        Consumer lookedUp = consumerCurator.get(consumer.getId());
        assertThat(lookedUp.getFact("foo")).isEqualTo("notbar");
    }

    @Test
    void removeConsumedProducts() {
        consumerCurator.delete(consumerCurator.get(consumer.getId()));
        assertThat(consumerCurator.get(consumer.getId())).isNull();
    }

    @Test
    void testgetByUuidNonExistent() {
        consumerCurator.findByUuid("this is not a uuid!");
    }

    @Test
    void testgetByUuid() {
        Consumer consumer2 = new Consumer()
            .setName("consumer2")
            .setUsername(USER_NAME)
            .setOwner(owner)
            .setType(consumerType);
        consumerCurator.create(consumer2);

        Consumer lookedUp = consumerCurator.findByUuid(consumer2.getUuid());
        assertThat(consumer2.getUuid()).isEqualTo(lookedUp.getUuid());
    }

    @Test
    void addEntitlements() {
        Owner o = createOwner();
        Product newProduct = this.createProduct();

        Pool pool = createPool(o, newProduct, 1000L, TestUtil.createDate(2009, 11, 30),
            TestUtil.createDate(2015, 11, 30));

        this.getEntityManager().persist(pool.getOwner());
        this.getEntityManager().persist(pool);

        Entitlement e1 = createEntitlement(pool, consumer, o);
        Entitlement e2 = createEntitlement(pool, consumer, o);
        Entitlement e3 = createEntitlement(pool, consumer, o);
        this.getEntityManager().persist(e1);
        this.getEntityManager().persist(e2);
        this.getEntityManager().persist(e3);

        consumer.addEntitlement(e1);
        consumer.addEntitlement(e2);
        consumer.addEntitlement(e3);
        consumerCurator.merge(consumer);

        Consumer lookedUp = consumerCurator.get(consumer.getId());
        assertThat(lookedUp.getEntitlements()).hasSize(3);
    }

    private Entitlement createEntitlement(Pool pool, Consumer c, Owner o) {
        Entitlement e = new Entitlement(pool, c, o, 1);
        e.setId(Util.generateDbUUID());
        return e;
    }

    @Test
    void consumerTypeCannotBeNull() {
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> new Consumer().setType(null));
    }

    @Test
    void canDeleteSelf() {
        setupPrincipal(new ConsumerPrincipal(consumer, owner));

        consumerCurator.delete(consumer);

        assertThat(consumerCurator.get(consumer.getId())).isNull();
    }

    @Test
    void factsEqual() {
        Consumer first = new Consumer();

        first.setFact("key1", "1");
        first.setFact("key2", "two");
        first.setFact("key3", "3");

        Consumer second = new Consumer();

        second.setFact("key1", "1");
        second.setFact("key2", "two");
        second.setFact("key3", "3");

        assertThat(first.factsAreEqual(second.getFacts())).isTrue();
    }

    @Test
    void defaultFactsEqual() {
        assertThat(new Consumer().factsAreEqual(new Consumer().getFacts())).isTrue();
    }

    @Test
    void factsDifferentValues() {
        Consumer first = new Consumer();

        first.setFact("key1", "1");
        first.setFact("key2", "two");
        first.setFact("key3", "3");

        Consumer second = new Consumer();

        second.setFact("key1", "1");
        second.setFact("key2", "2");
        second.setFact("key3", "3");

        assertThat(first.factsAreEqual(second.getFacts())).isFalse();
    }

    @Test
    void factsSecondMissing() {
        Consumer first = new Consumer();

        first.setFact("key1", "1");
        first.setFact("key2", "two");
        first.setFact("key3", "3");

        Consumer second = new Consumer();

        second.setFact("key1", "1");

        assertThat(first.factsAreEqual(second.getFacts())).isFalse();
    }

    @Test
    void factsFirstMissing() {
        Consumer first = new Consumer();

        first.setFact("key1", "1");
        first.setFact("key3", "3");

        Consumer second = new Consumer();

        second.setFact("key1", "1");
        second.setFact("key2", "2");
        second.setFact("key3", "3");

        assertThat(first.factsAreEqual(second.getFacts())).isFalse();
    }

    @Test
    void factsEqualNull() {
        Consumer first = new Consumer();

        first.setFact("key1", "1");
        first.setFact("key2", null);

        Consumer second = new Consumer();

        second.setFact("key1", "1");
        second.setFact("key2", null);

        assertThat(first.factsAreEqual(second.getFacts())).isTrue();
    }

    @Test
    void factsFirstNull() {
        Consumer first = new Consumer();

        first.setFact("key1", "1");
        first.setFact("key2", null);

        Consumer second = new Consumer();

        second.setFact("key1", "1");
        second.setFact("key2", "two");

        assertThat(first.factsAreEqual(second.getFacts())).isFalse();
    }

    @Test
    void findbugsNullDereferenceNullFacts() {
        Consumer first = new Consumer();
        first.setFacts(null);

        Consumer second = new Consumer();
        second.setFact("key1", "1");

        assertThat(first.factsAreEqual(second.getFacts())).isFalse();
    }

    @Test
    void findbugsSecondListIsNull() {
        Consumer first = new Consumer();
        first.setFact("key1", "1");

        Consumer second = new Consumer();
        second.setFacts(null);

        assertThat(first.factsAreEqual(second.getFacts())).isFalse();
    }

    @Test
    void factsSecondNull() {
        Consumer first = new Consumer();
        first.setFact("key1", "1");

        Consumer second = new Consumer();
        second.setFact("key1", null);

        assertThat(first.factsAreEqual(second.getFacts())).isFalse();
    }

    @Test
    void factsBothNull() {
        Consumer first = new Consumer();
        first.setFacts(null);

        Consumer second = new Consumer();
        second.setFacts(null);

        assertThat(first.factsAreEqual(second.getFacts())).isTrue();
    }

    @Test
    void installedProducts() {
        Consumer lookedUp = consumerCurator.get(consumer.getId());
        lookedUp.addInstalledProduct(new ConsumerInstalledProduct()
            .setProductId("someproduct")
            .setProductName("someproductname"));
        lookedUp.addInstalledProduct(new ConsumerInstalledProduct()
            .setProductId("someproduct2")
            .setProductName("someproductname2"));
        consumerCurator.update(lookedUp);
        lookedUp = consumerCurator.get(consumer.getId());
        assertThat(lookedUp.getInstalledProducts()).hasSize(2);
        ConsumerInstalledProduct installed = lookedUp.getInstalledProducts().iterator().next();
        lookedUp.removeInstalledProduct(installed);
        consumerCurator.update(lookedUp);
        lookedUp = consumerCurator.get(consumer.getId());
        assertThat(lookedUp.getInstalledProducts()).hasSize(1);
    }

    @Test
    void guests() {
        Consumer lookedUp = consumerCurator.get(consumer.getId());
        lookedUp.addGuestId(new GuestId("guest1"));
        lookedUp.addGuestId(new GuestId("guest2"));
        consumerCurator.update(lookedUp);

        lookedUp = consumerCurator.get(consumer.getId());
        assertThat(lookedUp.getGuestIds()).hasSize(2);
        GuestId installed = lookedUp.getGuestIds().iterator().next();
        lookedUp.removeGuestId(installed);

        consumerCurator.update(lookedUp);
        lookedUp = consumerCurator.get(consumer.getId());
        assertThat(lookedUp.getGuestIds()).hasSize(1);
    }

    @Test
    void roleConvertedToEmpty() {
        Consumer consumer = new Consumer()
            .setName("consumer1")
            .setUsername("consumer1")
            .setOwner(owner)
            .setType(consumerType);

        consumerCurator.create(consumer);

        String cid = consumer.getId();

        consumer.setRole("test_role");
        consumer = consumerCurator.merge(consumer);
        consumerCurator.flush();

        consumer = null;
        consumerCurator.clear();

        consumer = consumerCurator.get(cid);
        assertThat(consumer.getRole()).isEqualTo("test_role");

        consumer.setRole("");
        consumer = consumerCurator.merge(consumer);
        consumerCurator.flush();

        consumer = null;
        consumerCurator.clear();

        consumer = consumerCurator.get(cid);
        assertThat(consumer.getRole()).isEmpty();
    }

    @Test
    void usageConvertedToEmpty() {
        Consumer consumer = new Consumer()
            .setName("consumer1")
            .setUsername("consumer1")
            .setOwner(owner)
            .setType(consumerType);
        consumerCurator.create(consumer);

        String cid = consumer.getId();

        consumer.setUsage("test_usage");
        consumer = consumerCurator.merge(consumer);
        consumerCurator.flush();

        consumer = null;
        consumerCurator.clear();

        consumer = consumerCurator.get(cid);
        assertThat(consumer.getUsage()).isEqualTo("test_usage");

        consumer.setUsage("");
        consumer = consumerCurator.merge(consumer);
        consumerCurator.flush();

        consumer = null;
        consumerCurator.clear();

        consumer = consumerCurator.get(cid);
        assertThat(consumer.getUsage()).isEmpty();
    }

    @Test
    void cloudProfileFactDidNotChange() {
        Consumer consumer = new Consumer();
        consumer.setFact(Consumer.Facts.DMI_BIOS_VENDOR, "vendorA");
        consumer.setFact("lscpu.model", "78");

        Map<String, String> newFacts = new HashMap<>();
        newFacts.put(Consumer.Facts.DMI_BIOS_VENDOR, "vendorA");
        newFacts.put("lscpu.model", "100");

        // this should return false because the only cloud fact the consumer has did not change
        assertThat(consumer.checkForCloudProfileFacts(newFacts)).isFalse();
    }

    @Test
    void cloudProfileFactDidNotChangeWhenPassingSingleFact() {
        Consumer consumer = new Consumer();
        consumer.setFact(Consumer.Facts.DMI_BIOS_VENDOR, "vendorA");
        consumer.setFact("lscpu.model", "78");

        Map<String, String> newFacts = new HashMap<>();
        newFacts.put(Consumer.Facts.DMI_BIOS_VENDOR, "vendorA");

        assertThat(consumer.checkForCloudProfileFacts(newFacts)).isFalse();
    }

    @Test
    void cloudProfileFactOnEmptyExistingFacts() {
        Consumer consumer = new Consumer();

        Map<String, String> newFacts = new HashMap<>();
        newFacts.put(Consumer.Facts.DMI_BIOS_VENDOR, "vendorA");

        assertThat(consumer.checkForCloudProfileFacts(newFacts)).isTrue();
    }

    @Test
    void cloudProfileFactOnEmptyIncomingFacts() {
        Consumer consumer = new Consumer();
        consumer.setFact(Consumer.Facts.DMI_BIOS_VENDOR, "vendorA");

        Map<String, String> newFacts = null;

        assertThat(consumer.checkForCloudProfileFacts(newFacts)).isFalse();
    }

    @Test
    void cloudProfileFactOnNullValueOfIncomingFacts() {
        Consumer consumer = new Consumer();
        consumer.setFact(Consumer.Facts.DMI_BIOS_VENDOR, "vendorA");

        Map<String, String> newFacts = new HashMap<>();
        newFacts.put(Consumer.Facts.DMI_BIOS_VENDOR, null);

        assertThat(consumer.checkForCloudProfileFacts(newFacts)).isTrue();

        newFacts = new HashMap<>();
        newFacts.put("null", "vendorA");

        assertThat(consumer.checkForCloudProfileFacts(newFacts)).isFalse();
    }

    @Test
    void cloudProfileFactExistingIncomingFacts() {
        Consumer consumer = new Consumer();
        consumer.setFact(Consumer.Facts.DMI_BIOS_VENDOR, "vendorA");

        Map<String, String> newFacts = new HashMap<>();
        newFacts.put(Consumer.Facts.DMI_BIOS_VENDOR, "vendorA");

        assertThat(consumer.checkForCloudProfileFacts(newFacts)).isFalse();
    }

    @Test
    void serviceTypeConvertedToEmpty() {
        Consumer consumer = new Consumer()
            .setName("consumer1")
            .setUsername("consumer1")
            .setOwner(owner)
            .setType(consumerType);
        consumerCurator.create(consumer);

        String cid = consumer.getId();

        consumer.setServiceType("test_service_type");
        consumer = consumerCurator.merge(consumer);
        consumerCurator.flush();

        consumer = null;
        consumerCurator.clear();

        consumer = consumerCurator.get(cid);
        assertThat(consumer.getServiceType()).isEqualTo("test_service_type");

        consumer.setServiceType("");
        consumer = consumerCurator.merge(consumer);
        consumerCurator.flush();

        consumer = null;
        consumerCurator.clear();

        consumer = consumerCurator.get(cid);
        assertThat(consumer.getServiceType()).isEmpty();
    }

    @Test
    void shouldFailWithDuplicateEnvIds() {
        Consumer consumer = new Consumer()
            .setName("consumer1")
            .setUsername("consumer1")
            .setOwner(owner)
            .setType(consumerType);

        assertThatExceptionOfType(DuplicateEntryException.class).isThrownBy(() -> consumer.setEnvironmentIds(List.of("env_1", "env_2", "env_1")));
    }

    @Test
    void shouldCleanEnvIdsWhenNull() {
        Consumer consumer = new Consumer()
            .setName("consumer1")
            .setUsername("consumer1")
            .setOwner(owner)
            .setType(consumerType);

        consumer.setEnvironmentIds(List.of("env_1", "env_2"));
        assertThat(consumer.getEnvironmentIds()).hasSize(2);

        consumer.setEnvironmentIds(null);
        assertThat(consumer.getEnvironmentIds()).isEmpty();
    }

    @Test
    void shouldAddEnvironments() {
        Consumer consumer = new Consumer()
            .setName("consumer1")
            .setUsername("consumer1")
            .setOwner(owner)
            .setType(consumerType);

        assertThat(consumer.getEnvironmentIds()).isEmpty();

        consumer.setEnvironmentIds(List.of("env_1", "env_2"));
        assertThat(consumer.getEnvironmentIds()).hasSize(2);
    }

    @Test
    void deletingConsumerShouldDeleteIdCertAsWell() {
        Owner owner = createOwner();
        Consumer consumer = createConsumerWithIdCert(owner);
        this.consumerCurator.saveOrUpdate(consumer);

        assertThat(this.identityCertificateCurator.get(consumer.getIdCert().getId())).isNotNull();

        this.consumerCurator.delete(consumer);

        assertThat(this.identityCertificateCurator.get(consumer.getIdCert().getId())).isNull();
    }

    @Test
    void getOwnerKey() {
        Owner owner = createOwner();
        Consumer consumer = createConsumerWithIdCert(owner);
        consumer = this.consumerCurator.saveOrUpdate(consumer);

        assertThat(consumer.getOwnerKey()).isEqualTo(owner.getKey());
    }

    @Test
    void getOwnerKeyWithNoOwner() {
        Consumer consumer = new Consumer();

        assertThat(consumer.getOwnerKey()).isNull();
    }

    @Test
    void isOwnerAnonymousWithNullOwner() {
        Consumer consumer = new Consumer();

        assertThat(consumer.isOwnerAnonymous()).isFalse();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(booleans = { true, false })
    void isOwnerAnonymous(Boolean anonymous) {
        Owner owner = TestUtil.createOwner(TestUtil.randomString(), TestUtil.randomString())
            .setId(null)
            .setAnonymous(anonymous);

        owner = this.ownerCurator.create(owner);

        Consumer consumer = this.createConsumerWithIdCert(owner);

        boolean expected = anonymous == null ? false : anonymous;
        assertThat(consumer.isOwnerAnonymous()).isEqualTo(expected);
    }

    @Test
    void setConsumerCloudData() {
        Consumer consumer = new Consumer();
        ConsumerCloudData consumerCloudData = new ConsumerCloudData();

        consumer.setConsumerCloudData(consumerCloudData);

        assertThat(consumer.getConsumerCloudData()).isSameAs(consumerCloudData);
    }

    @Test
    void getSupportedKeyAlgorithmOidsReturnsNullWhenNotSet() {
        Consumer consumer = new Consumer();

        assertThat(consumer.getSupportedKeyAlgorithmOids())
            .isNull();
    }

    @Test
    void getSetSupportedKeyAlgorithmOids() {
        List<String> input = List.of("1.2.3", "3.4.5", "5.6.7");

        Consumer consumer = new Consumer()
            .setSupportedKeyAlgorithmOids(input);

        assertThat(consumer.getSupportedKeyAlgorithmOids())
            .containsExactlyInAnyOrderElementsOf(input);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void setSupportedKeyAlgorithmOidsAllowsClearingExistingValue(Collection<String> input) {
        Consumer consumer = new Consumer()
            .setSupportedKeyAlgorithmOids(List.of("1.2.3", "3.4.5", "5.6.7"));

        // Verify we have a non-null value as our init state
        assertThat(consumer.getSupportedKeyAlgorithmOids())
            .isNotNull();

        // Set the value to null/empty
        consumer.setSupportedKeyAlgorithmOids(input);

        // Verify the value has been cleared
        assertThat(consumer.getSupportedKeyAlgorithmOids())
            .isNull();
    }

    @Test
    void setSupportedKeyAlgorithmOidsRemovesBlankValues() {
        List<String> input = List.of("1.1", "", "1.2", " ", "\t", "1.3");

        Consumer consumer = new Consumer()
            .setSupportedKeyAlgorithmOids(input);

        assertThat(consumer.getSupportedKeyAlgorithmOids())
            .containsExactlyInAnyOrder("1.1", "1.2", "1.3");
    }

    @Test
    void setSupportedKeyAlgorithmOidsRejectsSingleValueExceedingSize() {
        Consumer consumer = new Consumer();
        String value = "1".repeat(Consumer.ALGORITHM_OIDS_MAX_LENGTH + 1);

        assertThatExceptionOfType(ValueTooLargeException.class).isThrownBy(() -> consumer.setSupportedKeyAlgorithmOids(List.of(value)));
    }

    @Test
    void setSupportedKeyAlgorithmOidsRejectsMultipleValuesExceedingSize() {
        Consumer consumer = new Consumer();
        List<String> input = new ArrayList<>();

        do {
            input.add(String.valueOf(input.size()));
        }
        while (String.join(",", input).length() <= Consumer.ALGORITHM_OIDS_MAX_LENGTH);

        assertThatExceptionOfType(ValueTooLargeException.class).isThrownBy(() -> consumer.setSupportedKeyAlgorithmOids(input));
    }

    @Test
    void getSupportedSignatureAlgorithmOidsReturnsNullWhenNotSet() {
        Consumer consumer = new Consumer();

        assertThat(consumer.getSupportedSignatureAlgorithmOids())
            .isNull();
    }

    @Test
    void getSetSupportedSignatureAlgorithmOids() {
        List<String> input = List.of("1.2.3", "3.4.5", "5.6.7");

        Consumer consumer = new Consumer()
            .setSupportedSignatureAlgorithmOids(input);

        assertThat(consumer.getSupportedSignatureAlgorithmOids())
            .containsExactlyInAnyOrderElementsOf(input);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void setSupportedSignatureAlgorithmOidsAllowsClearingExistingValue(Collection<String> input) {
        Consumer consumer = new Consumer()
            .setSupportedSignatureAlgorithmOids(List.of("1.2.3", "3.4.5", "5.6.7"));

        // Verify we have a non-null value as our init state
        assertThat(consumer.getSupportedSignatureAlgorithmOids())
            .isNotNull();

        // Set the value to null/empty
        consumer.setSupportedSignatureAlgorithmOids(input);

        // Verify the value has been cleared
        assertThat(consumer.getSupportedSignatureAlgorithmOids())
            .isNull();
    }

    @Test
    void setSupportedSignatureAlgorithmOidsRemovesBlankValues() {
        List<String> input = List.of("1.1", "", "1.2", " ", "\t", "1.3");

        Consumer consumer = new Consumer()
            .setSupportedSignatureAlgorithmOids(input);

        assertThat(consumer.getSupportedSignatureAlgorithmOids())
            .containsExactlyInAnyOrder("1.1", "1.2", "1.3");
    }

    @Test
    void setSupportedSignatureAlgorithmOidsRejectsSingleValueExceedingSize() {
        Consumer consumer = new Consumer();
        String value = "1".repeat(Consumer.ALGORITHM_OIDS_MAX_LENGTH + 1);

        assertThatExceptionOfType(ValueTooLargeException.class).isThrownBy(() -> consumer.setSupportedSignatureAlgorithmOids(List.of(value)));
    }

    @Test
    void setSupportedSignatureAlgorithmOidsRejectsMultipleValuesExceedingSize() {
        Consumer consumer = new Consumer();
        List<String> input = new ArrayList<>();

        do {
            input.add(String.valueOf(input.size()));
        }
        while (String.join(",", input).length() <= Consumer.ALGORITHM_OIDS_MAX_LENGTH);

        assertThatExceptionOfType(ValueTooLargeException.class).isThrownBy(() -> consumer.setSupportedSignatureAlgorithmOids(input));
    }

    @Test
    void getSupportedKeyAlgorithmOidsCorrectsMalformedPseudoEntryDBState() {
        // This test verifies that in the event the DB is set to some string of delimiters, that it doesn't
        // return an empty list
        Consumer consumer = this.createConsumer(this.owner);

        String jpql = "UPDATE Consumer c SET c.supportedKeyAlgorithmOids = ', ,, ,' WHERE c.id = :id";
        int rows = this.consumerCurator.getEntityManager()
            .createQuery(jpql)
            .setParameter("id", consumer.getId())
            .executeUpdate();

        assertThat(rows).isOne();
        this.consumerCurator.flush();
        this.consumerCurator.clear();

        consumer = this.consumerCurator.get(consumer.getId());
        assertThat(consumer.getSupportedKeyAlgorithmOids()).isNull();
    }

    @Test
    void getSupportedSignatureAlgorithmOidsCorrectsMalformedPseudoEntryDBState() {
        // This test verifies that in the event the DB is set to some string of delimiters, that it doesn't
        // return an empty list
        Consumer consumer = this.createConsumer(this.owner);

        String jpql = "UPDATE Consumer c SET c.supportedSignatureAlgorithmOids = ', ,, ,' WHERE c.id = :id";
        int rows = this.consumerCurator.getEntityManager()
            .createQuery(jpql)
            .setParameter("id", consumer.getId())
            .executeUpdate();

        assertThat(rows).isOne();
        this.consumerCurator.flush();
        this.consumerCurator.clear();

        consumer = this.consumerCurator.get(consumer.getId());
        assertThat(consumer.getSupportedSignatureAlgorithmOids()).isNull();
    }

    private Consumer createConsumerWithIdCert(Owner owner) {
        IdentityCertificate idCert = createIdCert();
        Consumer consumer = createConsumer(owner)
            .setIdCert(idCert);
        return this.consumerCurator.saveOrUpdate(consumer);
    }

    private IdentityCertificate createIdCert() {
        IdentityCertificate idCert = TestUtil.createIdCert(TestUtil.createDateOffset(2, 0, 0));
        idCert.setId(null);
        this.certSerialCurator.create(idCert.getSerial());
        return this.identityCertificateCurator.create(idCert);
    }

}
