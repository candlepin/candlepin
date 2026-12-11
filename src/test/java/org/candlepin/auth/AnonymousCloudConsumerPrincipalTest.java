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
package org.candlepin.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.candlepin.auth.permissions.AnonymousCloudConsumerPermission;
import org.candlepin.auth.permissions.Permission;
import org.candlepin.model.AnonymousCloudConsumer;
import org.candlepin.test.TestUtil;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;


class AnonymousCloudConsumerPrincipalTest {

    @Test
    void anonymousCloudConsumerPrincipalTestConstructorWithNullConsumer() {
        assertThatExceptionOfType(NullPointerException.class).isThrownBy(() -> new AnonymousCloudConsumerPrincipal(null));
    }

    @Test
    void anonymousCloudConsumerPrincipalPermissions() {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setId("id")
            .setUuid("uuid")
            .setCloudAccountId("cloudAccountId")
            .setCloudInstanceId("instanceId")
            .setProductIds(List.of("productId"))
            .setCloudProviderShortName(TestUtil.randomString());

        AnonymousCloudConsumerPrincipal principal = new AnonymousCloudConsumerPrincipal(consumer);

        assertThat(principal.permissions)
            .singleElement()
            .returns(AnonymousCloudConsumerPermission.class, Permission::getClass);
    }

    @Test
    void getAnonymousCloudConsumer() {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setId("id")
            .setUuid("uuid")
            .setCloudAccountId("cloudAccountId")
            .setCloudInstanceId("instanceId")
            .setProductIds(List.of("productId"))
            .setCloudProviderShortName(TestUtil.randomString());

        AnonymousCloudConsumerPrincipal principal = new AnonymousCloudConsumerPrincipal(consumer);

        assertThat(principal)
            .returns(consumer, AnonymousCloudConsumerPrincipal::getAnonymousCloudConsumer);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { "username" })
    void getUsername(String expectedUsername) {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setId("id")
            .setUuid("uuid")
            .setCloudAccountId("cloudAccountId")
            .setCloudInstanceId("instanceId")
            .setProductIds(List.of("productId"))
            .setCloudProviderShortName(TestUtil.randomString());

        AnonymousCloudConsumerPrincipal principal =
            new AnonymousCloudConsumerPrincipal(consumer, expectedUsername);

        assertThat(principal)
            .returns(expectedUsername, AnonymousCloudConsumerPrincipal::getUsername);
    }

    @Test
    void getType() {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setId("id")
            .setUuid("uuid")
            .setCloudAccountId("cloudAccountId")
            .setCloudInstanceId("instanceId")
            .setProductIds(List.of("productId"))
            .setCloudProviderShortName(TestUtil.randomString());

        AnonymousCloudConsumerPrincipal principal = new AnonymousCloudConsumerPrincipal(consumer);

        assertThat(principal)
            .returns("anonymouscloudconsumer", AnonymousCloudConsumerPrincipal::getType);
    }

    @Test
    void hasFullAccess() {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setId("id")
            .setUuid("uuid")
            .setCloudAccountId("cloudAccountId")
            .setCloudInstanceId("instanceId")
            .setProductIds(List.of("productId"))
            .setCloudProviderShortName(TestUtil.randomString());

        AnonymousCloudConsumerPrincipal principal = new AnonymousCloudConsumerPrincipal(consumer);

        assertThat(principal.hasFullAccess()).isFalse();
    }

    @Test
    void getName() {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setId("id")
            .setUuid("uuid")
            .setCloudAccountId("cloudAccountId")
            .setCloudInstanceId("instanceId")
            .setProductIds(List.of("productId"))
            .setCloudProviderShortName(TestUtil.randomString());

        AnonymousCloudConsumerPrincipal principal = new AnonymousCloudConsumerPrincipal(consumer);

        assertThat(principal)
            .returns(consumer.getUuid(), AnonymousCloudConsumerPrincipal::getName);
    }

    @Test
    void equalsWithSelf() {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setId("id")
            .setUuid("uuid")
            .setCloudAccountId("cloudAccountId")
            .setCloudInstanceId("instanceId")
            .setProductIds(List.of("productId"))
            .setCloudProviderShortName(TestUtil.randomString());

        AnonymousCloudConsumerPrincipal principal = new AnonymousCloudConsumerPrincipal(consumer);

        assertThat(principal).isEqualTo(principal);
    }

    @Test
    void equalsWithNull() {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setId("id")
            .setUuid("uuid")
            .setCloudAccountId("cloudAccountId")
            .setCloudInstanceId("instanceId")
            .setProductIds(List.of("productId"))
            .setCloudProviderShortName(TestUtil.randomString());

        AnonymousCloudConsumerPrincipal principal = new AnonymousCloudConsumerPrincipal(consumer);

        assertThat(principal).isNotEqualTo(null);
    }

    @Test
    void equalsWithOtherClass() {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setId("id")
            .setUuid("uuid")
            .setCloudAccountId("cloudAccountId")
            .setCloudInstanceId("instanceId")
            .setProductIds(List.of("productId"))
            .setCloudProviderShortName(TestUtil.randomString());

        AnonymousCloudConsumerPrincipal principal = new AnonymousCloudConsumerPrincipal(consumer);

        assertThat(principal).isNotEqualTo(List.of());
    }

    @Test
    void equalsWithOtherUuid() {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setId("id")
            .setUuid("uuid")
            .setCloudAccountId("cloudAccountId")
            .setCloudInstanceId("instanceId")
            .setProductIds(List.of("productId"))
            .setCloudProviderShortName(TestUtil.randomString());

        AnonymousCloudConsumerPrincipal principal = new AnonymousCloudConsumerPrincipal(consumer);

        assertThat(principal).isNotEqualTo("unknown-uuid");
    }

    @Test
    void equalsWithSameAnonymousCloudConsumer() {
        AnonymousCloudConsumer consumer1 = new AnonymousCloudConsumer()
            .setId("id")
            .setUuid("uuid")
            .setCloudAccountId("cloudAccountId")
            .setCloudInstanceId("instanceId")
            .setProductIds(List.of("productId"))
            .setCloudProviderShortName(TestUtil.randomString());

        AnonymousCloudConsumer consumer2 = new AnonymousCloudConsumer()
            .setId("id")
            .setUuid("uuid")
            .setCloudAccountId("cloudAccountId")
            .setCloudInstanceId("instanceId")
            .setProductIds(List.of("productId"))
            .setCloudProviderShortName(TestUtil.randomString());

        AnonymousCloudConsumerPrincipal principal1 = new AnonymousCloudConsumerPrincipal(consumer1);
        AnonymousCloudConsumerPrincipal principal2 = new AnonymousCloudConsumerPrincipal(consumer2);

        assertThat(principal2).isEqualTo(principal1);
    }

}
