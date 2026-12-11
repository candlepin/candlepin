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

import org.junit.jupiter.api.Test;


class ReleaseTest {
    @Test
    void equals() {
        Release rl = new Release("24.1");
        Release rl1 = new Release("24.1");
        Release rl2 = new Release("18.9");

        assertThat(rl1).isEqualTo(rl);
        assertThat(rl2).isNotEqualTo(rl);
        assertThat(rl).isNotEqualTo("345345");

        Release rlE = new Release("");
        Release rlE2 = new Release("");

        assertThat(rlE2).isEqualTo(rlE);
        assertThat(rl).isEqualTo(rl);
        assertThat(rlE).isNotEqualTo(rl);
    }

    @Test
    void nullEquals() {
        Release r = new Release(null);
        Release r1 = new Release("2.0");

        assertThat(r1).isNotEqualTo(r);
        assertThat(r).isNotEqualTo(r1);
        assertThat(r).isEqualTo(r);
        assertThat(r1).isEqualTo(r1);
    }
}
