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

import org.candlepin.config.DatabaseConfigFactory;
import org.candlepin.test.DatabaseTestFixture;
import org.candlepin.test.TestUtil;
import org.candlepin.util.NonNullLinkedHashSet;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;


class EnvironmentCuratorTest extends DatabaseTestFixture {

    private Owner owner;
    private Environment typedEnvironment;

    @BeforeEach
    void setUp() {
        this.owner = this.createOwner("test-owner", "Test Owner");
    }

    @Test
    void create() {
        Environment environment = environmentCurator.create(new Environment("env1", "Env 1", owner));
        assertThat(environmentCurator.listAll()).hasSize(1);
        Environment e = environmentCurator.get("env1");
        assertThat(e.getOwner()).isEqualTo(owner);
    }

    @Test
    void delete() {
        Environment environment = environmentCurator.create(new Environment("env1", "Env 1", owner));
        environmentCurator.delete(environment);
        assertThat(environmentCurator.listAll()).hasSize(0);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void listForOwnerNullType(List<String> type) {
        Environment environment = environmentCurator.create(new Environment("env1", "Env 1", owner));
        List<Environment> envs = environmentCurator.listByType(owner, null, type);
        assertThat(envs).hasSize(1);
        assertThat(environment).isEqualTo(envs.get(0));
    }

    @ParameterizedTest
    @NullAndEmptySource
    void listForOwnerByNameNullType(List<String> type) {
        Environment env1 = environmentCurator.create(new Environment("env1", "Env 1", owner));
        Environment env2 = environmentCurator.create(new Environment("env2", "Another Env", owner));

        List<Environment> envs = environmentCurator.listByType(owner, "Another Env", type);
        assertThat(envs).isNotNull();
        assertThat(envs).hasSize(1);
        assertThat(envs.get(0)).isEqualTo(env2);
    }

    @Test
    void listForOwnerByTypeByName() {
        Environment env1 = environmentCurator.create(new Environment("env1", "Env 1", owner)
            .setType("Test_Type"));
        Environment env2 = environmentCurator.create(new Environment("env2", "Another Env", owner));

        List<Environment> envs = environmentCurator.listByType(owner, "Another Env", List.of("Test-Type"));
        assertThat(envs).isNotNull();
        assertThat(envs).hasSize(0);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void listForOwnerByTypeNullName(String envName) {
        Environment env1 = environmentCurator.create(new Environment("env1", "Env 1", owner)
            .setType("Test_Type"));
        Environment env2 = environmentCurator.create(new Environment("env2", "Another Env", owner));
        List<Environment> envs = environmentCurator.listByType(owner, envName, List.of("Test_Type"));
        assertThat(envs).isNotNull();
        assertThat(envs).hasSize(1);
        assertThat(envs.get(0)).isEqualTo(env1);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void listForOwnerNullName(String envName) {
        Environment env1 = environmentCurator.create(new Environment("env1", "Env 1", owner));
        Environment env2 = environmentCurator.create(new Environment("env2", "Env 2", owner)
            .setType("Test_Type"));
        List<Environment> envs = environmentCurator.listAllTypes(owner, envName);
        assertThat(envs).isNotNull();
        assertThat(envs).hasSize(2);
        assertThat(envs).containsExactly(env1, env2);
    }

    @Test
    void listForOwnerBadName() {
        Environment env1 = environmentCurator.create(new Environment("env1", "Env 1", owner));
        Environment env2 = environmentCurator.create(new Environment("env2", "Env 2", owner)
            .setType("Test_Type"));
        List<Environment> envs = environmentCurator.listAllTypes(owner, "Not An Environment");
        assertThat(envs).isNotNull();
        assertThat(envs).hasSize(0);
    }

    @Test
    void listForOwnerBadType() {
        Environment env1 = environmentCurator.create(new Environment("env1", "Env 1", owner)
            .setType("Test_Type_1"));
        Environment env2 = environmentCurator.create(new Environment("env2", "Env 2", owner)
            .setType("Test_Type_2"));
        List<Environment> envs = environmentCurator.listByType(owner, null, List.of("Test_Type_Infinity"));
        assertThat(envs).isNotNull();
        assertThat(envs).hasSize(0);
    }

    @Test
    void deleteEnvironmentForOwner() {
        Owner owner1 = this.createOwner("owner1");
        Owner owner2 = this.createOwner("owner2");
        Content content1 = this.createContent("c1", "c1");
        Content content2 = this.createContent("c2", "c2");
        Content content3 = this.createContent("c3", "c3");

        Environment environment1 = this.createEnvironment(owner1, "test_env-1", "test_env-1", null, null,
            List.of(content1));

        Environment environment2 = this.createEnvironment(owner1, "test_env-2", "test_env-2", null, null,
            List.of(content2));

        Environment environment3 = this.createEnvironment(owner2, "test_env-3", "test_env-3", null, null,
            List.of(content3));

        int output = this.environmentCurator.deleteEnvironmentsForOwner(owner1);
        assertThat(output).isEqualTo(2);

        this.environmentCurator.evict(environment1);
        this.environmentCurator.evict(environment2);
        this.environmentCurator.evict(environment3);
        environment1 = this.environmentCurator.get(environment1.getId());
        environment2 = this.environmentCurator.get(environment2.getId());
        environment3 = this.environmentCurator.get(environment3.getId());

        assertThat(environment1).isNull();
        assertThat(environment2).isNull();
        assertThat(environment3).isNotNull();

        Collection<EnvironmentContent> envcontent = environment3.getEnvironmentContent();
        assertThat(envcontent).hasSize(1);
        assertThat(envcontent.iterator().next().getContentId()).isEqualTo(content3.getId());
    }

    @Test
    void getEnvironmentIdByName() {
        Owner owner = this.createOwner("owner1");
        Environment environment = this.createEnvironment(owner,
            "SomeId", "fooBar", null, null, null);
        String envName = this.environmentCurator.getEnvironmentIdByName(owner.getId(), environment.getName());

        assertThat(envName).isEqualTo("SomeId");

        String envNameWhenEnvIdNull = this.environmentCurator.getEnvironmentIdByName(owner.getId(), null);
        String envNameWhenOwnerIdNull = this.environmentCurator
            .getEnvironmentIdByName(null, environment.getName());

        assertThat(envNameWhenOwnerIdNull).isNull();
        assertThat(envNameWhenEnvIdNull).isNull();
    }

    @Test
    void shouldListConsumersWithEnvironments() {
        Owner owner1 = this.createOwner("owner1");
        Owner owner2 = this.createOwner("owner2");
        Consumer consumer1 = this.createConsumer(owner1);
        Consumer consumer2 = this.createConsumer(owner2);
        Content content1 = this.createContent("c1", "c1");
        Content content2 = this.createContent("c3", "c3");
        Environment environment1 = this.createEnvironment(
            owner1, "test_env-1", "test_env-1", null, null, List.of(content1));
        Environment environment2 = this.createEnvironment(
            owner1, "test_env-2", "test_env-2", null, null, List.of(content2));
        consumer1.addEnvironment(environment1);
        consumer1.addEnvironment(environment2);
        consumer2.addEnvironment(environment1);
        consumer2.addEnvironment(environment2);

        List<Consumer> output = this.environmentCurator.getEnvironmentConsumers(environment1.getId());
        assertThat(output).hasSize(2);
        for (Consumer consumer : output) {
            assertThat(consumer.getEnvironmentIds()).hasSize(2);
        }
    }

    @Test
    void shouldListConsumersWithTheirEnvironments() {
        Owner owner1 = this.createOwner("owner");
        Consumer consumer1 = this.createConsumer(owner1);
        Consumer consumer2 = this.createConsumer(owner1);
        Content content1 = this.createContent("c1", "c1");
        Content content2 = this.createContent("c2", "c2");
        Content content3 = this.createContent("c3", "c3");
        Environment environment1 = this.createEnvironment(
            owner1, "test_env-1", "test_env-1", null, null, List.of(content1));
        Environment environment2 = this.createEnvironment(
            owner1, "test_env-2", "test_env-2", null, null, List.of(content2));
        Environment environment3 = this.createEnvironment(
            owner1, "test_env-3", "test_env-3", null, null, List.of(content3));
        consumer1.addEnvironment(environment1);
        consumer1.addEnvironment(environment2);
        consumer1.addEnvironment(environment3);
        consumer2.addEnvironment(environment3);
        consumer2.addEnvironment(environment2);
        consumer2.addEnvironment(environment1);

        consumer1 = this.consumerCurator.saveOrUpdate(consumer1);
        consumer2 = this.consumerCurator.saveOrUpdate(consumer2);

        Map<String, List<String>> output = this.environmentCurator
            .findEnvironmentsOf(List.of(consumer1.getId(), consumer2.getId()));
        assertThat(output).hasSize(2);

        assertThat(output.get(consumer1.getId()).get(0)).isEqualTo(environment1.getId());
        assertThat(output.get(consumer1.getId()).get(1)).isEqualTo(environment2.getId());
        assertThat(output.get(consumer1.getId()).get(2)).isEqualTo(environment3.getId());

        assertThat(output.get(consumer2.getId()).get(0)).isEqualTo(environment3.getId());
        assertThat(output.get(consumer2.getId()).get(1)).isEqualTo(environment2.getId());
        assertThat(output.get(consumer2.getId()).get(2)).isEqualTo(environment1.getId());
    }

    @Test
    void getNonExistentEnvironmentIdsWithNullOwner() {
        Set<String> actual = environmentCurator.getNonExistentEnvironmentIds(null, List.of("env-id"));

        assertThat(actual)
            .isEmpty();
    }

    @ParameterizedTest(name = "{displayName} {index}: {0} {1}")
    @NullAndEmptySource
    void getNonExistentEnvironmentIdsWithNullOrEmptyEnvIds(List<String> envIds) {
        Owner owner = this.createOwner(TestUtil.randomString());

        Set<String> actual = environmentCurator.getNonExistentEnvironmentIds(owner, envIds);

        assertThat(actual)
            .isEmpty();
    }

    @Test
    void getNonExistentEnvironmentIds() {
        Owner owner1 = this.createOwner(TestUtil.randomString());
        Content content1 = this.createContent("c1", "c1");
        Content content2 = this.createContent("c2", "c2");
        Content content3 = this.createContent("c3", "c3");

        Environment env1 = this.createEnvironment(
            owner1, "test_env-1", "test_env-1", null, null, List.of(content1));
        Environment env2 = this.createEnvironment(
            owner1, "test_env-2", "test_env-2", null, null, List.of(content2));
        this.createEnvironment(
            owner1, "test_env-3", "test_env-3", null, null, List.of(content3));

        Owner owner2 = this.createOwner(TestUtil.randomString());
        Content content4 = this.createContent("c4", "c4");
        Content content5 = this.createContent("c5", "c5");

        Environment env4 = this.createEnvironment(
            owner2, "test_env-4", "test_env-4", null, null, List.of(content4));
        this.createEnvironment(
            owner2, "test_env-5", "test_env-5", null, null, List.of(content5));

        String unknown1 = TestUtil.randomString("unknown-");
        String unknown2 = TestUtil.randomString("unknown-");
        List<String> envIds = List.of(env1.getId(), unknown1, env2.getId(), unknown2, env4.getId());

        Set<String> actual = environmentCurator.getNonExistentEnvironmentIds(owner1, envIds);

        assertThat(actual)
            .containsExactlyInAnyOrder(unknown1, unknown2, env4.getId());
    }

    @ParameterizedTest(name = "{displayName} {index}: {0} {1}")
    @NullAndEmptySource
    void setConsumersEnvironmentsWithNullOrEmptyConsumerUuids(List<String> uuids) {
        NonNullLinkedHashSet<String> envIds = new NonNullLinkedHashSet<>();
        envIds.add("env-id");

        int actual = environmentCurator.setConsumersEnvironments(uuids, envIds);

        assertThat(actual).isZero();
    }

    @ParameterizedTest(name = "{displayName} {index}: {0} {1}")
    @NullAndEmptySource
    void setConsumersEnvironmentsWithNullOrEmptyEnvIds(NonNullLinkedHashSet<String> ids) {
        int actual = environmentCurator.setConsumersEnvironments(List.of("uuid"), ids);

        assertThat(actual).isZero();
    }

    @Test
    void setConsumersEnvironmentsWithDuplicateConsumerUuids() {
        Owner owner = this.createOwner(TestUtil.randomString());
        Consumer consumer1 = this.createConsumer(owner);
        Content content1 = this.createContent("c1", "c1");
        Content content2 = this.createContent("c2", "c2");
        Content content3 = this.createContent("c3", "c3");
        Environment environment1 = this.createEnvironment(
            owner, "test_env-1", "test_env-1", null, null, List.of(content1));
        Environment environment2 = this.createEnvironment(
            owner, "test_env-2", "test_env-2", null, null, List.of(content2));
        Environment environment3 = this.createEnvironment(
            owner, "test_env-3", "test_env-3", null, null, List.of(content3));
        consumer1.addEnvironment(environment1);
        consumer1.addEnvironment(environment2);

        consumer1 = consumerCurator.saveOrUpdate(consumer1);

        NonNullLinkedHashSet<String> expectedEnvIds = new NonNullLinkedHashSet<>();
        expectedEnvIds.add(environment1.getId());
        expectedEnvIds.add(environment3.getId());

        int updated = environmentCurator.setConsumersEnvironments(List.of(consumer1.getUuid(),
            consumer1.getUuid()), expectedEnvIds);

        assertThat(updated).isOne();
        Map<String, List<String>> output = this.environmentCurator
            .findEnvironmentsOf(List.of(consumer1.getId()));

        assertThat(output).hasSize(1);
        assertThat(output.get(consumer1.getId()))
            .containsExactlyElementsOf(expectedEnvIds);
    }

    @Test
    void setConsumersEnvironments() {
        Owner owner = this.createOwner(TestUtil.randomString());
        Consumer consumer1 = this.createConsumer(owner);
        Consumer consumer2 = this.createConsumer(owner);
        Content content1 = this.createContent("c1", "c1");
        Content content2 = this.createContent("c2", "c2");
        Content content3 = this.createContent("c3", "c3");
        Content content4 = this.createContent("c4", "c4");
        Environment environment1 = this.createEnvironment(
            owner, "test_env-1", "test_env-1", null, null, List.of(content1));
        Environment environment2 = this.createEnvironment(
            owner, "test_env-2", "test_env-2", null, null, List.of(content2));
        Environment environment3 = this.createEnvironment(
            owner, "test_env-3", "test_env-3", null, null, List.of(content3));
        Environment environment4 = this.createEnvironment(
            owner, "test_env-4", "test_env-4", null, null, List.of(content4));
        consumer1.addEnvironment(environment1);
        consumer1.addEnvironment(environment2);
        consumer2.addEnvironment(environment2);
        consumer2.addEnvironment(environment3);

        consumer1 = consumerCurator.saveOrUpdate(consumer1);
        consumer2 = consumerCurator.saveOrUpdate(consumer2);

        NonNullLinkedHashSet<String> expectedEnvIds = new NonNullLinkedHashSet<>();
        expectedEnvIds.add(environment1.getId());
        expectedEnvIds.add(environment4.getId());

        int updated = environmentCurator.setConsumersEnvironments(List.of(consumer1.getUuid(),
            consumer2.getUuid()), expectedEnvIds);

        assertThat(updated).isEqualTo(2);
        Map<String, List<String>> output = this.environmentCurator
            .findEnvironmentsOf(List.of(consumer1.getId(), consumer2.getId()));

        assertThat(output).hasSize(2);
        assertThat(output.get(consumer1.getId()))
            .containsExactlyElementsOf(expectedEnvIds);

        assertThat(output.get(consumer2.getId()))
            .containsExactlyElementsOf(expectedEnvIds);
    }

    @Test
    void setConsumersEnvironmentsWithMultiplePartitions() {
        this.config.setProperty(DatabaseConfigFactory.IN_OPERATOR_BLOCK_SIZE, "4");
        this.config.setProperty(DatabaseConfigFactory.QUERY_PARAMETER_LIMIT, "4");

        Owner owner = this.createOwner(TestUtil.randomString());
        Consumer consumer1 = this.createConsumer(owner);
        Consumer consumer2 = this.createConsumer(owner);
        Consumer consumer3 = this.createConsumer(owner);
        Consumer consumer4 = this.createConsumer(owner);
        Consumer consumer5 = this.createConsumer(owner);

        Content content1 = this.createContent("c1", "c1");
        Content content2 = this.createContent("c2", "c2");

        Environment environment1 = this.createEnvironment(
            owner, "test_env-1", "test_env-1", null, null, List.of(content1));
        Environment environment2 = this.createEnvironment(
            owner, "test_env-2", "test_env-2", null, null, List.of(content2));

        consumer1.addEnvironment(environment1);
        consumer2.addEnvironment(environment1);
        consumer3.addEnvironment(environment1);
        consumer4.addEnvironment(environment1);
        consumer5.addEnvironment(environment1);

        consumer1 = consumerCurator.saveOrUpdate(consumer1);
        consumer2 = consumerCurator.saveOrUpdate(consumer2);
        consumer3 = consumerCurator.saveOrUpdate(consumer3);
        consumer4 = consumerCurator.saveOrUpdate(consumer4);
        consumer5 = consumerCurator.saveOrUpdate(consumer5);

        NonNullLinkedHashSet<String> expectedEnvIds = new NonNullLinkedHashSet<>();
        expectedEnvIds.add(environment2.getId());

        int updated = environmentCurator.setConsumersEnvironments(List.of(consumer1.getUuid(),
            consumer2.getUuid(), consumer3.getUuid(), consumer4.getUuid(), consumer5.getUuid()),
            expectedEnvIds);

        assertThat(updated).isEqualTo(5);
        Map<String, List<String>> output = this.environmentCurator
            .findEnvironmentsOf(List.of(consumer1.getId(), consumer2.getId(), consumer3.getId(),
                consumer4.getId(), consumer5.getId()));

        assertThat(output).hasSize(5);
        assertThat(output.get(consumer1.getId()))
            .containsExactlyElementsOf(expectedEnvIds);

        assertThat(output.get(consumer2.getId()))
            .containsExactlyElementsOf(expectedEnvIds);

        assertThat(output.get(consumer3.getId()))
            .containsExactlyElementsOf(expectedEnvIds);

        assertThat(output.get(consumer4.getId()))
            .containsExactlyElementsOf(expectedEnvIds);

        assertThat(output.get(consumer5.getId()))
            .containsExactlyElementsOf(expectedEnvIds);
    }

    @Test
    void setConsumersEnvironmentsWithEnvQueryParametersExceedingLimit() {
        this.config.setProperty(DatabaseConfigFactory.IN_OPERATOR_BLOCK_SIZE, "2");
        this.config.setProperty(DatabaseConfigFactory.QUERY_PARAMETER_LIMIT, "3");

        NonNullLinkedHashSet<String> expectedEnvIds = new NonNullLinkedHashSet<>();
        expectedEnvIds.add("env-1");
        expectedEnvIds.add("env-2");

        assertThatExceptionOfType(RuntimeException.class).isThrownBy(() -> environmentCurator
            .setConsumersEnvironments(List.of("c1"), expectedEnvIds));
    }

    @Test
    void setConsumersEnvironmentsWithEnvQueryParametersEqualsLimit() {
        this.config.setProperty(DatabaseConfigFactory.IN_OPERATOR_BLOCK_SIZE, "2");
        this.config.setProperty(DatabaseConfigFactory.QUERY_PARAMETER_LIMIT, "3");

        NonNullLinkedHashSet<String> expectedEnvIds = new NonNullLinkedHashSet<>();
        expectedEnvIds.add("env-1");

        assertThatExceptionOfType(RuntimeException.class).isThrownBy(() -> environmentCurator
            .setConsumersEnvironments(List.of("c1"), expectedEnvIds));
    }

}
