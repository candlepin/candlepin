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
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;


class MapViewTest {

    protected Map source;
    protected MapView testobj;

    @BeforeEach
    void init() {
        this.source = new HashMap();
        this.testobj = new MapView(this.source);
    }

    @Test
    void clear() {
        this.source.put("k1", "v1");
        this.source.put("k2", "v2");
        this.source.put("k3", "v3");

        assertThat(this.testobj.size()).isEqualTo(3);

        this.testobj.clear();
        assertThat(this.testobj.size()).isZero();
    }

    @Test
    void containsKey() {
        assertThat(this.testobj)
                .doesNotContainKey("k1")
                .doesNotContainKey("k2")
                .doesNotContainKey("k3")
                .doesNotContainKey("v1")
                .doesNotContainKey("v2")
                .doesNotContainKey("v3");

        this.source.put("k1", "v1");
        assertThat(this.testobj)
                .containsKey("k1")
                .doesNotContainKey("k2")
                .doesNotContainKey("k3")
                .doesNotContainKey("v1")
                .doesNotContainKey("v2")
                .doesNotContainKey("v3");

        this.source.put("k2", "v2");
        assertThat(this.testobj)
                .containsKey("k1")
                .containsKey("k2")
                .doesNotContainKey("k3")
                .doesNotContainKey("v1")
                .doesNotContainKey("v2")
                .doesNotContainKey("v3");

        this.source.put("k3", "v3");
        assertThat(this.testobj)
                .containsKey("k1")
                .containsKey("k2")
                .containsKey("k3")
                .doesNotContainKey("v1")
                .doesNotContainKey("v2")
                .doesNotContainKey("v3");
    }

    @Test
    void containsValue() {
        assertThat(this.testobj)
                .doesNotContainValue("k1")
                .doesNotContainValue("k2")
                .doesNotContainValue("k3")
                .doesNotContainValue("v1")
                .doesNotContainValue("v2")
                .doesNotContainValue("v3");

        this.source.put("k1", "v1");
        assertThat(this.testobj)
                .doesNotContainValue("k1")
                .doesNotContainValue("k2")
                .doesNotContainValue("k3")
                .containsValue("v1")
                .doesNotContainValue("v2")
                .doesNotContainValue("v3");

        this.source.put("k2", "v2");
        assertThat(this.testobj)
                .doesNotContainValue("k1")
                .doesNotContainValue("k2")
                .doesNotContainValue("k3")
                .containsValue("v1")
                .containsValue("v2")
                .doesNotContainValue("v3");

        this.source.put("k3", "v3");
        assertThat(this.testobj)
                .doesNotContainValue("k1")
                .doesNotContainValue("k2")
                .doesNotContainValue("k3")
                .containsValue("v1")
                .containsValue("v2")
                .containsValue("v3");
    }

    @Test
    void entrySet() {
        assertThat(this.testobj.entrySet()).isEqualTo(this.source.entrySet());

        this.source.put("k1", "v1");
        assertThat(this.testobj.entrySet()).isEqualTo(this.source.entrySet());

        this.source.put("k2", "v2");
        assertThat(this.testobj.entrySet()).isEqualTo(this.source.entrySet());

        this.source.put("k3", "v3");
        assertThat(this.testobj.entrySet()).isEqualTo(this.source.entrySet());

        this.source.clear();
        assertThat(this.testobj.entrySet()).isEqualTo(this.source.entrySet());
    }

    @Test
    void equals() {
        Map comp = new HashMap();

        assertThat(comp).isEqualTo(this.testobj);

        for (int i = 0; i < 5; ++i) {
            this.source.put("k" + i, "v" + i);
            assertThat(comp).isNotEqualTo(this.testobj);

            comp.put("k" + i, "value");
            assertThat(comp).isNotEqualTo(this.testobj);

            comp.put("k" + i, "v" + i);
            assertThat(comp).isEqualTo(this.testobj);
        }

        this.source.clear();
        assertThat(comp).isNotEqualTo(this.testobj);

        comp.clear();
        assertThat(comp).isEqualTo(this.testobj);
    }

    @Test
    void get() {
        assertThat(this.testobj.get("k1")).isNull();
        assertThat(this.testobj.get("k2")).isNull();
        assertThat(this.testobj.get("k3")).isNull();

        this.source.put("k1", "v1");
        assertThat(this.testobj).containsEntry("k1", "v1");
        assertThat(this.testobj.get("k2")).isNull();
        assertThat(this.testobj.get("k3")).isNull();

        this.source.put("k2", "v2");
        assertThat(this.testobj)
                .containsEntry("k1", "v1")
                .containsEntry("k2", "v2");
        assertThat(this.testobj.get("k3")).isNull();

        this.source.put("k3", "v3");
        assertThat(this.testobj)
                .containsEntry("k1", "v1")
                .containsEntry("k2", "v2")
                .containsEntry("k3", "v3");

        this.source.put("k2", "v2-b");
        assertThat(this.testobj)
                .containsEntry("k1", "v1")
                .containsEntry("k2", "v2-b")
                .containsEntry("k3", "v3");
    }

    @Test
    void testHashCode() {
        Map comp = new HashMap();

        assertThat(this.testobj).hasSameHashCodeAs(comp);

        for (int i = 0; i < 5; ++i) {
            this.source.put("k" + i, "v" + i);
            assertThat(this.testobj.hashCode()).isNotEqualTo(comp.hashCode());

            comp.put("k" + i, "value");
            assertThat(this.testobj.hashCode()).isNotEqualTo(comp.hashCode());

            comp.put("k" + i, "v" + i);
            assertThat(this.testobj).hasSameHashCodeAs(comp);
        }

        this.source.clear();
        assertThat(this.testobj.hashCode()).isNotEqualTo(comp.hashCode());

        comp.clear();
        assertThat(this.testobj).hasSameHashCodeAs(comp);
    }

    @Test
    void isEmpty() {
        assertThat(this.testobj).isEmpty();

        this.source.put("k1", "v1");
        assertThat(this.testobj.isEmpty()).isFalse();

        this.source.put("k2", "v2");
        assertThat(this.testobj.isEmpty()).isFalse();

        this.source.put("k3", "v3");
        assertThat(this.testobj.isEmpty()).isFalse();

        this.source.remove("k1");
        assertThat(this.testobj.isEmpty()).isFalse();

        this.source.clear();
        assertThat(this.testobj).isEmpty();
    }

    @Test
    void keySet() {
        assertThat(this.testobj.keySet()).isEqualTo(this.source.keySet());

        this.source.put("k1", "v1");
        assertThat(this.testobj.keySet()).isEqualTo(this.source.keySet());

        this.source.put("k2", "v2");
        assertThat(this.testobj.keySet()).isEqualTo(this.source.keySet());

        this.source.put("k3", "v3");
        assertThat(this.testobj.keySet()).isEqualTo(this.source.keySet());

        this.source.clear();
        assertThat(this.testobj.keySet()).isEqualTo(this.source.keySet());
    }

    @Test
    void put() {
        assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> this.testobj.put("k1", "v1"));
    }

    @Test
    void putAll() {
        Map map = new HashMap();
        map.put("k1", "v1");
        map.put("k2", "v2");
        map.put("k3", "v3");

        assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> this.testobj.putAll(map));
    }

    @Test
    void remove() {
        assertThat(this.testobj.remove("k1")).isNull();
        assertThat(this.testobj.remove("k2")).isNull();
        assertThat(this.testobj.remove("k3")).isNull();

        this.source.put("k1", "v1");
        assertThat(this.testobj.size()).isOne();
        assertThat(this.testobj.remove("k1")).isEqualTo("v1");
        assertThat(this.testobj.size()).isZero();
        assertThat(this.testobj.remove("k2")).isNull();
        assertThat(this.testobj.size()).isZero();
        assertThat(this.testobj.remove("k3")).isNull();
        assertThat(this.testobj.size()).isZero();

        this.source.put("k1", "v1");
        this.source.put("k2", "v2");
        assertThat(this.testobj.size()).isEqualTo(2);
        assertThat(this.testobj.remove("k1")).isEqualTo("v1");
        assertThat(this.testobj.size()).isOne();
        assertThat(this.testobj.remove("k2")).isEqualTo("v2");
        assertThat(this.testobj.size()).isZero();
        assertThat(this.testobj.remove("k3")).isNull();
        assertThat(this.testobj.size()).isZero();

        this.source.put("k1", "v1");
        this.source.put("k3", "v3");
        assertThat(this.testobj.size()).isEqualTo(2);
        assertThat(this.testobj.remove("k1")).isEqualTo("v1");
        assertThat(this.testobj.size()).isOne();
        assertThat(this.testobj.remove("k2")).isNull();
        assertThat(this.testobj.size()).isOne();
        assertThat(this.testobj.remove("k3")).isEqualTo("v3");
        assertThat(this.testobj.size()).isZero();

        this.source.put("k1", "v1");
        this.source.put("k2", "v2");
        this.source.put("k3", "v3");
        assertThat(this.testobj.size()).isEqualTo(3);
        assertThat(this.testobj.remove("k1")).isEqualTo("v1");
        assertThat(this.testobj.size()).isEqualTo(2);
        assertThat(this.testobj.remove("k2")).isEqualTo("v2");
        assertThat(this.testobj.size()).isOne();
        assertThat(this.testobj.remove("k3")).isEqualTo("v3");
        assertThat(this.testobj.size()).isZero();
    }

    @Test
    void size() {
        assertThat(this.testobj.size()).isZero();

        this.source.put("k1", "v1");
        assertThat(this.testobj.size()).isOne();

        this.source.put("k2", "v2");
        assertThat(this.testobj.size()).isEqualTo(2);

        this.source.put("k2", "v2-b");
        assertThat(this.testobj.size()).isEqualTo(2);

        this.source.put("k3", "v3");
        assertThat(this.testobj.size()).isEqualTo(3);

        this.source.remove("k1");
        assertThat(this.testobj.size()).isEqualTo(2);

        this.source.clear();
        assertThat(this.testobj.size()).isZero();
    }

    @Test
    void values() {
        assertThat(this.testobj.values()).isEqualTo(this.source.values());

        this.source.put("k1", "v1");
        assertThat(this.testobj.values()).isEqualTo(this.source.values());

        this.source.put("k2", "v2");
        assertThat(this.testobj.values()).isEqualTo(this.source.values());

        this.source.put("k3", "v3");
        assertThat(this.testobj.values()).isEqualTo(this.source.values());

        this.source.clear();
        assertThat(this.testobj.values()).isEqualTo(this.source.values());
    }

}
