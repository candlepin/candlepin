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

import org.candlepin.model.Owner;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;


class CloudConsumerPrincipalTest {

    @Test
    void principalShouldFailWithNullOwner() {
        assertThatExceptionOfType(NullPointerException.class).isThrownBy(() -> new CloudConsumerPrincipal(null));
    }

    @Test
    void principalShouldHaveNoPermissions() {
        Owner owner = createOwner();

        CloudConsumerPrincipal principal = new CloudConsumerPrincipal(owner);

        assertThat(principal.permissions)
            .isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { "username" })
    void getUsername(String expectedUsername) {
        Owner owner = createOwner();

        CloudConsumerPrincipal principal = new CloudConsumerPrincipal(owner, expectedUsername);

        assertThat(principal)
            .returns(expectedUsername, Principal::getUsername);
    }

    @Test
    void getType() {
        Owner owner = createOwner();

        CloudConsumerPrincipal principal = new CloudConsumerPrincipal(owner);

        assertThat(principal)
            .returns("cloudconsumer", Principal::getType);
    }

    @Test
    void hasFullAccess() {
        Owner owner = createOwner();

        CloudConsumerPrincipal principal = new CloudConsumerPrincipal(owner);

        assertThat(principal.hasFullAccess()).isFalse();
    }

    @Test
    void getName() {
        Owner owner = createOwner();

        CloudConsumerPrincipal principal = new CloudConsumerPrincipal(owner);

        assertThat(principal)
            .returns(owner.getKey(), Principal::getName);
    }

    @Test
    void equalsWithSelf() {
        Owner owner = createOwner();

        CloudConsumerPrincipal principal = new CloudConsumerPrincipal(owner);

        assertThat(principal).isEqualTo(principal);
    }

    private Owner createOwner() {
        Owner owner = new Owner()
            .setId("id")
            .setKey("test_key")
            .setDisplayName("test owner");
        return owner;
    }
}
