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

import org.candlepin.auth.permissions.OwnerPermission;
import org.candlepin.auth.permissions.Permission;
import org.candlepin.model.Owner;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;


class UserPrincipalTest {
    private Owner owner;
    private OwnerPermission ownerPerm;
    private UserPrincipal user;

    @BeforeEach
    void init() {
        owner = mock(Owner.class);
        ownerPerm = mock(OwnerPermission.class);
        user = new UserPrincipal("icup", null, true);
    }

    @Test
    void usernameMatches() {
        assertThat(user.getUsername()).isEqualTo("icup");
        assertThat(user.getPrincipalName()).isEqualTo(user.getUsername());
    }

    @Test
    void defaultsToAdmin() {
        assertThat(user.hasFullAccess()).isTrue();
    }

    @Test
    void shouldNotBeAnAdmin() {
        UserPrincipal up = new UserPrincipal("notadmin", null, false);
        assertThat(up.hasFullAccess()).isFalse();
    }

    @Test
    void accessOwnerGivenPermission() {
        when(owner.getId()).thenReturn("1");
        when(owner.getKey()).thenReturn("owner1");
        when(ownerPerm.getOwner()).thenReturn(owner);
        List<Permission> ops = new ArrayList<>();
        ops.add(ownerPerm);

        UserPrincipal up = new UserPrincipal("admin", ops, false);

        List<Owner> owners = up.getOwners();
        assertThat(owners).isNotNull();
        assertThat(owners.get(0)).isSameAs(owner);
    }

    @Test
    void accessOwnerKeysGivenPermission() {
        when(owner.getId()).thenReturn("1");
        when(owner.getKey()).thenReturn("owner1");
        when(ownerPerm.getOwner()).thenReturn(owner);
        List<Permission> ops = new ArrayList<>();
        ops.add(ownerPerm);

        UserPrincipal up = new UserPrincipal("admin", ops, false);

        List<String> keys = up.getOwnerKeys();
        assertThat(keys).isNotNull();
        assertThat(keys.get(0)).isEqualTo("owner1");
    }

    @Test
    void accessOwnerIdsGivenPermission() {
        when(owner.getId()).thenReturn("1");
        when(owner.getKey()).thenReturn("owner1");
        when(ownerPerm.getOwner()).thenReturn(owner);
        List<Permission> ops = new ArrayList<>();
        ops.add(ownerPerm);

        UserPrincipal up = new UserPrincipal("admin", ops, false);

        List<String> ids = up.getOwnerIds();
        assertThat(ids).isNotNull();
        assertThat(ids.get(0)).isEqualTo("1");
    }

    @Test
    void permsShouldNotAffectOwners() {
        List<Permission> perms = new ArrayList<>();
        perms.add(mock(Permission.class));
        UserPrincipal up = new UserPrincipal("admin", perms, false);
        assertThat(up.getOwners()).isEmpty();
    }

    @Test
    void equalsNull() {
        assertThat(user).isNotEqualTo(null);
    }

    @Test
    void equalsOtherObject() {
        assertThat(new Object()).isNotEqualTo(user);
    }

    @Test
    void equalsAnotherConsumerPrincipal() {
        UserPrincipal up = new UserPrincipal("icup", null, true);
        assertThat(up).isEqualTo(user);
    }

    @Test
    void equalsDifferentConsumer() {
        UserPrincipal up = new UserPrincipal("admin", null, true);
        assertThat(up).isNotEqualTo(user);
    }
}
