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
package org.candlepin.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.candlepin.model.Consumer;
import org.candlepin.model.ConsumerType;
import org.candlepin.model.Entitlement;
import org.candlepin.model.Owner;
import org.candlepin.model.Pool;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;


class ConsumerPrincipalTest {

    private ConsumerPrincipal principal;
    private Consumer consumer;
    private Owner o;

    @BeforeEach
    void init() {
        o = mock(Owner.class);
        when(o.getKey()).thenReturn("donaldduck");
        when(o.getId()).thenReturn("dd-owner-id");

        consumer = mock(Consumer.class);
        when(consumer.getUuid()).thenReturn("consumer-uuid");
        when(consumer.getOwnerId()).thenReturn("donaldduck");

        principal = new ConsumerPrincipal(consumer, o);
    }

    @Test
    void noFullAccess() {
        assertThat(new ConsumerPrincipal(consumer, o).hasFullAccess()).isFalse();
    }

    @Test
    void nullAccess() {
        assertThat(new ConsumerPrincipal(consumer, o).canAccess(null, null, null)).isFalse();
        assertThat(new ConsumerPrincipal(consumer, o).canAccessAll(null, null, null)).isFalse();
    }

    @Test
    void type() {
        assertThat(principal.getType()).isEqualTo("consumer");
    }

    @Test
    void name() {
        when(consumer.getUuid()).thenReturn("ae5ba-some-name");
        assertThat(principal.getPrincipalName()).isEqualTo("ae5ba-some-name");
    }

    @Test
    void equalsNull() {
        assertThat(principal).isNotEqualTo(null);
    }

    @Test
    void equalsOtherObject() {
        assertThat(new Object()).isNotEqualTo(principal);
    }

    @Test
    void equalsAnotherConsumerPrincipal() {
        // create a new one with same consumer
        ConsumerPrincipal cp = new ConsumerPrincipal(consumer, o);
        assertThat(cp).isEqualTo(principal);
    }

    @Test
    void equalsDifferentConsumer() {
        ConsumerType ctype = new ConsumerType(ConsumerType.ConsumerTypeEnum.SYSTEM);
        ctype.setId("test-ctype");

        Owner newOwner = new Owner()
            .setId("o1-id")
            .setKey("o1")
            .setDisplayName("o1");

        Consumer c = new Consumer()
            .setName("Test Consumer")
            .setUsername("test-consumer")
            .setOwner(newOwner)
            .setType(ctype);

        ConsumerPrincipal cp = new ConsumerPrincipal(c, o);
        assertThat(cp).isNotEqualTo(principal);
    }

    @Test
    void getConsumer() {
        assertThat(consumer).isEqualTo(principal.getConsumer());
    }

    @Test
    void accessToConsumer() {
        Consumer c = mock(Consumer.class);
        when(c.getUuid()).thenReturn("consumer-uuid");
        assertThat(principal.canAccess(consumer, SubResource.NONE, Access.ALL)).isTrue();
    }

    @Test
    void accessToConsumerEntitlement() {
        Consumer c = mock(Consumer.class);
        when(c.getUuid()).thenReturn("consumer-uuid");
        Entitlement e = mock(Entitlement.class);
        when(e.getConsumer()).thenReturn(c);

        assertThat(principal.canAccess(e, SubResource.NONE, Access.ALL)).isTrue();
    }

    @Test
    void accessToMultipleConsumerEntitlements() {
        Consumer c = mock(Consumer.class);
        when(c.getUuid()).thenReturn("consumer-uuid");
        List<Entitlement> entitlements = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            Entitlement e = mock(Entitlement.class);
            when(e.getConsumer()).thenReturn(c);
            entitlements.add(e);
        }

        assertThat(principal.canAccessAll(entitlements, SubResource.NONE, Access.ALL)).isTrue();
    }

    @Test
    void denyAccessToOtherConsumerEntitlements() {
        Consumer c = mock(Consumer.class);
        Consumer c0 = mock(Consumer.class);
        when(c.getUuid()).thenReturn("consumer-uuid");
        when(c0.getUuid()).thenReturn("consumer-0-uuid");
        List<Entitlement> entitlements = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            Entitlement e = mock(Entitlement.class);
            if (i == 3) {
                when(e.getConsumer()).thenReturn(c0);
            }
            else {
                when(e.getConsumer()).thenReturn(c);
            }
            entitlements.add(e);
        }

        assertThat(principal.canAccessAll(entitlements, SubResource.NONE, Access.ALL)).isFalse();
    }

    @Test
    void accessToPools() {
        Pool p = mock(Pool.class);
        when(p.getOwner()).thenReturn(o);

        assertThat(principal.canAccess(p, SubResource.ENTITLEMENTS, Access.CREATE)).isTrue();
    }

    @Test
    void accessToBindToPool() {
        Pool p = mock(Pool.class);
        when(p.getOwner()).thenReturn(o);

        assertThat(principal.canAccess(p, SubResource.ENTITLEMENTS, Access.CREATE)).isTrue();
        assertThat(principal.canAccess(p, SubResource.ENTITLEMENTS, Access.READ_ONLY)).isFalse();
    }

    @Test
    void noAccessToListEntitlementsInPool() {
        Pool p = mock(Pool.class);
        when(p.getOwner()).thenReturn(o);

        assertThat(principal.canAccess(p, SubResource.ENTITLEMENTS, Access.READ_ONLY)).isFalse();
    }
}
