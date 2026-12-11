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
package org.candlepin.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import java.util.Set;


class ArchTest {

    @Test
    void parseArches() {
        Set<String> arches = Arch.parseArches("x86,x86_64,ia64,s390x,ppc,s390,ppc64");
        assertThat(arches)
                .contains("x86")
                .contains("x86_64")
                .contains("ia64")
                .contains("s390x")
                .contains("ppc")
                .contains("s390")
                .contains("ppc64")
                .hasSize(7);
    }

    @Test
    void parseArchesTrailingComma() {
        Set<String> arches = Arch.parseArches("x86,x86_64,ia64,s390x,ppc,s390,ppc64,");
        assertThat(arches)
                .contains("x86")
                .contains("x86_64")
                .contains("ia64")
                .contains("s390x")
                .contains("ppc")
                .contains("s390")
                .contains("ppc64")
                .hasSize(7);
    }

    @Test
    void parseArchesLeadingComma() {
        String archString = ",x86";
        Set<String> arches = Arch.parseArches(archString);
        assertThat(arches)
                .contains("x86")
                .hasSize(1);
    }

    @Test
    void parseArchesLeadingCommas() {
        String archString = ",,,,x86";
        Set<String> arches = Arch.parseArches(archString);
        assertThat(arches)
                .contains("x86")
                .hasSize(1);
    }

    @Test
    void parseArchesMultipleCommas() {
        String archString = "x86,,,x86_64, , ,s390x";
        Set<String> arches = Arch.parseArches(archString);
        assertThat(arches)
                .contains("x86")
                .hasSize(3);
    }

    @Test
    void parseArchesMultipleSpaces() {
        String archString = "x86,  x86_64,    , ,s390x   ";
        Set<String> arches = Arch.parseArches(archString);
        assertThat(arches)
                .contains("x86")
                .contains("x86_64")
                .contains("s390x")
                .hasSize(3);
    }

    @Test
    void parseArchesSpuriousWhitespace() {
        String archString = "  x86 ,   x86_64,ia64,s390x,ppc,s390,  ppc64,";
        Set<String> arches = Arch.parseArches(archString);
        assertThat(arches)
                .contains("x86")
                .contains("x86_64")
                .contains("ia64")
                .contains("s390x")
                .contains("ppc")
                .contains("s390")
                .contains("ppc64")
                .hasSize(7);
    }

    @Test
    void parseArchesEmptyString() {
        String archString = "";
        Set<String> arches = Arch.parseArches(archString);
        assertThat(arches).isEmpty();
    }

    @Test
    void parseArchesJustComma() {
        String archString = ",";
        Set<String> arches = Arch.parseArches(archString);
        assertThat(arches).isEmpty();
    }

    @Test
    void parseArchesDoubles() {
        String archString = "x86,x86,x86";
        Set<String> arches = Arch.parseArches(archString);
        assertThat(arches)
                .contains("x86")
                .hasSize(1);
    }

    @Test
    void parseArchesAll() {
        String archString = "ALL";
        Set<String> arches = Arch.parseArches(archString);
        assertThat(arches)
                .contains("ALL")
                .hasSize(1);
    }

    @Test
    void contentForConsumerExactMatch() {
        assertThat(Arch.contentForConsumer("i386", "i386")).isTrue();
    }

    @Test
    void contentForConsumerWrongArch() {
        assertThat(Arch.contentForConsumer("i386", "s390x")).isFalse();
    }

    @Test
    void contentFori686ForX8664() {
        assertThat(Arch.contentForConsumer("i686", "x86_64")).isFalse();
    }

    @Test
    void contentForConsumerX86Fori686() {
        assertThat(Arch.contentForConsumer("x86", "i686")).isTrue();
    }

    @Test
    void contentForConsumerX86Fori386() {
        assertThat(Arch.contentForConsumer("x86", "i386")).isTrue();
    }

    @Test
    void contentForConsumerX86ForX8664() {
        assertThat(Arch.contentForConsumer("x86", "x86_64")).isFalse();
    }

    @Test
    void contentForConsumerX86Fors390x() {
        assertThat(Arch.contentForConsumer("x86", "s390x")).isFalse();
    }

    @Test
    void contentForConsumeri386Fori686() {
        assertThat(Arch.contentForConsumer("i686", "i386")).isFalse();
    }

    @Test
    void contentForConsumeri686Fori586() {
        // an i586 can't use i686 content. Not that
        // RHEL or fedora run on an i586, but...
        assertThat(Arch.contentForConsumer("i686", "i586")).isFalse();
    }

    @Test
    void contentForConsumerPpcForPpc64() {
        assertThat(Arch.contentForConsumer("ppc", "ppc64")).isFalse();
    }

    @Test
    void contentForConsumerOthers() {
        assertThat(Arch.contentForConsumer("s390", "x86_64")).isFalse();
        assertThat(Arch.contentForConsumer("s390x", "x86_64")).isFalse();
        assertThat(Arch.contentForConsumer("ppc", "x86_64")).isFalse();
        assertThat(Arch.contentForConsumer("ppc64", "x86_64")).isFalse();
        assertThat(Arch.contentForConsumer("ia64", "x86_64")).isFalse();
        assertThat(Arch.contentForConsumer("arm", "x86_64")).isFalse();
    }

    @Test
    void contentForConsumerNoarch() {
        assertThat(Arch.contentForConsumer("noarch", "x86_64")).isTrue();
        assertThat(Arch.contentForConsumer("noarch", "i386")).isTrue();
        assertThat(Arch.contentForConsumer("noarch", "i586")).isTrue();
        assertThat(Arch.contentForConsumer("noarch", "i686")).isTrue();
        assertThat(Arch.contentForConsumer("noarch", "ia64")).isTrue();
        assertThat(Arch.contentForConsumer("noarch", "ppc")).isTrue();
        assertThat(Arch.contentForConsumer("noarch", "ppc64")).isTrue();
        assertThat(Arch.contentForConsumer("noarch", "s390x")).isTrue();
        assertThat(Arch.contentForConsumer("noarch", "s390")).isTrue();
        assertThat(Arch.contentForConsumer("noarch", "z80")).isTrue();
    }

    @Test
    void contentForConsumerAll() {
        assertThat(Arch.contentForConsumer("ALL", "x86_64")).isTrue();
        assertThat(Arch.contentForConsumer("ALL", "i386")).isTrue();
        assertThat(Arch.contentForConsumer("ALL", "i586")).isTrue();
        assertThat(Arch.contentForConsumer("ALL", "i686")).isTrue();
        assertThat(Arch.contentForConsumer("ALL", "ia64")).isTrue();
        assertThat(Arch.contentForConsumer("ALL", "ppc")).isTrue();
        assertThat(Arch.contentForConsumer("ALL", "ppc64")).isTrue();
        assertThat(Arch.contentForConsumer("ALL", "s390x")).isTrue();
        assertThat(Arch.contentForConsumer("ALL", "s390")).isTrue();
        assertThat(Arch.contentForConsumer("ALL", "z80")).isTrue();
    }
}
