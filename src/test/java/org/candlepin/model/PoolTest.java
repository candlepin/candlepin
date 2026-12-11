/*
 * Copyright (c) 2009 - 2025 Red Hat, Inc.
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

import org.candlepin.model.Pool.PoolType;
import org.candlepin.test.DatabaseTestFixture;
import org.candlepin.test.TestUtil;

import org.hibernate.Hibernate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.reflect.Field;

/**
 * Test suite for the Pool object
 */
class PoolTest {

    @Test
    void unlimitedPoolsNeverOverflow() {
        Pool pool = new Pool()
            .setConsumed(9001L)
            .setQuantity(-1L);

        assertThat(pool.isOverflowing()).isFalse();
    }

    @Test
    void isOverflowingUnconsumed() {
        Pool pool = new Pool()
            .setConsumed(0L)
            .setQuantity(10L);

        assertThat(pool.isOverflowing()).isFalse();
    }

    @Test
    void isOverflowingUnderConsumed() {
        Pool pool = new Pool()
            .setConsumed(5L)
            .setQuantity(10L);

        assertThat(pool.isOverflowing()).isFalse();
    }

    @Test
    void isOverflowingOverConsumed() {
        Pool pool = new Pool()
            .setConsumed(50L)
            .setQuantity(10L);

        assertThat(pool.isOverflowing()).isTrue();
    }

    @Test
    void adjustQuantity() {
        Pool pool = new Pool()
            .setQuantity(10L);

        long quantity = pool.adjustQuantity(2L);
        assertThat(quantity).isEqualTo(12L);

        // NOTE: pool.adjustQuantity DOES NOT CHANGE THE POOL'S QUANTITY (what!?)
        assertThat(pool.getQuantity()).isEqualTo(10L);

        quantity = pool.adjustQuantity(-2L);
        assertThat(quantity).isEqualTo(8L);
        assertThat(pool.getQuantity()).isEqualTo(10L);
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @ValueSource(longs = { -2L, -20L, -200L })
    void adjustQuantityDoesNotReturnNegativeQuantities(long adjustment) {
        Pool pool = new Pool()
            .setQuantity(1L);

        long quantity = pool.adjustQuantity(adjustment);
        assertThat(quantity).isZero();
        assertThat(pool.getQuantity()).isOne();
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @ValueSource(ints = { -1, 0, 1, 10, 100, 1000, 10000, 1000000 })
    void entitlementsAlwaysAvailableForUnlimitedPools(int qtyToConsume) {
        Pool pool = new Pool()
            .setQuantity(-1L);

        assertThat(pool.entitlementsAvailable(qtyToConsume)).isTrue();
    }

    @Test
    void poolTypeNormalAsDefault() {
        Pool pool = new Pool();

        assertThat(pool.getType()).isEqualTo(PoolType.NORMAL);
    }

    @Test
    void poolTypeBonus() {
        Pool pool = new Pool()
            .setAttribute(Pool.Attributes.DERIVED_POOL, "true");

        assertThat(pool.getType()).isEqualTo(PoolType.BONUS);
    }

    @Test
    void poolTypeEntitlementDerived() {
        Pool pool = new Pool()
            .setAttribute(Pool.Attributes.DERIVED_POOL, "true")
            .setSourceEntitlement(new Entitlement())
            .setSourceStack(null);

        assertThat(pool.getType()).isEqualTo(PoolType.ENTITLEMENT_DERIVED);
    }

    @Test
    void poolTypeStackDerived() {
        Pool pool = new Pool()
            .setAttribute(Pool.Attributes.DERIVED_POOL, "true")
            .setSourceEntitlement(null)
            .setSourceStack(new SourceStack(new Consumer(), "something"));

        assertThat(pool.getType()).isEqualTo(PoolType.STACK_DERIVED);
    }

    @Test
    void poolTypeUnmappedGuestFromAttribute() {
        Pool pool = new Pool()
            .setAttribute(Pool.Attributes.DERIVED_POOL, "true")
            .setAttribute(Pool.Attributes.UNMAPPED_GUESTS_ONLY, "true")
            .setSourceEntitlement(null)
            .setSourceStack(null);

        assertThat(pool.getType()).isEqualTo(PoolType.UNMAPPED_GUEST);
    }

    @Test
    void poolTypeUnmappedGuest() {
        Pool pool = new Pool()
            .setAttribute(Pool.Attributes.DERIVED_POOL, "true")
            .setAttribute(Pool.Attributes.UNMAPPED_GUESTS_ONLY, "true")
            .setSourceEntitlement(new Entitlement())
            .setSourceStack(null);

        assertThat(pool.getType()).isEqualTo(PoolType.UNMAPPED_GUEST);
    }

    @Test
    void poolTypeNormalWithStack() {
        Pool pool = new Pool()
            .setSourceStack(new SourceStack(new Consumer(), "something"));

        assertThat(pool.getType()).isEqualTo(PoolType.NORMAL);
    }

    @Test
    void setSourceSubIdFromNull() {
        Pool pool = new Pool();

        assertThat(pool.getSourceSubscription()).isNull();

        pool.setSubscriptionId("test_sub_id");

        assertThat(pool.getSourceSubscription()).isNotNull();
        assertThat(pool.getSourceSubscription().getSubscriptionId()).isEqualTo("test_sub_id");
        assertThat(pool.getSourceSubscription().getSubscriptionSubKey()).isNull();
    }

    @Test
    void updateSourceSubIdFromValue() {
        SourceSubscription srcsub = new SourceSubscription()
            .setSubscriptionId("test_sub_id")
            .setSubscriptionSubKey("test_sub_key");

        Pool pool = new Pool()
            .setSourceSubscription(srcsub);

        assertThat(pool.getSourceSubscription()).isEqualTo(srcsub);

        pool.setSubscriptionId("updated_sub_id");

        assertThat(pool.getSourceSubscription()).isNotNull();
        assertThat(pool.getSourceSubscription().getSubscriptionId()).isEqualTo("updated_sub_id");
        assertThat(pool.getSourceSubscription().getSubscriptionSubKey()).isEqualTo("test_sub_key");
    }

    /**
     * Verifies that the SourceSubscription object is cleared when clearing the subscription ID
     * when the subscription subkey is also null.
     */
    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @NullAndEmptySource
    void clearSourceSubIdClearsSourceSub(String value) {
        SourceSubscription srcsub = new SourceSubscription()
            .setSubscriptionId("test_sub_id")
            .setSubscriptionSubKey(null);

        Pool pool = new Pool()
            .setSourceSubscription(srcsub);

        assertThat(pool.getSourceSubscription()).isNotNull();

        pool.setSubscriptionId(value);
        assertThat(pool.getSourceSubscription()).isNull();
    }

    @Test
    void setSourceSubKeyFromNull() {
        Pool pool = new Pool();

        assertThat(pool.getSourceSubscription()).isNull();

        pool.setSubscriptionSubKey("test_sub_key");

        assertThat(pool.getSourceSubscription()).isNotNull();
        assertThat(pool.getSourceSubscription().getSubscriptionSubKey()).isEqualTo("test_sub_key");
        assertThat(pool.getSourceSubscription().getSubscriptionId()).isNull();
    }

    @Test
    void updateSourceSubKeyFromValue() {
        SourceSubscription srcsub = new SourceSubscription()
            .setSubscriptionId("test_sub_id")
            .setSubscriptionSubKey("test_sub_key");

        Pool pool = new Pool()
            .setSourceSubscription(srcsub);

        assertThat(pool.getSourceSubscription()).isEqualTo(srcsub);

        pool.setSubscriptionSubKey("updated_sub_key");

        assertThat(pool.getSourceSubscription()).isNotNull();
        assertThat(pool.getSourceSubscription().getSubscriptionSubKey()).isEqualTo("updated_sub_key");
        assertThat(pool.getSourceSubscription().getSubscriptionId()).isEqualTo("test_sub_id");
    }

    /**
     * Verifies that the SourceSubscription object is cleared when clearing the subscription subkey
     * when the subscription ID is also null.
     */
    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @NullAndEmptySource
    void clearSourceSubKeyClearsSourceSub(String value) {
        SourceSubscription srcsub = new SourceSubscription()
            .setSubscriptionId(null)
            .setSubscriptionSubKey("test_sub_key");

        Pool pool = new Pool()
            .setSourceSubscription(srcsub);

        assertThat(pool.getSourceSubscription()).isNotNull();

        pool.setSubscriptionSubKey(value);
        assertThat(pool.getSourceSubscription()).isNull();
    }

    @Test
    void isDerivedPool() {
        Owner owner = new Owner();
        Product prod = new Product();

        Pool pool = new Pool()
            .setOwner(owner)
            .setProduct(prod)
            .setQuantity(1000L)
            .setAttribute(Pool.Attributes.DERIVED_POOL, "true");

        assertThat(pool.isDerived()).isTrue();
    }

    @Test
    void isNotDerivedPool() {
        Owner owner = new Owner();
        Product prod = new Product();

        Pool pool = new Pool()
            .setOwner(owner)
            .setProduct(prod)
            .setQuantity(1000L);

        assertThat(pool.isDerived()).isFalse();
    }

    @Test
    void poolWithNullManagedFieldInDBIsNotFlaggedAsManaged() throws Exception {
        // This test verifies that if the Pool.managed flag somehow ends up null in the DB, we don't crash
        // out while trying to access it.

        Owner owner = new Owner();
        Product prod = new Product();

        Pool pool = new Pool()
            .setOwner(owner)
            .setProduct(prod)
            .setQuantity(1000L);

        // Use reflection to set the field to null, since we have no normal way of doing that
        Field managedField = Pool.class.getDeclaredField("managed");
        managedField.setAccessible(true);
        managedField.set(pool, null);

        // Assert default value of "false" when managed ends up as a null
        assertThat(pool.isManaged()).isFalse();
    }

    @Nested
    @DisplayName("Field Access Tests")
    class FieldAccessTest extends DatabaseTestFixture {

        @Test
        void getProductUuidWithDesyncedProduct() throws Exception {
            Owner owner = this.createOwner();
            Product product = this.createProduct();
            Pool pool = this.createPool(owner, product);

            // We don't want to persist the upcoming changes to the pool, so commit now
            this.commitTransaction();
            this.getEntityManager().clear();

            Field prodField = pool.getClass().getDeclaredField("product");
            prodField.setAccessible(true);
            prodField.set(pool, null);

            assertThat(pool.getProductUuid()).isNull();
        }

        @Test
        void getProductUuidWithNullProductUuidAndHydratedProduct() throws Exception {
            Owner owner = this.createOwner();
            Product product1 = this.createProduct();
            Product product2 = this.createProduct();
            Pool pool1 = this.createPool(owner, product1);
            Pool pool2 = this.createPool(owner, product2);

            this.commitTransaction();
            this.getEntityManager().clear();

            Pool retrievedPool1 = this.poolCurator.get(pool1.getId());
            Pool retrievedPool2 = this.poolCurator.get(pool2.getId());
            assertThat(Hibernate.isInitialized(retrievedPool1.getProduct())).isFalse();
            assertThat(Hibernate.isInitialized(retrievedPool2.getProduct())).isFalse();

            // Hydrate pool2's product
            Hibernate.initialize(retrievedPool2.getProduct());
            Product prodSpy = spy(retrievedPool2.getProduct());
            retrievedPool1.setProduct(prodSpy);
            assertThat(Hibernate.isInitialized(retrievedPool1.getProduct())).isTrue();

            String actual = retrievedPool1.getProductUuid();
            assertThat(actual).isEqualTo(product2.getUuid());
            verify(prodSpy).getUuid();
        }

        @Test
        void getProductUuidWithNullProductUuidAndUnhydratedProduct() throws Exception {
            Owner owner = this.createOwner();
            Product product1 = this.createProduct();
            Product product2 = this.createProduct();
            Pool pool1 = this.createPool(owner, product1);
            Pool pool2 = this.createPool(owner, product2);

            this.commitTransaction();
            this.getEntityManager().clear();

            Pool retrievedPool1 = this.poolCurator.get(pool1.getId());
            Pool retrievedPool2 = this.poolCurator.get(pool2.getId());
            assertThat(Hibernate.isInitialized(retrievedPool1.getProduct())).isFalse();
            assertThat(Hibernate.isInitialized(retrievedPool2.getProduct())).isFalse();

            // Should read the product uuid value from the productuuid field and not from the Product object
            String actual = retrievedPool1.getProductUuid();
            assertThat(actual).isEqualTo(product1.getUuid());
            assertThat(Hibernate.isInitialized(retrievedPool1.getProduct())).isFalse();

            // Set the product to another proxy object.
            Product prodSpy = spy(retrievedPool2.getProduct());
            retrievedPool1.setProduct(prodSpy);
            assertThat(Hibernate.isInitialized(retrievedPool1.getProduct())).isFalse();

            // Perform a lazy lookup on the Product object to retrieve the uuid
            actual = retrievedPool1.getProductUuid();
            assertThat(actual).isEqualTo(product2.getUuid());
            verify(prodSpy).getUuid();
            // The product's uuid is cached in the ByteBuddyInterceptor on the Proxy object and that is used
            // instead of a lazy lookup.
            assertThat(Hibernate.isInitialized(retrievedPool1.getProduct())).isFalse();
        }

        @Test
        void getProductUuidWithPopulatedProductUuidAndUnhydratedProduct() throws Exception {
            Owner owner = this.createOwner();
            Product product = this.createProduct();
            Pool pool = this.createPool(owner, product);

            this.commitTransaction();
            this.getEntityManager().clear();

            Pool retrievedPool = this.poolCurator.get(pool.getId());
            Product prodSpy = spy(retrievedPool.getProduct());
            Field prodField = pool.getClass().getDeclaredField("product");
            prodField.setAccessible(true);
            prodField.set(pool, prodSpy);

            String actual = retrievedPool.getProductUuid();

            assertThat(actual).isEqualTo(product.getUuid());
            verify(prodSpy, never()).getUuid();
            assertThat(Hibernate.isInitialized(retrievedPool.getProduct())).isFalse();
        }

        @Test
        void getOwnerKey() {
            Owner owner = this.createOwner();
            Product product = this.createProduct();
            Pool pool = this.createPool(owner, product);

            assertThat(pool.getOwnerKey()).isEqualTo(owner.getKey());
        }

        @Test
        void getOwnerKeyWithNoOwner() {
            Pool pool = new Pool();

            assertThat(pool.getOwnerKey()).isNull();
        }

        @Test
        void isOwnerAnonymousWithNullOwner() {
            Pool pool = new Pool();

            assertThat(pool.isOwnerAnonymous()).isFalse();
        }

        @ParameterizedTest
        @NullSource
        @ValueSource(booleans = { true, false })
        void isOwnerAnonymous(Boolean anonymous) {
            Owner owner = TestUtil.createOwner(TestUtil.randomString(), TestUtil.randomString())
                .setId(null)
                .setAnonymous(anonymous);

            owner = this.ownerCurator.create(owner);

            Product product = this.createProduct();
            Pool pool = this.createPool(owner, product);

            boolean expected = anonymous == null ? false : anonymous;
            assertThat(pool.isOwnerAnonymous()).isEqualTo(expected);
        }
    }
}
