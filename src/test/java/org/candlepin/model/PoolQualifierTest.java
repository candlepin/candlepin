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
package org.candlepin.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.candlepin.model.activationkeys.ActivationKey;
import org.candlepin.test.TestUtil;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Execution(ExecutionMode.CONCURRENT)
class PoolQualifierTest {

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @NullAndEmptySource
    void addIdWithInvalidId(String invalidId) {
        String id = TestUtil.randomString();

        PoolQualifier qualifier = new PoolQualifier()
            .addId(id)
            .addId(invalidId);

        assertThat(qualifier.getIds())
            .isNotNull()
            .singleElement()
            .isEqualTo(id);
    }

    @Test
    void addId() {
        String id1 = TestUtil.randomString();
        String id2 = TestUtil.randomString();

        PoolQualifier qualifier = new PoolQualifier()
            .addId(id1)
            .addId(id2);

        assertThat(qualifier.getIds())
            .containsExactlyInAnyOrder(id1, id2);
    }

    @Test
    void addIdsWithNullCollection() {
        PoolQualifier qualifier = new PoolQualifier()
            .addIds(null);

        assertThat(qualifier.getIds())
            .isEmpty();
    }

    @Test
    void addIdsWithEmptyCollection() {
        PoolQualifier qualifier = new PoolQualifier()
            .addIds(new ArrayList<>());

        assertThat(qualifier.getIds())
            .isEmpty();
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @NullAndEmptySource
    void addIdsWithNullAndEmptyCollectionEntry(String entry) {
        String id1 = TestUtil.randomString();
        String id2 = TestUtil.randomString();
        List<String> ids = new ArrayList<>();
        ids.add(id1);
        ids.add(id2);

        PoolQualifier qualifier = new PoolQualifier()
            .addIds(ids);

        assertThat(qualifier.getIds())
            .containsExactlyInAnyOrder(id1, id2);

        String id3 = TestUtil.randomString();
        List<String> ids2 = new ArrayList<>();
        ids2.add(entry);
        ids2.add(id3);

        qualifier.addIds(ids2);

        assertThat(qualifier.getIds())
            .containsExactlyInAnyOrder(id1, id2, id3);
    }

    @Test
    void addIds() {
        String id1 = TestUtil.randomString();
        String id2 = TestUtil.randomString();
        PoolQualifier qualifier = new PoolQualifier()
            .addIds(List.of(id1, id2));

        assertThat(qualifier.getIds())
            .containsExactlyInAnyOrder(id1, id2);

        String id3 = TestUtil.randomString();
        String id4 = TestUtil.randomString();
        qualifier.addIds(List.of(id3, id4));

        assertThat(qualifier.getIds())
            .containsExactlyInAnyOrder(id1, id2, id3, id4);
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @NullAndEmptySource
    void removeIdWithInvalidId(String invalidId) {
        String id1 = TestUtil.randomString();
        String id2 = TestUtil.randomString();
        PoolQualifier qualifier = new PoolQualifier()
            .addIds(List.of(id1, id2));

        qualifier.removeId(invalidId);

        assertThat(qualifier.getIds())
            .containsExactlyInAnyOrder(id1, id2);
    }

    @Test
    void removeId() {
        String id1 = TestUtil.randomString();
        String id2 = TestUtil.randomString();
        PoolQualifier qualifier = new PoolQualifier()
            .addIds(List.of(id1, id2));

        qualifier.removeId(id1);

        assertThat(qualifier.getIds())
            .singleElement()
            .isEqualTo(id2);
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @NullAndEmptySource
    void addProductIdWithInvalidProductId(String invalidProductId) {
        String productId = TestUtil.randomString();

        PoolQualifier qualifier = new PoolQualifier()
            .addProductId(productId)
            .addProductId(invalidProductId);

        assertThat(qualifier.getProductIds())
            .isNotNull()
            .singleElement()
            .isEqualTo(productId);
    }

    @Test
    void addProductId() {
        String productId1 = TestUtil.randomString();
        String productId2 = TestUtil.randomString();

        PoolQualifier qualifier = new PoolQualifier()
            .addProductId(productId1)
            .addProductId(productId2);

        assertThat(qualifier.getProductIds())
            .containsExactlyInAnyOrder(productId1, productId2);
    }

    @Test
    void addProductIdsWithNullCollection() {
        PoolQualifier qualifier = new PoolQualifier()
            .addProductIds(null);

        assertThat(qualifier.getProductIds())
            .isEmpty();
    }

    @Test
    void addProductIdsWithEmptyCollection() {
        PoolQualifier qualifier = new PoolQualifier()
            .addProductIds(new ArrayList<>());

        assertThat(qualifier.getProductIds())
            .isEmpty();
    }

    @Test
    void addProductIdsWithNullCollectionEntry() {
        String productId1 = TestUtil.randomString();
        String productId2 = TestUtil.randomString();
        List<String> productIds = new ArrayList<>();
        productIds.add(productId1);
        productIds.add(productId2);

        PoolQualifier qualifier = new PoolQualifier()
            .addProductIds(productIds);

        assertThat(qualifier.getProductIds())
            .containsExactlyInAnyOrder(productId1, productId2);

        String productId3 = null;
        String productId4 = TestUtil.randomString();
        List<String> productIds2 = new ArrayList<>();
        productIds2.add(productId3);
        productIds2.add(productId4);

        qualifier.addProductIds(productIds2);

        assertThat(qualifier.getProductIds())
            .containsExactlyInAnyOrder(productId1, productId2, productId4);
    }

    @Test
    void addProductIds() {
        String productId1 = TestUtil.randomString();
        String productId2 = TestUtil.randomString();
        PoolQualifier qualifier = new PoolQualifier()
            .addProductIds(List.of(productId1, productId2));

        assertThat(qualifier.getProductIds())
            .containsExactlyInAnyOrder(productId1, productId2);

        String productId3 = TestUtil.randomString();
        String productId4 = TestUtil.randomString();
        qualifier.addProductIds(List.of(productId3, productId4));

        assertThat(qualifier.getProductIds())
            .containsExactlyInAnyOrder(productId1, productId2, productId3, productId4);
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @NullAndEmptySource
    void removeProductIdWithInvalidProductId(String invalidProductId) {
        String productId1 = TestUtil.randomString();
        String productId2 = TestUtil.randomString();
        PoolQualifier qualifier = new PoolQualifier()
            .addProductIds(List.of(productId1, productId2));

        qualifier.removeProductId(invalidProductId);

        assertThat(qualifier.getProductIds())
            .containsExactlyInAnyOrder(productId1, productId2);
    }

    @Test
    void removeProductId() {
        String productId1 = TestUtil.randomString();
        String productId2 = TestUtil.randomString();
        PoolQualifier qualifier = new PoolQualifier()
            .addProductIds(List.of(productId1, productId2));

        qualifier.removeProductId(productId1);

        assertThat(qualifier.getProductIds())
            .singleElement()
            .isEqualTo(productId2);
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @NullAndEmptySource
    void addMatchWithInvalidMatch(String invalidMatch) {
        String match = TestUtil.randomString();

        PoolQualifier qualifier = new PoolQualifier()
            .addMatch(match)
            .addMatch(invalidMatch);

        assertThat(qualifier.getMatches())
            .isNotNull()
            .singleElement()
            .isEqualTo(match);
    }

    @Test
    void addMatch() {
        String match1 = TestUtil.randomString();
        String match2 = TestUtil.randomString();

        PoolQualifier qualifier = new PoolQualifier()
            .addMatch(match1)
            .addMatch(match2);

        assertThat(qualifier.getMatches())
            .containsExactlyInAnyOrder(match1, match2);
    }

    @Test
    void addMatchesWithNullCollection() {
        PoolQualifier qualifier = new PoolQualifier()
            .addMatches(null);

        assertThat(qualifier.getMatches())
            .isEmpty();
    }

    @Test
    void addMatchesWithEmptyCollection() {
        PoolQualifier qualifier = new PoolQualifier()
            .addMatches(new ArrayList<>());

        assertThat(qualifier.getMatches())
            .isEmpty();
    }

    @Test
    void addMatchesWithNullCollectionEntry() {
        String match1 = TestUtil.randomString();
        String match2 = TestUtil.randomString();
        List<String> matches = new ArrayList<>();
        matches.add(match1);
        matches.add(match2);

        PoolQualifier qualifier = new PoolQualifier()
            .addMatches(matches);

        assertThat(qualifier.getMatches())
            .containsExactlyInAnyOrder(match1, match2);

        String match3 = null;
        String match4 = TestUtil.randomString();
        List<String> matches2 = new ArrayList<>();
        matches2.add(match3);
        matches2.add(match4);

        qualifier.addMatches(matches2);

        assertThat(qualifier.getMatches())
            .containsExactlyInAnyOrder(match1, match2, match4);
    }

    @Test
    void addMatches() {
        String match1 = TestUtil.randomString();
        String match2 = TestUtil.randomString();
        PoolQualifier qualifier = new PoolQualifier()
            .addMatches(List.of(match1, match2));

        assertThat(qualifier.getMatches())
            .containsExactlyInAnyOrder(match1, match2);

        String match3 = TestUtil.randomString();
        String match4 = TestUtil.randomString();
        qualifier.addMatches(List.of(match3, match4));

        assertThat(qualifier.getMatches())
            .containsExactlyInAnyOrder(match1, match2, match3, match4);
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @NullAndEmptySource
    void removeMatchWithInvalidMatch(String invalidMatch) {
        String match1 = TestUtil.randomString();
        String match2 = TestUtil.randomString();
        PoolQualifier qualifier = new PoolQualifier()
            .addMatches(List.of(match1, match2));

        qualifier.removeMatch(invalidMatch);

        assertThat(qualifier.getMatches())
            .containsExactlyInAnyOrder(match1, match2);
    }

    @Test
    void removeMatch() {
        String match1 = TestUtil.randomString();
        String match2 = TestUtil.randomString();
        PoolQualifier qualifier = new PoolQualifier()
            .addMatches(List.of(match1, match2));

        qualifier.removeMatch(match1);

        assertThat(qualifier.getMatches())
            .singleElement()
            .isEqualTo(match2);
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @NullAndEmptySource
    void addAttributeWithInvalidKey(String key) {
        PoolQualifier qualifier = new PoolQualifier()
            .addAttribute(key, TestUtil.randomString());

        assertThat(qualifier.getAttributes())
            .isEmpty();
    }

    @Test
    void addAttribute() {
        String attKey1 = TestUtil.randomString();
        String attVal1 = TestUtil.randomString();

        String attKey2 = TestUtil.randomString();
        String attVal2 = TestUtil.randomString();
        String attVal3 = TestUtil.randomString();

        PoolQualifier qualifier = new PoolQualifier()
            .addAttribute(attKey1, attVal1)
            .addAttribute(attKey2, attVal2)
            .addAttribute(attKey2, attVal3);

        assertThat(qualifier.getAttributes())
            .hasSize(2)
            .containsEntry(attKey1, List.of(attVal1))
            .containsEntry(attKey2, List.of(attVal2, attVal3));

        String attVal4 = TestUtil.randomString();
        qualifier.addAttribute(attKey1, attVal4);

        assertThat(qualifier.getAttributes())
            .hasSize(2)
            .containsEntry(attKey1, List.of(attVal1, attVal4))
            .containsEntry(attKey2, List.of(attVal2, attVal3));
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @NullAndEmptySource
    void removeAttributeWithInvalidKey(String key) {
        String attKey1 = TestUtil.randomString();
        String attVal1 = TestUtil.randomString();

        PoolQualifier qualifier = new PoolQualifier()
            .addAttribute(attKey1, attVal1);

        qualifier.removeAttribute(key);

        assertThat(qualifier.getAttributes())
            .hasSize(1)
            .containsEntry(attKey1, List.of(attVal1));
    }

    @Test
    void removeAttribute() {
        String attKey1 = TestUtil.randomString();
        String attVal1 = TestUtil.randomString();

        String attKey2 = TestUtil.randomString();
        String attVal2 = TestUtil.randomString();
        String attVal3 = TestUtil.randomString();

        PoolQualifier qualifier = new PoolQualifier()
            .addAttribute(attKey1, attVal1)
            .addAttribute(attKey2, attVal2)
            .addAttribute(attKey2, attVal3);

        assertThat(qualifier.getAttributes())
            .hasSize(2)
            .containsEntry(attKey1, List.of(attVal1))
            .containsEntry(attKey2, List.of(attVal2, attVal3));

        qualifier.removeAttribute(attKey2);

        assertThat(qualifier.getAttributes())
            .hasSize(1)
            .containsEntry(attKey1, List.of(attVal1));
    }

    @Test
    void setActiveOn() {
        Date activeOn = new Date();

        PoolQualifier qualifier = new PoolQualifier()
            .setActiveOn(activeOn);

        assertThat(qualifier.getActiveOn())
            .isEqualTo(activeOn);
    }

    @Test
    void setAddFuture() {
        PoolQualifier qualifier = new PoolQualifier()
            .setAddFuture(true);

        assertThat(qualifier.getAddFuture())
            .isTrue();
    }

    @Test
    void setOnlyFuture() {
        PoolQualifier qualifier = new PoolQualifier()
            .setOnlyFuture(true);

        assertThat(qualifier.isOnlyFuture())
            .isTrue();
    }

    @Test
    void setIncludeWarnings() {
        PoolQualifier qualifier = new PoolQualifier()
            .setIncludeWarnings(true);

        assertThat(qualifier.includeWarnings()).isTrue();
    }

    @Test
    void setAfter() {
        Date after = new Date();

        PoolQualifier qualifier = new PoolQualifier()
            .setAfter(after);

        assertThat(qualifier.getAfter())
            .isNotNull()
            .isEqualTo(after);
    }

    @Test
    void setConsumer() {
        Consumer consumer = TestUtil.createConsumer();

        PoolQualifier qualifier = new PoolQualifier()
            .setConsumer(consumer);

        assertThat(qualifier.getConsumer())
            .isNotNull()
            .isEqualTo(consumer);
    }

    @Test
    void setOwnerId() {
        String ownerId = TestUtil.randomString();

        PoolQualifier qualifier = new PoolQualifier()
            .setOwnerId(ownerId);

        assertThat(qualifier.getOwnerId())
            .isNotNull()
            .isEqualTo(ownerId);
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @NullAndEmptySource
    void addSubscriptionIdWithInvalidId(String invalidIdSubscriptionId) {
        String id = TestUtil.randomString();

        PoolQualifier qualifier = new PoolQualifier()
            .addSubscriptionId(id)
            .addSubscriptionId(invalidIdSubscriptionId);

        assertThat(qualifier.getSubscriptionIds())
            .isNotNull()
            .singleElement()
            .isEqualTo(id);
    }

    @Test
    void addSubscriptionId() {
        String subscriptionId1 = TestUtil.randomString();
        String subscriptionId2 = TestUtil.randomString();

        PoolQualifier qualifier = new PoolQualifier()
            .addSubscriptionId(subscriptionId1)
            .addSubscriptionId(subscriptionId2);

        assertThat(qualifier.getSubscriptionIds())
            .containsExactlyInAnyOrder(subscriptionId1, subscriptionId2);
    }

    @Test
    void addSubscriptionIdsWithNullCollection() {
        PoolQualifier qualifier = new PoolQualifier()
            .addSubscriptionIds(null);

        assertThat(qualifier.getSubscriptionIds())
            .isEmpty();
    }

    @Test
    void addSubscriptionIdsWithEmptyCollection() {
        PoolQualifier qualifier = new PoolQualifier()
            .addSubscriptionIds(new ArrayList<>());

        assertThat(qualifier.getSubscriptionIds())
            .isEmpty();
    }

    @Test
    void addSubscriptionIdsWithNullCollectionEntry() {
        String subscriptionId1 = TestUtil.randomString();
        String subscriptionId2 = TestUtil.randomString();
        List<String> subIds = new ArrayList<>();
        subIds.add(subscriptionId1);
        subIds.add(subscriptionId2);

        PoolQualifier qualifier = new PoolQualifier()
            .addSubscriptionIds(subIds);

        assertThat(qualifier.getSubscriptionIds())
            .containsExactlyInAnyOrder(subscriptionId1, subscriptionId2);

        String subscriptionId3 = null;
        String subscriptionId4 = TestUtil.randomString();
        List<String> subIds2 = new ArrayList<>();
        subIds2.add(subscriptionId3);
        subIds2.add(subscriptionId4);

        qualifier.addSubscriptionIds(subIds2);

        assertThat(qualifier.getSubscriptionIds())
            .containsExactlyInAnyOrder(subscriptionId1, subscriptionId2, subscriptionId4);
    }

    @Test
    void addSubscriptionIds() {
        String subscriptionId1 = TestUtil.randomString();
        String subscriptionId2 = TestUtil.randomString();
        PoolQualifier qualifier = new PoolQualifier()
            .addSubscriptionIds(List.of(subscriptionId1, subscriptionId2));

        assertThat(qualifier.getSubscriptionIds())
            .containsExactlyInAnyOrder(subscriptionId1, subscriptionId2);

        String subscriptionId3 = TestUtil.randomString();
        String subscriptionId4 = TestUtil.randomString();
        qualifier.addSubscriptionIds(List.of(subscriptionId3, subscriptionId4));

        assertThat(qualifier.getSubscriptionIds())
            .containsExactlyInAnyOrder(subscriptionId1, subscriptionId2, subscriptionId3, subscriptionId4);
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @NullAndEmptySource
    void removeSubscriptionIdWithInvalidId(String invalidIdSubscriptionId) {
        String subscriptionId1 = TestUtil.randomString();
        String subscriptionId2 = TestUtil.randomString();
        PoolQualifier qualifier = new PoolQualifier()
            .addSubscriptionIds(List.of(subscriptionId1, subscriptionId2));

        qualifier.removeSubscriptionId(invalidIdSubscriptionId);

        assertThat(qualifier.getSubscriptionIds())
            .containsExactlyInAnyOrder(subscriptionId1, subscriptionId2);
    }

    @Test
    void removeSubscriptionId() {
        String subscriptionId1 = TestUtil.randomString();
        String subscriptionId2 = TestUtil.randomString();
        PoolQualifier qualifier = new PoolQualifier()
            .addSubscriptionIds(List.of(subscriptionId1, subscriptionId2));

        qualifier.removeSubscriptionId(subscriptionId1);

        assertThat(qualifier.getSubscriptionIds())
            .singleElement()
            .isEqualTo(subscriptionId2);
    }

    @Test
    void setActivationKey() {
        ActivationKey key = new ActivationKey()
            .setId(TestUtil.randomString())
            .setName(TestUtil.randomString());

        PoolQualifier qualifier = new PoolQualifier()
            .setActivationKey(key);

        assertThat(qualifier.getActivationKey())
            .isEqualTo(key);
    }

}
