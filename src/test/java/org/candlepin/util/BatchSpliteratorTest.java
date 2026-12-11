/*
 * Copyright (c) 2009 - 2024 Red Hat, Inc.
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
import static org.assertj.core.api.Assertions.fail;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Iterator;
import java.util.List;
import java.util.Spliterator;
import java.util.function.Consumer;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;


/**
 * Test suite for the BatchSpliterator class
 */
class BatchSpliteratorTest {

    @Test
    void standardConstruction() {
        Spliterator source = Stream.empty()
            .spliterator();

        BatchSpliterator spliterator = new BatchSpliterator(source, 15);
    }

    @Test
    void sourceSpliteratorRequired() {
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> new BatchSpliterator(null, 15));
    }

    @ParameterizedTest
    @ValueSource(ints = { Integer.MIN_VALUE, -50, -1, 0 })
    void batchSizeMustBePositiveInteger(int batchSize) {
        Spliterator source = Stream.empty()
            .spliterator();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> new BatchSpliterator(source, batchSize));
    }

    @ParameterizedTest
    @ValueSource(ints = { 1, 3, 5, 10, 500, 100000, Integer.MAX_VALUE })
    void batchStream(int batchSize) {
        List<Integer> data = Stream.iterate(0, i -> i + 1)
            .limit(250)
            .toList();

        int expectedBatches = (int) Math.ceil((double) data.size() / (double) batchSize);

        Stream<List<Integer>> output = BatchSpliterator.batchStream(data.stream(), batchSize);
        assertThat(output).isNotNull();

        List<List<Integer>> batches = output.toList();
        assertThat(batches)
            .hasSize(expectedBatches);

        Iterator<Integer> expected = data.iterator();
        for (List<Integer> batch : batches) {
            assertThat(batch)
                .isNotNull()
                .hasSizeLessThanOrEqualTo(batchSize);

            for (int value : batch) {
                assertThat(expected).hasNext();
                assertThat(value).isEqualTo(expected.next());
            }
        }

        assertThat(expected).isExhausted();
    }

    @ParameterizedTest
    @ValueSource(ints = { Integer.MIN_VALUE, -50, -1, 0 })
    void batchStreamBatchSizeMustBePositiveInteger(int batchSize) {
        Stream<Integer> source = Stream.empty();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> BatchSpliterator.batchStream(source, batchSize));
    }

    @ParameterizedTest
    @ValueSource(ints = { 1, 3, 5, 10, 500, 100000, Integer.MAX_VALUE })
    void batchStreamWithEmptyStream(int batchSize) {
        Stream<Integer> source = Stream.of();

        Stream<List<Integer>> output = BatchSpliterator.batchStream(source, batchSize);
        assertThat(output).isNotNull();

        List<List<Integer>> batches = output.toList();
        assertThat(batches)
            .isEmpty();
    }

    @ParameterizedTest
    @ValueSource(ints = { 1, 3, 5, Integer.MAX_VALUE })
    void batchStreamPassesThroughNullStreams(int batchSize) {
        Stream<List<Object>> output = BatchSpliterator.batchStream(null, batchSize);
        assertThat(output).isNull();
    }

    @ParameterizedTest
    @ValueSource(ints = { 1, 3, 5, 100000, Integer.MAX_VALUE })
    void batchStreamRetainsParallelStreamFlag(int batchSize) {
        Stream<Integer> source = Stream.of(1, 2, 3, 4, 5)
            .parallel();

        assertThat(source.isParallel()).isTrue();

        Stream<List<Integer>> output = BatchSpliterator.batchStream(source, batchSize);

        assertThat(output.isParallel()).isEqualTo(source.isParallel());
    }

    @ParameterizedTest
    @ValueSource(ints = { 1, 3, 5, 100000, Integer.MAX_VALUE })
    void batchStreamRetainsSequentialStreamFlag(int batchSize) {
        Stream<Integer> source = Stream.of(1, 2, 3, 4, 5)
            .sequential();

        assertThat(source.isParallel()).isFalse();

        Stream<List<Integer>> output = BatchSpliterator.batchStream(source, batchSize);

        assertThat(output.isParallel()).isEqualTo(source.isParallel());
    }

    @ParameterizedTest
    @ValueSource(ints = { 1, 3, 5, 100000, Integer.MAX_VALUE })
    void spliteratorRetainsSourceCharacteristics(int batchSize) {
        Spliterator<Integer> source = Stream.of(1, 2, 3, 4, 5)
            .spliterator();

        BatchSpliterator<Integer> batched = new BatchSpliterator(source, batchSize);

        assertThat(batched.characteristics()).isEqualTo(source.characteristics());
    }

    @ParameterizedTest
    @ValueSource(ints = { 1, 5, 10, 500, 10000, Integer.MAX_VALUE })
    void estimateSizeWithFiniteSource(int batchSize) {
        List<Integer> data = Stream.iterate(0, i -> i + 1)
            .limit(250)
            .toList();

        long expectedSize = (long) Math.ceil((double) data.size() / (double) batchSize);

        BatchSpliterator<Integer> spliterator = new BatchSpliterator<>(data.spliterator(), batchSize);
        assertThat(spliterator.estimateSize()).isEqualTo(expectedSize);
    }

    @ParameterizedTest
    @ValueSource(ints = { 1, 5, 10, 500, 10000, Integer.MAX_VALUE })
    void estimateSizeWithEmptySource(int batchSize) {
        List<Integer> data = List.of();

        BatchSpliterator<Integer> spliterator = new BatchSpliterator<>(data.spliterator(), batchSize);
        assertThat(spliterator.estimateSize()).isZero();
    }

    @ParameterizedTest
    @ValueSource(ints = { 1, 5, 10, 500, 10000, Integer.MAX_VALUE })
    void estimateSizeWithInfiniteSource(int batchSize) {
        Spliterator<Integer> source = Stream.iterate(0, i -> i + 1)
            .spliterator();

        BatchSpliterator<Integer> spliterator = new BatchSpliterator<>(source, batchSize);
        assertThat(spliterator.estimateSize()).isEqualTo(Long.MAX_VALUE);
    }

    @ParameterizedTest
    @ValueSource(ints = { 1, 5, 10, 500, 10000, Integer.MAX_VALUE })
    void trySplitWithSplittableSpliterator(int batchSize) {
        List<Integer> data = Stream.iterate(0, i -> i + 1)
            .limit(250)
            .toList();

        BatchSpliterator<Integer> base = new BatchSpliterator<>(data.spliterator(), batchSize);
        BatchSpliterator<Integer> split = base.trySplit();
        assertThat(split).isNotNull();

        // verify our splits do not contain overlap
        List<Integer> baseValues = StreamSupport.stream(base, false)
            .flatMap(List::stream)
            .toList();

        List<Integer> splitValues = StreamSupport.stream(split, false)
            .flatMap(List::stream)
            .toList();

        assertThat(baseValues)
            .isNotEmpty()
            .doesNotContainAnyElementsOf(splitValues);

        assertThat(splitValues)
            .isNotEmpty()
            .doesNotContainAnyElementsOf(baseValues);
    }

    @ParameterizedTest
    @ValueSource(ints = { 1, 5, 10, 500, 10000, Integer.MAX_VALUE })
    void trySplitWithUnsplittableSpliterator(int batchSize) {
        List<Integer> data = Stream.iterate(0, i -> i + 1)
            .limit(250)
            .toList();

        Spliterator<Integer> source = spy(data.spliterator());
        doReturn(null).when(source).trySplit();

        BatchSpliterator<Integer> base = new BatchSpliterator<>(source, batchSize);
        BatchSpliterator<Integer> split = base.trySplit();
        assertThat(split).isNull();

        // even though we couldn't split, we should still have the same elements available from the base
        // spliterator
        List<Integer> baseValues = StreamSupport.stream(base, false)
            .flatMap(List::stream)
            .toList();

        assertThat(baseValues)
            .isNotEmpty()
            .containsExactlyElementsOf(data);
    }

    @ParameterizedTest
    @ValueSource(ints = { 1, 3, 5, 10, 500, 100000, Integer.MAX_VALUE })
    void tryAdvance(int batchSize) {
        List<Integer> data = Stream.iterate(0, i -> i + 1)
            .limit(250)
            .toList();

        int expectedBatches = (int) Math.ceil((double) data.size() / (double) batchSize);

        BatchSpliterator<Integer> spliterator = new BatchSpliterator<>(data.spliterator(), batchSize);

        long estimateSize = spliterator.estimateSize();
        assertThat(estimateSize).isEqualTo(expectedBatches);

        Iterator<Integer> expected = data.iterator();
        Consumer<List<Integer>> consumer = batch -> {
            assertThat(batch)
                .isNotNull()
                .hasSizeLessThanOrEqualTo(batchSize);

            for (int value : batch) {
                assertThat(expected).hasNext();
                assertThat(value).isEqualTo(expected.next());
            }
        };

        while (spliterator.tryAdvance(consumer)) {
            // intentionally left empty
        }

        assertThat(expected).isExhausted();
    }

    @ParameterizedTest
    @ValueSource(ints = { 1, 3, 5, 10, 500, 100000, Integer.MAX_VALUE })
    void tryAdvanceOnEmptySpliterator(int batchSize) {
        Spliterator<Integer> source = List.<Integer>of().spliterator();

        BatchSpliterator<Integer> spliterator = new BatchSpliterator<>(source, batchSize);

        Consumer<List<Integer>> consumer = batch -> fail("consumer should not be invoked");
        assertThat(spliterator.tryAdvance(consumer)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(ints = { 1, 3, 5, 10, 500, 100000, Integer.MAX_VALUE })
    void tryAdvanceFailsWithNullConsumer(int batchSize) {
        Spliterator<Integer> source = List.<Integer>of().spliterator();
        BatchSpliterator<Integer> spliterator = new BatchSpliterator<>(source, batchSize);

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> spliterator.tryAdvance(null));
    }

}
