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
package org.candlepin.katello;

import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.mock;

import org.candlepin.model.Role;
import org.candlepin.model.User;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


class KatelloUserServiceAdapterTest {

    private KatelloUserServiceAdapter kusa;

    @BeforeEach
    void init() {
        kusa = new KatelloUserServiceAdapter();
    }

    @Test
    void validateUser() {
        assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> kusa.validateUser("admin", "admin"));
    }

    @Test
    void createUser() {
        User user = mock(User.class);
        assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> kusa.createUser(user));
    }

    @Test
    void updateUser() {
        User user = mock(User.class);
        assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> kusa.updateUser("username", user));
    }

    @Test
    void deleteUser() {
        assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> kusa.deleteUser("username"));
    }

    @Test
    void findByLogin() throws Exception {
        assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> kusa.findByLogin("admin"));
    }

    @Test
    void listUsers() {
        assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> kusa.listUsers());
    }

    @Test
    void createRole() throws Exception {
        Role r = mock(Role.class);
        assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> kusa.createRole(r));
    }

    @Test
    void updateRole() {
        Role r = mock(Role.class);
        assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> kusa.updateRole("role name", r));
    }

    @Test
    void deleteRole() {
        assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> kusa.deleteRole("roleid"));
    }

    @Test
    void addUserToRole() {
        assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> kusa.addUserToRole("role name", "username"));
    }

    @Test
    void removeUserFromRole() {
        assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> kusa.removeUserFromRole("role name", "username"));
    }

    @Test
    void getRole() throws Exception {
        assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> kusa.getRole("roleid"));
    }

    @Test
    void listRoles() {
        assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> kusa.listRoles());
    }
}
