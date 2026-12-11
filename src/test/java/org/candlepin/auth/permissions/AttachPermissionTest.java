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
package org.candlepin.auth.permissions;

import static org.assertj.core.api.Assertions.assertThat;

import org.candlepin.auth.Access;
import org.candlepin.auth.SubResource;
import org.candlepin.model.Owner;
import org.candlepin.model.Pool;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


class AttachPermissionTest {

    private AttachPermission perm;
    private Owner owner;

    @BeforeEach
    void init() {
        owner = new Owner()
            .setKey("ownerkey")
            .setDisplayName("My Org");

        perm = new AttachPermission(owner);
    }

    @Test
    void allowsGetPool() {
        Pool p = new Pool();
        p.setOwner(owner);
        assertThat(perm.canAccess(p, SubResource.NONE, Access.READ_ONLY)).isTrue();
    }

    @Test
    void blocksModifyPool() {
        Pool p = new Pool();
        p.setOwner(owner);
        assertThat(perm.canAccess(p, SubResource.NONE, Access.ALL)).isFalse();
    }

    @Test
    void allowsBindToOrgPools() {
        Pool p = new Pool();
        p.setOwner(owner);
        assertThat(perm.canAccess(p, SubResource.ENTITLEMENTS, Access.CREATE)).isTrue();
    }

    @Test
    void blocksBindToOtherOrgPools() {
        Pool p = new Pool();
        Owner owner2 = new Owner()
            .setKey("someother")
            .setDisplayName("whatever");

        p.setOwner(owner2);
        assertThat(perm.canAccess(p, SubResource.ENTITLEMENTS, Access.CREATE)).isFalse();
    }

    @Test
    void blocksListEntitlementsInOrgPools() {
        Pool p = new Pool();
        p.setOwner(owner);
        assertThat(perm.canAccess(owner, SubResource.ENTITLEMENTS, Access.READ_ONLY)).isFalse();
    }

}
