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
package org.candlepin.auth.permissions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import org.candlepin.auth.Access;
import org.candlepin.auth.SubResource;
import org.candlepin.model.Consumer;
import org.candlepin.model.Entitlement;
import org.candlepin.model.Owner;
import org.candlepin.model.User;
import org.candlepin.test.TestUtil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.From;


class UsernameConsumersPermissionTest {

    private UsernameConsumersPermission perm;
    private Owner owner;
    private final String username = "bill";

    @BeforeEach
    void init() {
        User u = new User(username, "dontcare");
        owner = new Owner()
            .setId(TestUtil.randomString())
            .setKey("ownerkey")
            .setDisplayName("My Org");

        perm = new UsernameConsumersPermission(u, owner);
    }

    @Test
    void allowsUsernameConsumersModification() {
        Consumer c = new Consumer()
            .setName("consumer")
            .setUsername(username)
            .setOwner(owner);

        assertThat(perm.canAccess(c, SubResource.NONE, Access.ALL)).isTrue();
        assertThat(perm.canAccess(c, SubResource.NONE, Access.CREATE)).isTrue();
        assertThat(perm.canAccess(c, SubResource.NONE, Access.READ_ONLY)).isTrue();
    }

    @Test
    void allowsRegisterOrgConsumers() {
        Consumer c = new Consumer()
            .setName("consumer")
            .setUsername(username)
            .setOwner(owner);

        assertThat(perm.canAccess(owner, SubResource.CONSUMERS, Access.CREATE)).isTrue();
    }

    @Test
    void disallowsRegistrationToOrgWithoutCreatePermission() {
        Owner owner2 = new Owner()
            .setId(TestUtil.randomString())
            .setKey("ownerkey2")
            .setDisplayName("My Org 2");

        assertThat(perm.canAccess(owner2, SubResource.CONSUMERS, Access.CREATE)).isFalse();
    }

    @Test
    void allowsListOrgConsumers() {
        Consumer c = new Consumer()
            .setName("consumer")
            .setUsername(username)
            .setOwner(owner);

        assertThat(perm.canAccess(owner, SubResource.CONSUMERS, Access.READ_ONLY)).isTrue();
    }

    @Test
    void blocksAccessToOrgPools() {
        // Such a user probably has an owner permission which allows this, but this
        // permission should not grant it itself:
        assertThat(perm.canAccess(owner, SubResource.POOLS, Access.READ_ONLY)).isFalse();
    }

    @Test
    void blocksAccessToOrg() {
        assertThat(perm.canAccess(owner, SubResource.NONE, Access.READ_ONLY)).isFalse();
        assertThat(perm.canAccess(owner, SubResource.NONE, Access.ALL)).isFalse();
        assertThat(perm.canAccess(owner, SubResource.NONE, Access.CREATE)).isFalse();
    }

    @Test
    void blocksConsumersInOtherOrgDespiteSameUsername() {
        Owner other = new Owner()
            .setId(TestUtil.randomString())
            .setKey("ownerkey2")
            .setDisplayName("My Org 2");

        Consumer c = new Consumer()
            .setName("consumer")
            .setUsername(username)
            .setOwner(other);

        assertThat(perm.canAccess(c, SubResource.NONE, Access.READ_ONLY)).isFalse();
        assertThat(perm.canAccess(c, SubResource.NONE, Access.ALL)).isFalse();
    }

    @Test
    void blocksOtherUsernameConsumers() {
        Consumer c = new Consumer()
            .setName("consumer")
            .setUsername("somebodyelse")
            .setOwner(owner);

        assertThat(perm.canAccess(c, SubResource.NONE, Access.READ_ONLY)).isFalse();
        assertThat(perm.canAccess(c, SubResource.NONE, Access.ALL)).isFalse();
    }

    @Test
    void allowsUsernameConsumersUnbind() {
        Consumer c = new Consumer()
            .setName("consumer")
            .setUsername(username)
            .setOwner(owner);

        Entitlement e = new Entitlement();
        e.setOwner(owner);
        e.setConsumer(c);
        assertThat(perm.canAccess(e, SubResource.NONE, Access.ALL)).isTrue();
    }

    @Test
    void blocksOtherUsernameConsumersUnbind() {
        Consumer c = new Consumer()
            .setName("consumer")
            .setUsername("somebodyelse")
            .setOwner(owner);

        Entitlement e = new Entitlement();
        e.setOwner(owner);
        e.setConsumer(c);
        assertThat(perm.canAccess(e, SubResource.NONE, Access.ALL)).isFalse();
    }

    @Test
    void shouldNotReturnQueryRestrictionsWhenEntityIsNotConsumer() {
        assertThat(perm.getQueryRestriction(Owner.class, mock(CriteriaBuilder.class), mock(From.class))).isNull();
    }
}
