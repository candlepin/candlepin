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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.LinkedList;
import java.util.List;
import java.util.ListIterator;
import java.util.stream.Stream;


class ListViewTest extends SetViewTest {
    @BeforeEach
    @Override
    public void init() {
        this.source = new LinkedList();
        this.testobj = new ListView((List) this.source);
    }

    @Test
    void addFromIndex() {
        assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> ((ListView) this.testobj).add(0, new Object()));
    }

    @Test
    void addAllFromIndex() {
        List collection = new LinkedList();
        collection.add(new Object());
        collection.add(new Object());
        collection.add(new Object());

        assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> ((ListView) this.testobj).addAll(0, collection));
    }

    @Test
    @Override
    public void testEquals() {
        List comp = new LinkedList();

        assertThat(comp).isEqualTo(this.testobj);

        for (int i = 0; i < 5; ++i) {
            this.source.add(String.valueOf(i));
            assertThat(comp).isNotEqualTo(this.testobj);

            comp.add(String.valueOf(i));
            assertThat(comp).isEqualTo(this.testobj);
        }

        this.source.clear();
        assertThat(comp).isNotEqualTo(this.testobj);

        comp.clear();
        assertThat(comp).isEqualTo(this.testobj);
    }

    @Test
    void get() {
        for (int i = 0; i < 10; ++i) {
            this.source.add(String.valueOf(i));
        }

        for (int i = 9; i >= 0; --i) {
            Object fetched = ((ListView) this.testobj).get(i);

            assertThat(fetched).isEqualTo(String.valueOf(i));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = { "-1", "4" })
    void getWithBadIndexes(int index) {
        this.source.addAll(Arrays.asList("1", "2", "3"));
        assertThatExceptionOfType(IndexOutOfBoundsException.class).isThrownBy(() -> ((ListView) this.testobj).get(index));
    }

    @Test
    @Override
    public void testHashCode() {
        List comp = new LinkedList();

        assertThat(this.testobj).hasSameHashCodeAs(comp);

        for (int i = 0; i < 5; ++i) {
            this.source.add(String.valueOf(i));
            assertThat(this.testobj.hashCode()).isNotEqualTo(comp.hashCode());

            comp.add(String.valueOf(i));
            assertThat(this.testobj).hasSameHashCodeAs(comp);
        }

        this.source.clear();
        assertThat(this.testobj.hashCode()).isNotEqualTo(comp.hashCode());

        comp.clear();
        assertThat(this.testobj).hasSameHashCodeAs(comp);
    }

    @Test
    void indexOf() {
        this.source.addAll(Arrays.asList("1", "1", "2", "2", "3", "3"));

        assertThat(((ListView) this.testobj).indexOf("0")).isEqualTo(-1);
        assertThat(((ListView) this.testobj).indexOf("1")).isZero();
        assertThat(((ListView) this.testobj).indexOf("2")).isEqualTo(2);
        assertThat(((ListView) this.testobj).indexOf("3")).isEqualTo(4);
        assertThat(((ListView) this.testobj).indexOf("4")).isEqualTo(-1);
    }

    @Test
    void lastIndexOf() {
        this.source.addAll(Arrays.asList("1", "1", "2", "2", "3", "3"));

        assertThat(((ListView) this.testobj).lastIndexOf("0")).isEqualTo(-1);
        assertThat(((ListView) this.testobj).lastIndexOf("1")).isOne();
        assertThat(((ListView) this.testobj).lastIndexOf("2")).isEqualTo(3);
        assertThat(((ListView) this.testobj).lastIndexOf("3")).isEqualTo(5);
        assertThat(((ListView) this.testobj).lastIndexOf("4")).isEqualTo(-1);
    }

    @Test
    void listIterator() {
        for (int i = 0; i < 3; ++i) {
            this.testListIteratorAscending(-1);
            this.testListIteratorDescending(-1);

            this.source.add(new Object());
            this.source.add(new Object());
            this.source.add(new Object());
            this.source.add(new Object());
            this.source.add(new Object());

            this.testListIteratorAscending(-1);
            this.testListIteratorDescending(-1);
        }
    }

    @Test
    void listIteratorWithOffset() {
        for (int i = 0; i < 3; ++i) {
            this.testListIteratorAscending(0);
            this.testListIteratorDescending(0);

            this.source.add(new Object());
            this.source.add(new Object());
            this.source.add(new Object());
            this.source.add(new Object());
            this.source.add(new Object());

            for (int j = 0; j < this.source.size(); ++j) {
                this.testListIteratorAscending(j);
                this.testListIteratorDescending(j);
            }
        }
    }

    private void testListIteratorAscending(int offset) {
        ListIterator iterator = offset > -1 ?
            ((ListView) this.testobj).listIterator(offset) :
            ((ListView) this.testobj).listIterator();

        int expectedRemoved = offset > -1 ? this.source.size() - offset : this.source.size();
        int expectedRemaining = this.source.size() - expectedRemoved;
        int expectedNextIndex = offset > -1 ? offset : 0;
        List found = new LinkedList();
        List expected = new LinkedList(
            ((List) this.source).subList(offset > -1 ? offset : 0, this.source.size())
        );

        while (iterator.hasNext()) {
            assertThat(iterator.nextIndex()).isEqualTo(expectedNextIndex++);

            Object obj = iterator.next();
            found.add(obj);
        }

        iterator = offset > -1 ?
            ((ListView) this.testobj).listIterator(offset) :
            ((ListView) this.testobj).listIterator();

        expectedNextIndex = offset > -1 ? offset : 0;

        while (iterator.hasNext()) {
            assertThat(iterator.nextIndex()).isEqualTo(expectedNextIndex);

            iterator.next();
            iterator.remove();
        }

        assertThat(this.source).hasSize(expectedRemaining);
        assertThat(found)
                .hasSize(expectedRemoved)
                .containsAll(expected);
        assertThat(expected).containsAll(found);
    }

    private void testListIteratorDescending(int offset) {
        ListIterator iterator = offset > -1 ?
            ((ListView) this.testobj).listIterator(offset) :
            ((ListView) this.testobj).listIterator();

        int expectedRemoved = offset > -1 ? offset : 0;
        int expectedRemaining = this.source.size() - expectedRemoved;
        int expectedPrevIndex = offset > -1 ? offset - 1 : -1;
        List found = new LinkedList();
        List expected = offset > -1 ?
            (new LinkedList(((List) this.source).subList(0, offset))) :
            (new LinkedList(this.source));

        while (iterator.hasPrevious()) {
            assertThat(iterator.previousIndex()).isEqualTo(expectedPrevIndex--);

            Object obj = iterator.previous();
            found.add(obj);
        }

        iterator = offset > -1 ?
            ((ListView) this.testobj).listIterator(offset) :
            ((ListView) this.testobj).listIterator();

        expectedPrevIndex = offset > -1 ? offset : 0;

        while (iterator.hasPrevious()) {
            assertThat(iterator.previousIndex()).isEqualTo(expectedPrevIndex);

            iterator.previous();
            iterator.remove();
        }

        assertThat(this.source).hasSize(expectedRemaining);
        assertThat(found)
                .hasSize(expectedRemoved)
                .containsAll(expected);
        assertThat(expected).containsAll(found);
    }

    @Test
    void listIteratorAddition() {
        this.source.addAll(Arrays.asList("1", "2", "3"));

        ListIterator iterator = ((ListView) this.testobj).listIterator();
        assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> iterator.add("A"));
    }

    @Test
    void listIteratorReplace() {
        this.source.addAll(Arrays.asList("1", "2", "3"));

        ListIterator iterator = ((ListView) this.testobj).listIterator();
        iterator.next();
        assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> iterator.set("A"));
    }

    @ParameterizedTest
    @ValueSource(strings = { "-1", "4" })
    void listIteratorWithBadIndexes(int index) {
        this.source.addAll(Arrays.asList("1", "2", "3"));
        assertThatExceptionOfType(IndexOutOfBoundsException.class).isThrownBy(() -> ((ListView) this.testobj).listIterator(index));
    }

    @Test
    void removeFromIndex() {
        // Ascending
        for (int i = 0; i < 10; ++i) {
            this.source.add(String.valueOf(i));
        }

        for (int i = 0; i < 10; ++i) {
            Object fetched = ((ListView) this.testobj).remove(0);
            assertThat(fetched).isEqualTo(String.valueOf(i));
        }

        assertThat(this.source).isEmpty();
        assertThat(this.testobj).size().isZero();

        // Descending
        for (int i = 0; i < 10; ++i) {
            this.source.add(String.valueOf(i));
        }

        for (int i = 9; i >= 0; --i) {
            Object fetched = ((ListView) this.testobj).remove(i);
            assertThat(fetched).isEqualTo(String.valueOf(i));
        }

        assertThat(this.source).isEmpty();
        assertThat(this.testobj).size().isZero();

        // Pseudo-random
        for (int i = 0; i < 10; ++i) {
            this.source.add(String.valueOf(i));
        }

        assertThat(((ListView) this.testobj).remove(0)).isEqualTo("0");
        assertThat(((ListView) this.testobj).remove(2)).isEqualTo("3");
        assertThat(((ListView) this.testobj).remove(4)).isEqualTo("6");
        assertThat(((ListView) this.testobj).remove(6)).isEqualTo("9");

        assertThat(this.source).hasSize(6);
        assertThat(this.testobj).size().isEqualTo(6);
        assertThat(((List) this.source).get(0)).isEqualTo("1");
        assertThat(((List) this.source).get(1)).isEqualTo("2");
        assertThat(((List) this.source).get(2)).isEqualTo("4");
        assertThat(((List) this.source).get(3)).isEqualTo("5");
        assertThat(((List) this.source).get(4)).isEqualTo("7");
        assertThat(((List) this.source).get(5)).isEqualTo("8");
    }

    @ParameterizedTest
    @ValueSource(strings = { "-1", "4" })
    void removeWithBadIndexes(int index) {
        this.source.addAll(Arrays.asList("1", "2", "3"));
        assertThatExceptionOfType(IndexOutOfBoundsException.class).isThrownBy(() -> ((ListView) this.testobj).remove(index));
    }

    @Test
    void set() {
        this.source.add("1");

        assertThatThrownBy(() -> ((ListView) this.testobj).set(0, "2")).isInstanceOf(UnsupportedOperationException.class);

        assertThat(this.source)
                .contains("1")
                .doesNotContain("2");
    }

    @Test
    void subList() {
        for (int i = 0; i < 10; ++i) {
            this.source.add(String.valueOf(i));
        }

        for (int i = 0; i < this.source.size() - 3; ++i) {
            List sublist = ((ListView) this.testobj).subList(i, i + 3);

            // We can get away with not testing every method on the sublist if we verify that it's
            // also a ListView instance (and, thus, already tested)
            assertThat(sublist)
                    .isInstanceOf(ListView.class)
                    .hasSize(3);
            for (int j = i; j < i + 3; ++j) {
                assertThat(sublist).contains(String.valueOf(j));
            }
        }

        for (int i = 0; i < this.source.size(); ++i) {
            List sublist = ((ListView) this.testobj).subList(i, i);

            assertThat(sublist).isInstanceOf(ListView.class);
            assertThat(sublist).isEmpty();
        }
    }

    protected static Stream<Object[]> paramsForSubListIndexOutOfBoundsTest() {
        return Stream.of(
            new Object[] { -1, 0, IndexOutOfBoundsException.class },
            new Object[] { 0, -1, IllegalArgumentException.class },
            new Object[] { 2, 1, IllegalArgumentException.class },
            new Object[] { 4, 5, IndexOutOfBoundsException.class },
            new Object[] { 1, 5, IndexOutOfBoundsException.class }
        );
    }

    @ParameterizedTest
    @MethodSource("paramsForSubListIndexOutOfBoundsTest")
    void subListIndexOutOfBounds(int begin, int end, Class<? extends Throwable> expected) {
        this.source.addAll(Arrays.asList("1", "2", "3"));
        assertThatExceptionOfType(expected).isThrownBy(() -> ((ListView) this.testobj).subList(begin, end));
    }

}
