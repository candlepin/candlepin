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

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedList;


public class CollectionViewTest {

    protected Collection source;
    protected CollectionView testobj;

    @BeforeEach
    public void init() {
        this.source = new LinkedList();
        this.testobj = new CollectionView(this.source);
    }

    @Test
    public void add() {
        Object obj = new Object();
        assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> this.testobj.add(obj));
    }

    @Test
    public void addAll() {
        Collection collection = new LinkedList();
        collection.add(new Object());
        collection.add(new Object());
        collection.add(new Object());

        assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> this.testobj.addAll(collection));
    }

    @Test
    public void clear() {
        this.source.add(new Object());
        this.source.add(new Object());
        this.source.add(new Object());

        assertThat(this.testobj).size().isEqualTo(3);

        this.testobj.clear();
        assertThat(this.testobj).size().isZero();
    }

    @Test
    public void contains() {
        Object obj = new Object();

        assertThat(this.testobj).doesNotContain(obj);

        this.source.add(new Object());
        this.source.add(new Object());

        assertThat(this.testobj).doesNotContain(obj);

        this.source.add(obj);

        assertThat(this.testobj).contains(obj);

        this.source.add(new Object());

        assertThat(this.testobj).contains(obj);

        this.source.remove(obj);

        assertThat(this.testobj).doesNotContain(obj);
    }

    @Test
    public void containsAll() {
        Object obj1 = new Object();
        Object obj2 = new Object();
        Object obj3 = new Object();

        Collection collection = new LinkedList();
        collection.add(obj1);
        collection.add(obj2);

        assertThat(this.testobj.containsAll(collection)).isFalse();

        this.source.add(obj1);
        assertThat(this.testobj.containsAll(collection)).isFalse();

        this.source.add(obj3);
        assertThat(this.testobj.containsAll(collection)).isFalse();

        this.source.add(obj2);
        assertThat(this.testobj.containsAll(collection)).isTrue();

        this.source.add(new Object());
        assertThat(this.testobj.containsAll(collection)).isTrue();

        this.source.remove(obj3);
        assertThat(this.testobj.containsAll(collection)).isTrue();

        this.source.remove(obj1);
        assertThat(this.testobj.containsAll(collection)).isFalse();
    }

    @Test
    public void isEmpty() {
        Object obj = new Object();

        assertThat(this.testobj).isEmpty();

        this.source.add(obj);
        assertThat(this.testobj).isNotEmpty();

        this.source.add(new Object());
        assertThat(this.testobj).isNotEmpty();

        this.source.remove(obj);
        assertThat(this.testobj).isNotEmpty();

        this.source.clear();
        assertThat(this.testobj).isEmpty();
    }

    @Test
    public void iterator() {
        for (int i = 0; i < 3; ++i) {
            this.testIteratorImpl();

            this.source.add(new Object());
            this.source.add(new Object());
            this.source.add(new Object());

            this.testIteratorImpl();
        }
    }

    private void testIteratorImpl() {
        Iterator iterator = this.testobj.iterator();
        Collection found = new LinkedList();
        Collection initial = new LinkedList(this.source);

        while (iterator.hasNext()) {
            Object obj = iterator.next();
            iterator.remove();

            found.add(obj);
        }

        assertThat(found)
                .hasSameSizeAs(initial)
                .containsAll(initial);
        assertThat(initial).containsAll(found);
        assertThat(this.source).isEmpty();
    }

    @Test
    public void remove() {
        for (int i = 0; i < 5; ++i) {
            assertThat(this.testobj.remove(String.valueOf(i))).isFalse();
        }

        for (int i = 0; i < 5; ++i) {
            this.source.add(String.valueOf(i));
        }

        for (int i = 0; i < 5; ++i) {
            assertThat(this.testobj.remove(String.valueOf(i))).isTrue();
        }

        for (int i = 0; i < 5; ++i) {
            assertThat(this.testobj.remove(String.valueOf(i))).isFalse();
        }
    }

    @Test
    public void removeAll() {
        Collection remove = Arrays.asList("1", "2", "3");

        assertThat(this.source).isEmpty();
        assertThat(this.testobj.removeAll(remove)).isFalse();
        assertThat(this.source).isEmpty();

        this.source.addAll(Arrays.asList("1", "2", "3"));
        assertThat(this.testobj.removeAll(remove)).isTrue();
        assertThat(this.source).isEmpty();

        this.source.addAll(Arrays.asList("3", "4", "5"));
        assertThat(this.testobj.removeAll(remove)).isTrue();
        assertThat(this.source).hasSize(2);

        assertThat(this.testobj.removeAll(remove)).isFalse();
        assertThat(this.source).hasSize(2);
    }

    @Test
    public void retainAll() {
        Collection retain = Arrays.asList("1", "2", "3");

        assertThat(this.source).isEmpty();
        assertThat(this.testobj.retainAll(retain)).isFalse();
        assertThat(this.source).isEmpty();

        for (int i = 1; i <= 5; ++i) {
            this.source.add(String.valueOf(i));

            assertThat(this.testobj.retainAll(retain)).isEqualTo(i > 3);
            assertThat(this.source).hasSize(i < 3 ? i : 3);

            if (i > 2) {
                assertThat(this.source).containsAll(retain);
                assertThat(retain).containsAll(this.source);
            }
        }

        for (int i = 4; i <= 10; ++i) {
            this.source.add(String.valueOf(i));
        }

        assertThat(this.testobj.retainAll(retain)).isTrue();
        assertThat(this.testobj).size().isEqualTo(3);
        assertThat(this.source).containsAll(retain);
        assertThat(retain).containsAll(this.source);

        assertThat(this.testobj.retainAll(Collections.emptyList())).isTrue();
        assertThat(this.source).isEmpty();
    }

    @Test
    public void size() {
        for (int i = 0; i < 5; ++i) {
            assertThat(this.testobj).size().isEqualTo(i);
            assertThat(this.testobj).size().isEqualTo(this.source.size());

            this.source.add(new Object());

            assertThat(this.testobj).size().isEqualTo(i + 1);
            assertThat(this.testobj).size().isEqualTo(this.source.size());
        }
    }

    @Test
    public void toArray() {
        for (int i = 0; i < 5; ++i) {
            assertThat(this.testobj.toArray()).containsExactly(this.source.toArray());
            assertThat(this.testobj.toArray()).isInstanceOf(Object[].class);
            assertThat(this.testobj.toArray()).hasSize(i);

            this.source.add(new Object());

            assertThat(this.testobj.toArray()).containsExactly(this.source.toArray());
            assertThat(this.testobj.toArray()).isInstanceOf(Object[].class);
            assertThat(this.testobj.toArray()).hasSize(i + 1);
        }
    }

    @Test
    public void toArrayWithType() {
        String[] arrType = new String[] {};

        for (int i = 0; i < 5; ++i) {
            assertThat(this.testobj.toArray(arrType)).containsExactly(this.source.toArray(arrType));
            assertThat(this.testobj.toArray(arrType)).isInstanceOf(String[].class);
            assertThat(this.testobj.toArray(arrType)).hasSize(i);

            this.source.add(String.valueOf(i));

            assertThat(this.testobj.toArray(arrType)).containsExactly(this.source.toArray(arrType));
            assertThat(this.testobj.toArray(arrType)).isInstanceOf(String[].class);
            assertThat(this.testobj.toArray(arrType)).hasSize(i + 1);
        }
    }

}
