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

import org.candlepin.model.Rules;
import org.candlepin.version.VersionUtil;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.PrintStream;
import java.util.Map;


public class VersionUtilTest {

    @AfterEach
    void tearDown() throws Exception {
        writeoutVersion("${version}", "${release}");
    }

    @Test
    void normalVersion() throws Exception {
        writeoutVersion("1.3.0", "1");

        Map<String, String> map = VersionUtil.getVersionMap();
        assertThat(map)
                .containsEntry("version", "1.3.0")
                .containsEntry("release", "1");
    }

    @Test
    void unknown() throws Exception {
        PrintStream ps = new PrintStream(new File(this.getClass()
            .getClassLoader().getResource("version.properties").toURI()));
        ps.println("corrupted");
        ps.close();

        Map<String, String> map = VersionUtil.getVersionMap();
        assertThat(map)
                .containsEntry("version", "Unknown")
                .containsEntry("release", "Unknown");
    }

    @Test
    void rulesCompatibility() {
        assertThat(VersionUtil.getRulesVersionCompatibility("0.4.0", "0.4.0")).isTrue();
        assertThat(VersionUtil.getRulesVersionCompatibility("0.4.0", "0.5.1")).isTrue();
        assertThat(VersionUtil.getRulesVersionCompatibility("0.4.0", "0.3.99")).isFalse();
    }

    @Test
    void rulesCompatibilityComplex() {
        assertThat(VersionUtil.getRulesVersionCompatibility("0.5.15", "0.5.2")).isFalse();
        assertThat(VersionUtil.getRulesVersionCompatibility("0.5.15", "0.5.5.2-1")).isFalse();
        assertThat(VersionUtil.getRulesVersionCompatibility("0.5.15", "adf25d9c")).isFalse();
        assertThat(VersionUtil.getRulesVersionCompatibility("0.5.15", "0a4d52b0")).isFalse();
        assertThat(VersionUtil.getRulesVersionCompatibility("0.5.15", "0.5.15-1hotfix")).isTrue();
        assertThat(VersionUtil.getRulesVersionCompatibility("0.5.15", "0.5.20")).isTrue();
    }

    @Test
    void rulesCompatibilityVsNull() {
        assertThat(VersionUtil.getRulesVersionCompatibility("0.5.15", null)).isFalse();
    }

    public static void writeoutVersion(String version, String release) throws Exception {
        PrintStream ps = new PrintStream(new File(Rules.class
            .getClassLoader().getResource("version.properties").toURI()));
        ps.println("version=" + version);
        ps.println("release=" + release);
        ps.close();
    }

}
