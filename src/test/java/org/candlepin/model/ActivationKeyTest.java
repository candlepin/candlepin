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

import org.candlepin.model.activationkeys.ActivationKey;
import org.candlepin.test.DatabaseTestFixture;
import org.candlepin.test.TestUtil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Date;


/**
 * ActivationKeyTest
 */
class ActivationKeyTest extends DatabaseTestFixture {

    private Owner owner;

    @BeforeEach
    void setUp() {
        owner = createOwner();
        ownerCurator.create(owner);
    }

    @Test
    void create() {
        ActivationKey key = createActivationKey(owner);
        activationKeyCurator.create(key);
        assertThat(key.getId()).isNotNull();
        assertThat(key.getName()).isNotNull();
        assertThat(key.getServiceLevel()).isNotNull();
        assertThat(key.getDescription()).isNotNull();
        assertThat(key.getOwner()).isEqualTo(owner);
    }

    @Test
    void ownerRelationship() {
        ActivationKey key = createActivationKey(owner);
        activationKeyCurator.create(key);
        ownerCurator.refresh(owner);
        assertThat(owner.getActivationKeys()).isNotNull();
        assertThat(owner.getActivationKeys()).hasSize(1);
    }

    @Test
    void poolRelationship() {
        ActivationKey key = createActivationKey(owner);
        Product prod = TestUtil.createProduct();
        productCurator.create(prod);
        Pool pool = createPool(owner, prod, 12L,
            new Date(), new Date(System.currentTimeMillis() + (365 * 24 * 60 * 60 * 1000)));
        key.addPool(pool, 5L);
        activationKeyCurator.create(key);
        activationKeyCurator.refresh(key);
        assertThat(poolCurator.getActivationKeysForPool(pool)).isNotNull();
        assertThat(key.getPools()).isNotNull();
        assertThat(key.getPools()).hasSize(1);
        assertThat(key.getPools().iterator().next().getQuantity()).isEqualTo(5L);
    }

    @Test
    void nullPoolRelationship() {
        ActivationKey key = createActivationKey(owner);
        Product prod = TestUtil.createProduct();
        productCurator.create(prod);
        Pool pool = createPool(owner, prod, 12L,
            new Date(), new Date(System.currentTimeMillis() + (365 * 24 * 60 * 60 * 1000)));
        key.addPool(pool, null);
        activationKeyCurator.create(key);
        activationKeyCurator.refresh(key);
        assertThat(poolCurator.getActivationKeysForPool(pool)).isNotNull();
        assertThat(key.getPools()).isNotNull();
        assertThat(key.getPools()).hasSize(1);
        assertThat(key.getPools().iterator().next().getQuantity()).isNull();
    }

    @Test
    void activationKeyHasPool() {
        ActivationKey key = this.createActivationKey(this.owner);
        Product prod = TestUtil.createProduct();
        productCurator.create(prod);
        Pool pool = createPool(
            this.owner,
            prod,
            12L,
            new Date(),
            new Date(System.currentTimeMillis() + (365 * 24 * 60 * 60 * 1000)));

        assertThat(key.hasPool(pool)).isFalse();

        key.addPool(pool, 1L);
        assertThat(key.hasPool(pool)).isTrue();

        key.removePool(pool);
        assertThat(key.hasPool(pool)).isFalse();
    }

    @Test
    void activationKeyHasProduct() {
        ActivationKey key = this.createActivationKey(this.owner);
        Product product = TestUtil.createProduct();

        assertThat(key.hasProduct(product)).isFalse();

        key.addProduct(product);
        assertThat(key.hasProduct(product)).isTrue();

        key.removeProduct(product);
        assertThat(key.hasProduct(product)).isFalse();
    }

    @Test
    void getOwnerKey() {
        ActivationKey key = this.createActivationKey(this.owner);

        assertThat(key.getOwnerKey()).isEqualTo(owner.getKey());
    }

    @Test
    void getOwnerKeyWithNoOwner() {
        ActivationKey key = new ActivationKey();

        assertThat(key.getOwnerKey()).isNull();
    }

    @Test
    void isOwnerAnonymousWithNullOwner() {
        ActivationKey key = new ActivationKey();

        assertThat(key.isOwnerAnonymous()).isFalse();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(booleans = { true, false })
    void isOwnerAnonymous(Boolean anonymous) {
        Owner owner = TestUtil.createOwner(TestUtil.randomString(), TestUtil.randomString())
            .setId(null)
            .setAnonymous(anonymous);

        owner = this.ownerCurator.create(owner);

        ActivationKey key = this.createActivationKey(owner);

        boolean expected = anonymous == null ? false : anonymous;
        assertThat(key.isOwnerAnonymous()).isEqualTo(expected);
    }
}
