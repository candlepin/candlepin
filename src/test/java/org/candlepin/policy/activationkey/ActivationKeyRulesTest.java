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
package org.candlepin.policy.activationkey;

import static org.assertj.core.api.Assertions.assertThat;

import org.candlepin.model.Owner;
import org.candlepin.model.Pool;
import org.candlepin.model.Product;
import org.candlepin.model.activationkeys.ActivationKey;
import org.candlepin.policy.ValidationResult;
import org.candlepin.test.TestUtil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.xnap.commons.i18n.I18n;
import org.xnap.commons.i18n.I18nFactory;

import java.util.Locale;


class ActivationKeyRulesTest {

    private ActivationKeyRules actKeyRules;
    private static int poolid = 0;
    private Owner owner;

    @BeforeEach
    void setUp() {
        Locale locale = new Locale("en_US");
        I18n i18n = I18nFactory.getI18n(getClass(), "org.candlepin.i18n.Messages", locale,
            I18nFactory.FALLBACK);
        this.owner = TestUtil.createOwner();
        this.actKeyRules = new ActivationKeyRules(i18n);
    }

    @Test
    void activationKeyRules() {
        ActivationKey key = new ActivationKey();
        key.addPool(genPool(), 1L);
        key.addPool(genPool(), 1L);

        Pool pool = genPool();
        ValidationResult result = actKeyRules.runPoolValidationForActivationKey(key, pool, 1L);
        assertThat(result.getErrorKeys()).isEmpty();
    }

    @Test
    void activationKeyRulesNoPools() {
        ActivationKey key = new ActivationKey();
        Pool pool = genPool();
        ValidationResult result = actKeyRules.runPoolValidationForActivationKey(key, pool, 1L);
        assertThat(result.getErrorKeys()).isEmpty();
    }

    /*
     * Similar to above, but because quantity of the instance based
     * subscription is null, it will attempt to bind the correct
     * amount for physical or virtual systems.
     */
    @Test
    void physicalOnlyOnKeyWithNullInstanceBased() {
        ActivationKey key = new ActivationKey();
        key.addPool(genInstanceBased(), null);

        Pool pool = genPhysOnlyPool();
        // Should be a valid combination
        ValidationResult result = actKeyRules.runPoolValidationForActivationKey(key, pool, 1L);
        assertThat(result.getErrorKeys()).isEmpty();
    }

    /*
     * Adding an invalid (physical) quantity of an instance based subscription
     * should not cause a failure if there are no physical pools.
     */
    @Test
    void allowsAddingVirtQuantityInstanceBased() {
        ActivationKey key = new ActivationKey();
        key.addPool(genPool(), 1L);

        Pool pool = genInstanceBased();
        ValidationResult result = actKeyRules.runPoolValidationForActivationKey(key, pool, 1L);
        assertThat(result.getErrorKeys()).isEmpty();
    }

    @Test
    void activationKeyRulesBadQuantity() {
        ActivationKey key = new ActivationKey();
        Pool pool = genPool();
        ValidationResult result = actKeyRules.runPoolValidationForActivationKey(key, pool, -1L);
        assertThat(result.getErrorKeys()).hasSize(1);
        assertThat(result.getErrorKeys().get(0)).isEqualTo(ActivationKeyRules.ErrorKeys.INVALID_QUANTITY);
    }

    /*
     * the number of available subscriptions shouldn't matter, only
     * the total number
     */
    @Test
    void activationKeyRulesSufficientQuantity() {
        ActivationKey key = new ActivationKey();
        Pool pool = genPool();
        pool.setQuantity(5L);
        pool.setConsumed(4L);

        // Attempting to overconsume the pool
        ValidationResult result = actKeyRules.runPoolValidationForActivationKey(key, pool, 2L);
        assertThat(result.getErrorKeys()).isEmpty();
    }

    @Test
    void activationKeyRulesUnlimitedQuantity() {
        ActivationKey key = new ActivationKey();
        Pool pool = genPool();
        // Unlimited
        pool.setQuantity(-1L);
        pool.setConsumed(4L);

        ValidationResult result = actKeyRules.runPoolValidationForActivationKey(key, pool, 2L);
        assertThat(result.getErrorKeys()).isEmpty();
    }

    @Test
    void doesntAllowPeoplePools() {
        ActivationKey key = new ActivationKey();
        Pool pool = genPoolForType("person");

        ValidationResult result = actKeyRules.runPoolValidationForActivationKey(key, pool, 1L);
        assertThat(result.getErrorKeys()).hasSize(1);
        assertThat(result.getErrorKeys().get(0)).isEqualTo(ActivationKeyRules.ErrorKeys.CANNOT_USE_PERSON_POOLS);
    }

    @Test
    void doesAllowSameConsumerTypePools() {
        ActivationKey key = new ActivationKey();
        key.addPool(genPoolForType("system"), 1L);

        Pool pool = genPoolForType("system");
        ValidationResult result = actKeyRules.runPoolValidationForActivationKey(key, pool, 1L);
        assertThat(result.getErrorKeys()).isEmpty();
    }

    @Test
    void doesAllowSameHostRequires() {
        ActivationKey key = new ActivationKey();
        key.addPool(genHostRestricted("host1"), 1L);

        Pool pool = genHostRestricted("host1");
        ValidationResult result = actKeyRules.runPoolValidationForActivationKey(key, pool, 1L);
        assertThat(result.getErrorKeys()).isEmpty();
    }

    @Test
    void nonMultientOne() {
        ActivationKey key = new ActivationKey();

        Pool pool = genNonMultiEnt();
        ValidationResult result = actKeyRules.runPoolValidationForActivationKey(key, pool, 1L);
        assertThat(result.getErrorKeys()).isEmpty();
    }

    @Test
    void nonMultientMultipleQuantity() {
        ActivationKey key = new ActivationKey();

        Pool pool = genNonMultiEnt();
        ValidationResult result = actKeyRules.runPoolValidationForActivationKey(key, pool, 2L);
        assertThat(result.getErrorKeys()).hasSize(1);
        assertThat(result.getErrorKeys().get(0)).isEqualTo(ActivationKeyRules.ErrorKeys.INVALID_NON_MULTIENT_QUANTITY);
    }

    @Test
    void nonMultientOneTwice() {
        ActivationKey key = new ActivationKey();
        Pool pool = genNonMultiEnt();
        key.addPool(pool, 1L);

        ValidationResult result = actKeyRules.runPoolValidationForActivationKey(key, pool, 1L);
        assertThat(result.getErrorKeys()).hasSize(1);
        assertThat(result.getErrorKeys().get(0)).isEqualTo(ActivationKeyRules.ErrorKeys.ALREADY_EXISTS);
    }

    @Test
    void nullQuantityInstanceAndPhysicalOnly() {
        ActivationKey key = new ActivationKey();
        key.addPool(genInstanceBased(), null);

        ValidationResult result = actKeyRules.runPoolValidationForActivationKey(
            key, genPhysOnlyPool(), 1L);
        assertThat(result.getErrorKeys()).isEmpty();
    }

    private Pool genPool() {
        Pool pool = new Pool();
        pool.setId(String.valueOf(poolid++));
        pool.setQuantity(10L);
        pool.setConsumed(4L);
        pool.setAttribute(Pool.Attributes.MULTI_ENTITLEMENT, "yes");
        pool.setOwner(owner);
        pool.setProduct(TestUtil.createProduct());
        return pool;
    }

    private Pool genNonMultiEnt() {
        Pool pool = genPool();
        pool.setAttribute(Pool.Attributes.MULTI_ENTITLEMENT, "no");
        return pool;
    }

    private Pool genPhysOnlyPool() {
        Pool pool = genPool();
        pool.setAttribute(Pool.Attributes.PHYSICAL_ONLY, "true");
        return pool;
    }

    private Pool genInstanceBased() {
        Pool pool = genPool();
        pool.setAttribute(Product.Attributes.INSTANCE_MULTIPLIER, "2");
        return pool;
    }

    private Pool genPoolForType(String type) {
        Pool pool = genPool();
        pool.setAttribute(Pool.Attributes.REQUIRES_CONSUMER_TYPE, type);
        return pool;
    }

    private Pool genHostRestricted(String host) {
        Pool pool = genPool();
        pool.setAttribute(Pool.Attributes.REQUIRES_HOST, host);
        return pool;
    }
}
