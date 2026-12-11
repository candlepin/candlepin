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
package org.candlepin.policy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import org.candlepin.auth.UserPrincipal;
import org.candlepin.bind.PoolOperations;
import org.candlepin.config.ConfigProperties;
import org.candlepin.config.Configuration;
import org.candlepin.controller.PoolConverter;
import org.candlepin.controller.PoolService;
import org.candlepin.model.Consumer;
import org.candlepin.model.ConsumerType;
import org.candlepin.model.ConsumerType.ConsumerTypeEnum;
import org.candlepin.model.Entitlement;
import org.candlepin.model.EntitlementCurator;
import org.candlepin.model.Owner;
import org.candlepin.model.Pool;
import org.candlepin.model.Product;
import org.candlepin.model.ProductCurator;
import org.candlepin.model.Rules;
import org.candlepin.model.RulesCurator;
import org.candlepin.model.dto.Subscription;
import org.candlepin.policy.js.pool.PoolHelper;
import org.candlepin.policy.js.pool.PoolRules;
import org.candlepin.policy.js.pool.PoolUpdate;
import org.candlepin.test.TestUtil;
import org.candlepin.util.Util;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;


/**
 * JsPoolRulesTest: Tests for the default rules.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PoolRulesStackDerivedTest {

    private PoolRules poolRules;
    private Consumer consumer;

    @Mock
    private RulesCurator rulesCuratorMock;
    @Mock
    private PoolService poolService;
    @Mock
    private Configuration configMock;
    @Mock
    private EntitlementCurator entCurMock;
    @Mock
    private ProductCurator productCurator;
    @Mock
    private PoolConverter poolConverter;

    private UserPrincipal principal;
    private Owner owner;

    private Subscription sub1;
    private Subscription sub2;
    private Subscription sub3;
    private Subscription sub4;

    private Pool pool1;
    private Pool pool2;
    private Pool pool3;
    private Pool pool4;

    // Marketing products:
    private Product prod1;
    private Product prod2;
    private Product prod3;

    // Engineering (provided) products:
    private Product provided1;
    private Product provided2;
    private Product provided3;
    private Product provided4;

    private List<Entitlement> stackedEnts = new LinkedList<>();

    private Pool stackDerivedPool;

    private static final String STACK = "a-stack";

    @BeforeEach
    void setUp() {
        // Load the default production rules:
        InputStream is = this.getClass().getResourceAsStream(RulesCurator.DEFAULT_RULES_FILE);
        Rules rules = new Rules(Util.readFile(is));

        when(rulesCuratorMock.getUpdated()).thenReturn(new Date());
        when(rulesCuratorMock.getRules()).thenReturn(rules);

        when(configMock.getInt(ConfigProperties.PRODUCT_CACHE_MAX)).thenReturn(100);

        poolRules = new PoolRules(configMock, entCurMock, poolConverter);
        principal = TestUtil.createOwnerPrincipal();
        owner = principal.getOwners().get(0);

        ConsumerType ctype = new ConsumerType(ConsumerTypeEnum.SYSTEM);
        ctype.setId("test-ctype");

        consumer = new Consumer()
            .setName("consumer")
            .setUsername("registeredbybob")
            .setOwner(owner)
            .setType(ctype);

        // Two subtly different products stacked together:
        prod1 = TestUtil.createProduct("prod1", "prod1");
        prod1.setAttribute(Product.Attributes.VIRT_LIMIT, "2");
        prod1.setAttribute(Product.Attributes.STACKING_ID, STACK);
        prod1.setAttribute("testattr1", "1");

        prod2 = TestUtil.createProduct("prod2", "prod2");
        prod2.setAttribute(Product.Attributes.VIRT_LIMIT, "unlimited");
        prod2.setAttribute(Product.Attributes.STACKING_ID, STACK);
        prod2.setAttribute("testattr2", "2");

        prod3 = TestUtil.createProduct("prod3", "prod3");
        prod3.setAttribute(Product.Attributes.VIRT_LIMIT, "9");
        prod3.setAttribute(Product.Attributes.STACKING_ID, STACK + "3");
        prod3.setAttribute("testattr2", "2");

        provided1 = TestUtil.createProduct();
        provided2 = TestUtil.createProduct();
        provided3 = TestUtil.createProduct();
        provided4 = TestUtil.createProduct();

        prod1.addProvidedProduct(provided1);
        prod2.addProvidedProduct(provided2);
        prod3.addProvidedProduct(provided3);

        // Create three subscriptions with various start/end dates:
        sub1 = createStackedVirtSub(owner, prod1, TestUtil.createDate(2010, 1, 1),
            TestUtil.createDate(2015, 1, 1));
        pool1 = copyFromSub(sub1);

        sub2 = createStackedVirtSub(owner, prod2, TestUtil.createDate(2011, 1, 1),
            TestUtil.createDate(2017, 1, 1));

        pool2 = copyFromSub(sub2);
        prod2.addProvidedProduct(provided3);
        sub3 = createStackedVirtSub(owner, prod2, TestUtil.createDate(2012, 1, 1),
            TestUtil.createDate(2020, 1, 1));
        pool3 = copyFromSub(sub3);

        sub4 = createStackedVirtSub(owner, prod3, TestUtil.createDate(2012, 1, 1),
            TestUtil.createDate(2020, 1, 1));
        pool4 = copyFromSub(sub4);

        // Initial entitlement from one of the pools:
        stackedEnts.add(createEntFromPool(pool2));

        when(entCurMock.findByStackId(consumer, STACK)).thenReturn(stackedEnts);

        pool2.setAttribute(Product.Attributes.VIRT_LIMIT, "60");
        pool4.setAttribute(Product.Attributes.VIRT_LIMIT, "80");

        List<Pool> reqPools = new ArrayList<>();
        reqPools.add(pool2);
        Map<String, Entitlement> entitlements = new HashMap<>();
        entitlements.put(pool2.getId(), stackedEnts.get(0));
        Map<String, Map<String, String>> attributes = new HashMap<>();
        attributes.put(pool2.getId(), PoolHelper.getFlattenedAttributes(pool2));
        PoolOperations poolOperations = PoolHelper.createHostRestrictedPools(poolService,
            consumer, reqPools, entitlements, attributes);
        stackDerivedPool = poolOperations.creations().get(0);

        reqPools.clear();
        reqPools.add(pool4);
        entitlements.clear();
        entitlements.put(pool4.getId(), createEntFromPool(pool4));
        attributes.clear();
        attributes.put(pool4.getId(), PoolHelper.getFlattenedAttributes(pool4));
    }

    private static int lastPoolId = 1;

    /**
     * Creates a Pool and caches stuff
     *
     * @param sub
     * @return
     */
    private Pool copyFromSub(Subscription sub) {
        Pool pool = TestUtil.copyFromSub(sub);
        pool.setId(String.valueOf(lastPoolId++));

        return pool;
    }

    private Subscription createStackedVirtSub(Owner owner, Product product, Date start, Date end) {
        Subscription s = TestUtil.createSubscription(owner, TestUtil.createProduct());
        s.setStartDate(start);
        s.setEndDate(end);
        s.setProduct(product.toDTO());
        s.setContractNumber(Integer.toString(TestUtil.randomInt()));
        s.setOrderNumber(Integer.toString(TestUtil.randomInt()));
        s.setAccountNumber(Integer.toString(TestUtil.randomInt()));
        return s;
    }

    private Entitlement createEntFromPool(Pool pool) {
        Entitlement e = new Entitlement(pool, consumer, owner, 2);
        e.setCreated(new Date());
        try {
            Thread.sleep(1);
        }
        catch (InterruptedException e1) {
            e1.printStackTrace();
        }
        return e;
    }

    @Test
    void initialDates() {
        assertThat(stackDerivedPool.getStartDate()).isEqualTo(pool2.getStartDate());
        assertThat(stackDerivedPool.getEndDate()).isEqualTo(pool2.getEndDate());
    }

    @Test
    void initialOrderInfo() {
        assertThat(stackDerivedPool.getAccountNumber()).isEqualTo(pool2.getAccountNumber());
        assertThat(stackDerivedPool.getAccountNumber()).isEqualTo(pool2.getAccountNumber());
        assertThat(stackDerivedPool.getOrderNumber()).isEqualTo(pool2.getOrderNumber());
    }

    @Test
    void initialProduct() {
        assertThat(stackDerivedPool.getProductId()).isEqualTo(pool2.getProductId());
        assertThat(stackDerivedPool.getProductName()).isEqualTo(pool2.getProductName());
    }

    @Test
    void initialProvidedProducts() {
        assertThat(stackDerivedPool.getProduct().getProvidedProducts()).hasSize(1);
        assertThat(stackDerivedPool.getProduct().getProvidedProducts().iterator().next().getUuid()).isEqualTo(provided2.getUuid());
    }

    @Test
    void initialAttributes() {
        assertThat(stackDerivedPool.getProduct().getAttributes()).hasSize(3);
        assertThat(stackDerivedPool.getProduct().getAttributeValue("testattr2")).isEqualTo("2");
    }

    @Test
    void addEarlierStartDate() {
        stackedEnts.add(createEntFromPool(pool1));
        PoolUpdate update = poolRules.updatePoolFromStack(stackDerivedPool, null);
        assertThat(update.changed()).isTrue();
        assertThat(update.getDatesChanged()).isTrue();
        assertThat(stackDerivedPool.getStartDate()).isEqualTo(pool1.getStartDate());
        assertThat(stackDerivedPool.getEndDate()).isEqualTo(pool2.getEndDate());
    }

    @Test
    void addLaterEndDate() {
        stackedEnts.add(createEntFromPool(pool1));
        stackedEnts.add(createEntFromPool(pool3));
        PoolUpdate update = poolRules.updatePoolFromStack(stackDerivedPool, null);
        assertThat(update.changed()).isTrue();
        assertThat(update.getDatesChanged()).isTrue();
        assertThat(stackDerivedPool.getStartDate()).isEqualTo(pool1.getStartDate());
        assertThat(stackDerivedPool.getEndDate()).isEqualTo(pool3.getEndDate());
    }

    @Test
    void mergedProductAttributes() {
        Entitlement ent1 = createEntFromPool(pool1);
        ent1.setCreated(new Date(System.currentTimeMillis() - 86400000));

        stackedEnts.add(ent1);
        stackedEnts.add(createEntFromPool(pool3));
        PoolUpdate update = poolRules.updatePoolFromStack(stackDerivedPool, null);
        assertThat(update.changed()).isTrue();

        assertThat(update.getProductAttributesChanged()).isTrue();
        assertThat(stackDerivedPool.getProductAttributes()).containsExactlyInAnyOrderEntriesOf(pool1.getProductAttributes());
    }

    @Test
    void removeEldestEntitlement() {
        stackedEnts.add(createEntFromPool(pool1));
        stackedEnts.add(createEntFromPool(pool3));
        poolRules.updatePoolFromStack(stackDerivedPool, null);

        // Should change a variety of settings on the pool.
        stackedEnts.remove(0);
        PoolUpdate update = poolRules.updatePoolFromStack(stackDerivedPool, null);
        assertThat(update.changed()).isTrue();
        assertThat(update.getDatesChanged()).isFalse();

        // Should have changed from pool2 to pool1's info:
        assertThat(stackDerivedPool.getProductId()).isEqualTo(pool1.getProductId());
        assertThat(stackDerivedPool.getProductName()).isEqualTo(pool1.getProductName());

        assertThat(stackDerivedPool.getAccountNumber()).isEqualTo(pool1.getAccountNumber());
        assertThat(stackDerivedPool.getContractNumber()).isEqualTo(pool1.getContractNumber());
        assertThat(stackDerivedPool.getOrderNumber()).isEqualTo(pool1.getOrderNumber());
    }

    @Test
    void removeEarliestStartingEntitlement() {
        stackedEnts.add(createEntFromPool(pool1));
        stackedEnts.add(createEntFromPool(pool3));
        poolRules.updatePoolFromStack(stackDerivedPool, null);

        // Should change a variety of settings on the pool.
        stackedEnts.remove(1);
        PoolUpdate update = poolRules.updatePoolFromStack(stackDerivedPool, null);
        assertThat(update.changed()).isTrue();
        assertThat(update.getDatesChanged()).isTrue();

        assertThat(stackDerivedPool.getStartDate()).isEqualTo(pool2.getStartDate());
        assertThat(stackDerivedPool.getEndDate()).isEqualTo(pool3.getEndDate());
    }

    @Test
    void virtLimitFromFirstVirtLimitEnt() {
        stackedEnts.clear();
        stackedEnts.add(createEntFromPool(pool1));
        stackedEnts.add(createEntFromPool(pool3));

        PoolUpdate update = poolRules.updatePoolFromStack(stackDerivedPool, null);
        assertThat(update.changed()).isTrue();
        assertThat(update.getQuantityChanged()).isTrue();
        assertThat(stackDerivedPool.getQuantity()).isEqualTo((Long) 2L);
    }

    @Test
    void virtLimitFromLastVirtLimitEntWhenFirstIsRemoved() {
        stackedEnts.clear();
        stackedEnts.add(createEntFromPool(pool1));
        stackedEnts.add(createEntFromPool(pool2));
        PoolUpdate update = poolRules.updatePoolFromStack(stackDerivedPool, null);
        assertThat(stackDerivedPool.getQuantity()).isEqualTo((Long) 2L);

        stackedEnts.remove(0);
        update = poolRules.updatePoolFromStack(stackDerivedPool, null);
        assertThat(update.changed()).isTrue();
        assertThat(update.getQuantityChanged()).isTrue();
        assertThat(stackDerivedPool.getQuantity()).isEqualTo(-1L);
    }

    @Test
    void virtLimitNotChangedWhenLastVirtEntIsRemovedFromStack() {
        // Remove virt_limit from pool1 so that it is not considered
        // as virt limiting.
        Product product = pool1.getProduct();
        product.clearAttributes();
        product.setAttribute(Product.Attributes.STACKING_ID, STACK);
        product.setAttribute("testattr2", "2");

        stackedEnts.clear();
        stackedEnts.add(createEntFromPool(pool1));
        stackedEnts.add(createEntFromPool(pool2));

        PoolUpdate update = poolRules.updatePoolFromStack(stackDerivedPool, null);
        assertThat(stackDerivedPool.getQuantity()).isEqualTo(-1L);

        stackedEnts.remove(0);
        update = poolRules.updatePoolFromStack(stackDerivedPool, null);
        assertThat(update.changed()).isTrue();
        assertThat(update.getDatesChanged()).isTrue();
        assertThat(update.getQuantityChanged()).isFalse();
        assertThat(stackDerivedPool.getQuantity()).isEqualTo(-1L);
    }

}
