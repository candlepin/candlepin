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

import org.candlepin.model.Consumer;
import org.candlepin.model.Pool;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


class TrustedUserPrincipalTest {
    private TrustedUserPrincipal principal;

    @BeforeEach
    void init() {
        principal = new TrustedUserPrincipal("admin");
    }

    @Test
    void name() {
        assertThat(principal.getPrincipalName()).isEqualTo("admin");
        assertThat(principal.getPrincipalName()).isEqualTo(principal.getUsername());
    }

    @Test
    void username() {
        assertThat(principal.getUsername()).isEqualTo("admin");
        assertThat(principal.getUsername()).isEqualTo(principal.getPrincipalName());
    }

    @Test
    void type() {
        assertThat(principal.getType()).isEqualTo("trusteduser");
    }

    @Test
    void hasFullAccess() {
        assertThat(principal.hasFullAccess()).isTrue();
    }

    @Test
    void authMethod() {
        assertThat(principal.getAuthenticationMethod()).isEqualTo(AuthenticationMethod.TRUSTED_USER);
    }

    @Test
    void access() {
        Consumer c = mock(Consumer.class);
        Pool p = mock(Pool.class);
        assertThat(principal.canAccess(c, SubResource.NONE, Access.ALL)).isTrue();
        assertThat(principal.canAccess(null, SubResource.NONE, Access.NONE)).isTrue();
        assertThat(principal.canAccessAll(null, SubResource.NONE, Access.NONE)).isTrue();
        assertThat(principal.canAccess(p, SubResource.NONE, Access.ALL)).isTrue();
        assertThat(principal.canAccess("always true", SubResource.NONE, Access.READ_ONLY)).isTrue();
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
        TrustedUserPrincipal tup = new TrustedUserPrincipal("admin");
        assertThat(tup).isEqualTo(principal);
    }

    @Test
    void equalsDifferentConsumer() {
        TrustedUserPrincipal tup = new TrustedUserPrincipal("donald");
        assertThat(tup).isNotEqualTo(principal);
    }
}
