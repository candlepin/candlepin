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

import org.candlepin.auth.Access;
import org.candlepin.auth.permissions.PermissionFactory.PermissionType;
import org.candlepin.test.DatabaseTestFixture;
import org.candlepin.test.TestUtil;

import org.apache.commons.lang3.RandomStringUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;


class RoleTest extends DatabaseTestFixture {

    private Owner owner;

    @BeforeEach
    void setUp() throws Exception {
        owner = createOwner();
    }

    @Test
    void create() throws Exception {

        Role r = createRole(owner);

        Role lookedUp = roleCurator.get(r.getId());
        assertThat(lookedUp.getPermissions()).hasSize(1);
        assertThat(lookedUp.getUsers()).hasSize(1);
    }

    private Role createRole(Owner o) {
        User user = new User(RandomStringUtils.random(5), "pass");
        userCurator.create(user);

        PermissionBlueprint p = new PermissionBlueprint(PermissionType.OWNER, o,
            Access.ALL);

        Role r = new Role("role" + TestUtil.randomInt());
        r.addPermission(p);
        r.addUser(user);
        roleCurator.create(r);
        return r;
    }

    @Test
    void listForOwner() {
        Owner o2 = createOwner();

        Role r1 = createRole(owner);
        createRole(o2);

        List<Role> roles = roleCurator.listForOwner(owner);
        assertThat(roles).hasSize(1);
        assertThat(roles.get(0)).isEqualTo(r1);
        assertThat(roles.get(0).getUsers()).hasSize(1);
        assertThat(roles.get(0).getPermissions()).hasSize(1);
    }

    @Test
    void addPermission() {
        Role role = new Role("myrole");
        roleCurator.create(role);
        role.addPermission(new PermissionBlueprint(PermissionType.OWNER, owner, Access.ALL));
        roleCurator.flush();

        role = roleCurator.get(role.getId());
        assertThat(role.getPermissions()).hasSize(1);
        PermissionBlueprint perm = role.getPermissions().iterator().next();
        assertThat(perm.getId()).isNotNull();
    }

}
