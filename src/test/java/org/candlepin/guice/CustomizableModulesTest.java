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
package org.candlepin.guice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.candlepin.config.Configuration;
import org.candlepin.config.TestConfig;

import com.google.inject.Module;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

class CustomizableModulesTest {

    @Test
    void shouldLoadAndParseConfigurationFile() {
        Configuration config = TestConfig.custom(Map.of(
            "module.config.dummy_module", "org.candlepin.guice.DummyModuleForTesting"
        ));

        Set<Module> loaded = new CustomizableModules().load(config);

        assertThat(loaded).hasSize(1);
        assertThat(loaded.iterator().next()).isInstanceOf(DummyModuleForTesting.class);
    }

    @Test
    void shouldFailWhenConfigurationContainsMissingClass() {
        Configuration config = TestConfig.custom(Map.of(
            "module.config.broken_module", "org.candlepin.guice.NonExistentModule"
        ));

        // TODO: We should probably be more specific...
        assertThatExceptionOfType(RuntimeException.class).isThrownBy(() -> new CustomizableModules().load(config));
    }

}
