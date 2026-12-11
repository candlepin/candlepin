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

package org.candlepin.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.candlepin.model.Consumer;
import org.candlepin.model.ConsumerCurator;
import org.candlepin.model.ContentAccessCertificateCurator;
import org.candlepin.model.EnvironmentCurator;
import org.candlepin.model.Owner;
import org.candlepin.util.NonNullLinkedHashSet;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;


@ExtendWith(MockitoExtension.class)
class ConsumerManagerTest {

    @Mock
    private ConsumerCurator consumerCurator;
    @Mock
    private ContentAccessCertificateCurator contentAccessCertificateCurator;
    @Mock
    private EnvironmentCurator envCurator;

    @Test
    void updateLastCheckInWithNullArgument() {
        ConsumerManager consumerManager = buildConsumerManager();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> consumerManager.updateLastCheckIn(null));
    }

    @ParameterizedTest(name = "{displayName} {index}: {0} {1}")
    @NullAndEmptySource
    void setConsumersEnvironmentsWithNullOrEmptyConsumerUuids(List<String> consumerUuids) {
        Owner owner = new Owner()
            .setKey("owner");

        ConsumerManager consumerManager = buildConsumerManager();
        NonNullLinkedHashSet<String> envIds = new NonNullLinkedHashSet<>();
        envIds.add("env-id");

        Set<String> actual = consumerManager
            .setConsumersEnvironments(owner, consumerUuids, envIds);

        assertThat(actual)
            .isEmpty();
    }

    @Test
    void setConsumersEnvironmentsWithNullEnvironmentIds() {
        Owner owner = new Owner()
            .setKey("owner");
        ConsumerManager consumerManager = buildConsumerManager();

        Set<String> actual = consumerManager.setConsumersEnvironments(owner, List.of("consumer-uuid"), null);
        assertThat(actual)
            .isEmpty();
    }

    @Test
    void setConsumersEnvironmentsWithNullOwner() {
        ConsumerManager consumerManager = buildConsumerManager();
        NonNullLinkedHashSet<String> envIds = new NonNullLinkedHashSet<>();
        envIds.add("env-id");

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() ->
            consumerManager.setConsumersEnvironments(null, List.of("consumer-uuid"), envIds));
    }

    @Test
    @SuppressWarnings("unchecked")
    void setConsumersEnvironmentsWithAllConsumersAlreadyInEnvironments() {
        Owner owner = new Owner()
            .setKey("owner");

        List<String> consumerUuids = List.of("consumer-1", "consumer-2");
        List<String> envIds = new ArrayList<>();
        envIds.add("env-1");
        envIds.add("env-2");
        NonNullLinkedHashSet<String> envIdsHashSet = new NonNullLinkedHashSet<>();
        envIdsHashSet.addAll(envIds);

        Map<String, List<String>> consumerUuidToEnvs = new HashMap<>();
        consumerUuidToEnvs.put(consumerUuids.get(0), envIds);
        consumerUuidToEnvs.put(consumerUuids.get(1), envIds);

        doReturn(consumerUuidToEnvs).when(envCurator).findEnvironmentsOf(consumerUuids);

        ConsumerManager consumerManager = buildConsumerManager();
        Set<String> actual = consumerManager.setConsumersEnvironments(owner, consumerUuids, envIdsHashSet);

        verify(consumerCurator, never()).merge(any(Consumer.class));
        verify(contentAccessCertificateCurator, never()).deleteForConsumers(any(Collection.class));

        assertThat(actual)
            .isEmpty();
    }

    @Test
    @SuppressWarnings("unchecked")
    void setConsumersEnvironmentsWithDifferentPriorityOrder() {
        Owner owner = new Owner()
            .setKey("owner");

        String consumerUuidWithDifferentPriority = "consumer-uuid-1";
        String consumerUuidWithSamePriority = "consumer-uuid-2";
        Set<String> consumerUuids = Set.of(consumerUuidWithDifferentPriority, consumerUuidWithSamePriority);
        NonNullLinkedHashSet<String> envIds = new NonNullLinkedHashSet<>();
        envIds.add("env-1");
        envIds.add("env-2");

        Map<String, List<String>> consumerUuidToEnvs = new HashMap<>();
        consumerUuidToEnvs.put(consumerUuidWithDifferentPriority, List.of("env-2", "env-1"));
        consumerUuidToEnvs.put(consumerUuidWithSamePriority, List.of("env-1", "env-2"));

        doReturn(consumerUuidToEnvs).when(envCurator).findEnvironmentsOf(any(Collection.class));

        ConsumerManager consumerManager = buildConsumerManager();
        Set<String> actual = consumerManager.setConsumersEnvironments(owner, consumerUuids, envIds);

        verify(envCurator).setConsumersEnvironments(Set.of(consumerUuidWithDifferentPriority), envIds);
        verify(contentAccessCertificateCurator).deleteForConsumers(Set.of(consumerUuidWithDifferentPriority));

        assertThat(actual)
            .isNotNull()
            .singleElement()
            .isEqualTo(consumerUuidWithDifferentPriority);
    }

    @Test
    void setConsumersEnvironmentsWithEmptyEnvironmentIds() {
        Owner owner = new Owner()
            .setKey("owner");

        String consumer1Uuid = "consumer-1-uuid";
        String consumer2Uuid = "consumer-2-uuid";
        List<String> consumerUuids = List.of(consumer1Uuid, consumer2Uuid);
        NonNullLinkedHashSet<String> envIds = new NonNullLinkedHashSet<>();

        ConsumerManager consumerManager = buildConsumerManager();
        Set<String> actual = consumerManager.setConsumersEnvironments(owner, consumerUuids, envIds);

        assertThat(actual)
            .containsAll(consumerUuids);

        verify(envCurator).setConsumersEnvironments(consumerUuids, envIds);
    }

    @Test
    @SuppressWarnings("unchecked")
    void setConsumersEnvironments() {
        Owner owner = new Owner()
            .setKey("owner");

        String consumer1Uuid = "consumer-1-uuid";
        String consumer2Uuid = "consumer-2-uuid";
        Set<String> consumerUuids = Set.of(consumer1Uuid, consumer2Uuid);
        NonNullLinkedHashSet<String> envIds = new NonNullLinkedHashSet<>();
        envIds.add("env-1");
        envIds.add("env-2");

        Map<String, List<String>> consumerUuidToEnvs = new HashMap<>();
        consumerUuidToEnvs.put(consumer1Uuid, List.of("env-1"));

        doReturn(consumerUuidToEnvs).when(envCurator).findEnvironmentsOf(any(Collection.class));

        ConsumerManager consumerManager = buildConsumerManager();
        Set<String> actual = consumerManager.setConsumersEnvironments(owner, consumerUuids, envIds);

        verify(envCurator).setConsumersEnvironments(consumerUuids, envIds);
        verify(contentAccessCertificateCurator).deleteForConsumers(consumerUuids);

        assertThat(actual)
            .containsAll(consumerUuids);
    }

    private ConsumerManager buildConsumerManager() {
        return new ConsumerManager(consumerCurator, contentAccessCertificateCurator, envCurator);
    }

}
