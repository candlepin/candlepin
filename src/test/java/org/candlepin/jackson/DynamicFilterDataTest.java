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
package org.candlepin.jackson;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;


/**
 * DynamicFilterDataTest
 */
@ExtendWith(MockitoExtension.class)
class DynamicFilterDataTest {

    @Test
    void simpleAllowlistFiltering() {
        DynamicFilterData filterData = new DynamicFilterData(true);
        filterData.includeAttribute("bacon");

        assertThat(filterData.isAttributeExcluded("spinach")).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("spinach"))).isTrue();
        assertThat(filterData.isAttributeExcluded("bacon")).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("bacon"))).isFalse();
    }

    @Test
    void multiLevelAllowlistFiltering() {
        DynamicFilterData filterData = new DynamicFilterData(true);
        filterData.includeAttribute("bacon.egg");

        assertThat(filterData.isAttributeExcluded("spinach")).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("spinach"))).isTrue();
        assertThat(filterData.isAttributeExcluded("bacon")).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("bacon"))).isFalse();

        assertThat(filterData.isAttributeExcluded("bacon.spinach")).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("bacon", "spinach"))).isTrue();
        assertThat(filterData.isAttributeExcluded("spinach.bacon")).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("spinach", "bacon"))).isTrue();
        assertThat(filterData.isAttributeExcluded("bacon.egg")).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("bacon", "egg"))).isFalse();

        assertThat(filterData.isAttributeExcluded("spinach.bacon.egg.cheese")).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("spinach", "bacon", "egg", "cheese"))).isTrue();
        assertThat(filterData.isAttributeExcluded("bacon.egg.cheese")).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("bacon", "egg", "cheese"))).isFalse();
    }

    @Test
    void simpleBlocklistFiltering() {
        DynamicFilterData filterData = new DynamicFilterData(false);
        filterData.excludeAttribute("bacon");

        assertThat(filterData.isAttributeExcluded("spinach")).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("spinach"))).isFalse();
        assertThat(filterData.isAttributeExcluded("bacon")).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("bacon"))).isTrue();
    }

    @Test
    void multiLevelBlocklistFiltering() {
        DynamicFilterData filterData = new DynamicFilterData(false);
        filterData.excludeAttribute("bacon.egg");

        assertThat(filterData.isAttributeExcluded("spinach")).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("spinach"))).isFalse();
        assertThat(filterData.isAttributeExcluded("bacon")).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("bacon"))).isFalse();

        assertThat(filterData.isAttributeExcluded("bacon.spinach")).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("bacon", "spinach"))).isFalse();
        assertThat(filterData.isAttributeExcluded("spinach.bacon")).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("spinach", "bacon"))).isFalse();
        assertThat(filterData.isAttributeExcluded("bacon.egg")).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("bacon", "egg"))).isTrue();

        assertThat(filterData.isAttributeExcluded("spinach.bacon.egg.cheese")).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("spinach", "bacon", "egg", "cheese"))).isFalse();
        assertThat(filterData.isAttributeExcluded("bacon.egg.cheese")).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("bacon", "egg", "cheese"))).isTrue();
    }

    @Test
    void multiLevelDualFiltering() {
        DynamicFilterData filterData = new DynamicFilterData(false);
        filterData.includeAttribute("a.b1");
        filterData.includeAttribute("a.b2.d2");
        filterData.excludeAttribute("a.b1.c2");
        filterData.excludeAttribute("a.b2");

        // a: { b1: { c1, c2, c3 }, b2: { d1, d2, d3 } }

        assertThat(filterData.isAttributeExcluded("a")).isFalse();
        assertThat(filterData.isAttributeExcluded("a.b1")).isFalse();
        assertThat(filterData.isAttributeExcluded("a.b1.c1")).isFalse();
        assertThat(filterData.isAttributeExcluded("a.b1.c2")).isTrue();
        assertThat(filterData.isAttributeExcluded("a.b1.c3")).isFalse();
        assertThat(filterData.isAttributeExcluded("a.b2")).isFalse();
        assertThat(filterData.isAttributeExcluded("a.b2.d1")).isTrue();
        assertThat(filterData.isAttributeExcluded("a.b2.d2")).isFalse();
        assertThat(filterData.isAttributeExcluded("a.b2.d3")).isTrue();

        assertThat(filterData.isAttributeExcluded(Arrays.asList("a"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a", "b1"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a", "b1", "c1"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a", "b1", "c2"))).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a", "b1", "c3"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a", "b2"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a", "b2", "d1"))).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a", "b2", "d2"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a", "b2", "d3"))).isTrue();
    }

}
