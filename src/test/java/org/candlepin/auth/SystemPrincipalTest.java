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

import org.candlepin.model.Entitlement;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


class SystemPrincipalTest {

    private SystemPrincipal principal;

    @BeforeEach
    void init() {
        principal = new SystemPrincipal();
    }

    @Test
    void fullAccess() {
        assertThat(principal.hasFullAccess()).isTrue();
    }

    @Test
    void canAccessEntities() {
        Entitlement e = mock(Entitlement.class);
        assertThat(principal.canAccess(e, SubResource.NONE, Access.ALL)).isTrue();
    }

    @Test
    void type() {
        assertThat(principal.getType()).isEqualTo("system");
    }

    @Test
    void name() {
        assertThat(principal.getPrincipalName()).isEqualTo("System");
    }
}
