/*
 * Copyright (c) 2009 - 2026 Red Hat, Inc.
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
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.candlepin.model.SourceSubscription.DERIVED_POOL_SUB_KEY;
import static org.candlepin.model.SourceSubscription.PRIMARY_POOL_SUB_KEY;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.anyCollection;
import static org.mockito.Mockito.anyString;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.candlepin.auth.UserPrincipal;
import org.candlepin.config.ConfigProperties;
import org.candlepin.config.Configuration;
import org.candlepin.config.DevConfig;
import org.candlepin.controller.PoolConverter;
import org.candlepin.controller.PoolService;
import org.candlepin.model.Branding;
import org.candlepin.model.Entitlement;
import org.candlepin.model.EntitlementCurator;
import org.candlepin.model.Owner;
import org.candlepin.model.Pool;
import org.candlepin.model.Product;
import org.candlepin.model.ProductCurator;
import org.candlepin.model.Rules;
import org.candlepin.model.RulesCurator;
import org.candlepin.model.SourceSubscription;
import org.candlepin.model.dto.ProductData;
import org.candlepin.model.dto.Subscription;
import org.candlepin.policy.js.pool.PoolRules;
import org.candlepin.policy.js.pool.PoolUpdate;
import org.candlepin.test.TestUtil;
import org.candlepin.util.Util;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.mockito.stubbing.Answer;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import jakarta.persistence.LockModeType;


/**
 * JsPoolRulesTest: Tests for the default rules.
 */
@Execution(ExecutionMode.CONCURRENT)
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PoolRulesTest {

    private static final String DERIVED_ATTR = "lookformeimderived";

    @Mock
    private RulesCurator rulesCurator;
    @Mock
    private PoolService poolService;
    @Mock
    private EntitlementCurator entitlementCurator;
    @Mock
    private ProductCurator productCurator;
    @Mock
    private PoolConverter poolConverter;

    private UserPrincipal principal;
    private Owner owner;

    @BeforeEach
    void setUp() {
        // Load the default production rules:
        InputStream is = this.getClass().getResourceAsStream(RulesCurator.DEFAULT_RULES_FILE);
        Rules rules = new Rules(Util.readFile(is));

        when(rulesCurator.getUpdated()).thenReturn(new Date());
        when(rulesCurator.getRules()).thenReturn(rules);

        principal = TestUtil.createOwnerPrincipal();
        owner = principal.getOwners().get(0);
    }

    private void mockProductLookup(Owner owner, final Map<String, Product> productMap) {
        String namespace = owner != null ? owner.getKey() : null;

        Answer<Product> singleLookupAnswer = iom -> {
            String pid = iom.getArgument(1);
            return productMap.get(pid);
        };

        Answer<Map<String, Product>> multiLookupAnswer = iom -> {
            Collection<String> pids = iom.getArgument(1);

            return Optional.ofNullable(pids)
                .orElse(List.of())
                .stream()
                .map(productMap::get)
                .filter(Objects::nonNull)
                .collect(Collectors.toMap(Product::getId, Function.identity(), (p1, p2) -> p2));
        };

        when(this.productCurator.getProductById(eq(namespace), anyString(), any(LockModeType.class)))
            .thenAnswer(singleLookupAnswer);

        when(this.productCurator.getProductById(eq(namespace), anyString()))
            .thenAnswer(singleLookupAnswer);

        when(this.productCurator.resolveProductId(eq(namespace), anyString(), any(LockModeType.class)))
            .thenAnswer(singleLookupAnswer);

        when(this.productCurator.resolveProductId(eq(namespace), anyString()))
            .thenAnswer(singleLookupAnswer);

        when(this.productCurator.getProductsByIds(eq(namespace), anyCollection(), any(LockModeType.class)))
            .thenAnswer(multiLookupAnswer);

        when(this.productCurator.getProductsByIds(eq(namespace), anyCollection()))
            .thenAnswer(multiLookupAnswer);
    }

    private void mockProductLookup(Owner owner, Product... products) {
        Map<String, Product> productMap = Stream.of(products)
            .filter(Objects::nonNull)
            .collect(Collectors.toMap(Product::getId, Function.identity(), (p1, p2) -> p2));

        this.mockProductLookup(owner, productMap);
    }

    @Test
    void hostedVirtLimitBadValueDoesntTraceBack() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "false")));

        Product product = TestUtil.createProduct()
            .setAttribute(Product.Attributes.VIRT_LIMIT, "badvalue");

        Pool pool = TestUtil.createPool(owner, product)
            .setQuantity(10L);

        this.mockProductLookup(null, product);

        List<Pool> pools = null;
        assertDoesNotThrow(() -> {
            pools = poolRules.createAndEnrichPools(pool, new LinkedList<>());
        }, "Create pools should not have thrown an exception on bad value for virt_limit: ");
        assertThat(pools).hasSize(1);

        Pool physicalPool = pools.get(0);
        physicalPool.setId("physical");

        assertThat(physicalPool.getQuantity()).isEqualTo(10L);
        assertThat(physicalPool.getAttributes()).isEmpty();
    }

    @Test
    void providedProductsChanged() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "true")));
        // Pool with two provided products:
        Pool p = TestUtil.createPool(owner, TestUtil.createProduct());
        Product product1 = TestUtil.createProduct();
        Product product2 = TestUtil.createProduct();
        Product product3 = TestUtil.createProduct();
        p.getProduct().addProvidedProduct(product1);
        p.getProduct().addProvidedProduct(product2);

        // Setup a pool with a single (different) provided product:
        Pool p1 = this.clonePool(p);
        p1.getProduct().getProvidedProducts().clear();
        p1.getProduct().addProvidedProduct(product3);

        List<PoolUpdate> updates = poolRules.updatePools(p, List.of(p1), p.getQuantity(),
            TestUtil.stubChangedProducts(p.getProduct()));
        assertThat(updates).hasSize(1);

        PoolUpdate update = updates.get(0);
        assertThat(update.getProductsChanged()).isTrue();
        assertThat(update.getDatesChanged()).isFalse();
        assertThat(update.getQuantityChanged()).isFalse();
    }

    @Test
    void productNameChanged() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "true")));
        Pool p = TestUtil.createPool(owner, TestUtil.createProduct());

        // Setup a pool with a single (different) provided product:
        Pool p1 = this.clonePool(p);
        p1.getProduct().setName("somethingelse");

        List<PoolUpdate> updates = poolRules.updatePools(p, List.of(p1), p.getQuantity(),
            TestUtil.stubChangedProducts(p.getProduct()));
        assertThat(updates).hasSize(1);

        PoolUpdate update = updates.get(0);
        assertThat(update.getProductsChanged()).isTrue();
        assertThat(update.getDatesChanged()).isFalse();
        assertThat(update.getQuantityChanged()).isFalse();
        assertThat(update.getPool().getProductName()).isEqualTo(p.getProduct().getName());
    }

    @Test
    void datesChanged() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "true")));
        Pool p = TestUtil.createPool(owner, TestUtil.createProduct());

        // Setup a pool with a single (different) provided product:
        Pool p1 = this.clonePool(p);
        p1.setEndDate(new Date());

        List<Pool> existingPools = List.of(p1);
        List<PoolUpdate> updates = poolRules.updatePools(p, List.of(p1), p.getQuantity(),
            Collections.emptyMap());

        assertThat(updates).hasSize(1);
        PoolUpdate update = updates.get(0);
        assertThat(update.getProductsChanged()).isFalse();
        assertThat(update.getDatesChanged()).isTrue();
        assertThat(update.getQuantityChanged()).isFalse();
        assertThat(update.getPool().getEndDate()).isEqualTo(p.getEndDate());
    }

    @Test
    void quantityChanged() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "true")));
        Pool p = TestUtil.createPool(owner, TestUtil.createProduct());

        // Setup a pool with a single (different) provided product:
        Pool p1 = this.clonePool(p);
        p1.setQuantity(2000L);

        List<PoolUpdate> updates = poolRules.updatePools(p, List.of(p1), p.getQuantity(),
            Collections.emptyMap());

        assertThat(updates).hasSize(1);
        PoolUpdate update = updates.get(0);
        assertThat(update.getProductsChanged()).isFalse();
        assertThat(update.getDatesChanged()).isFalse();
        assertThat(update.getQuantityChanged()).isTrue();
        assertThat(update.getPool().getQuantity()).isEqualTo(p.getQuantity());
    }

    @Test
    void productBrandingChanged() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "true")));
        Pool p = TestUtil.createPool(owner, TestUtil.createProduct());

        Pool p1 = this.clonePool(p);

        // Add some branding to the pool's product and do an update:
        Branding b1 = new Branding(p.getProduct(), "8000", "Awesome OS Branded", "OS");
        Branding b2 = new Branding(p.getProduct(), "8001", "Awesome OS Branded 2", "OS");
        p.getProduct().addBranding(b1);
        p.getProduct().addBranding(b2);

        List<PoolUpdate> updates = poolRules.updatePools(p, List.of(p1), p.getQuantity(),
            TestUtil.stubChangedProducts(p.getProduct()));

        assertThat(updates).hasSize(1);
        PoolUpdate update = updates.get(0);
        assertThat(update.getProductsChanged()).isTrue();
        assertThat(update.getDatesChanged()).isFalse();
        assertThat(update.getQuantityChanged()).isFalse();
        assertThat(update.getPool().getProduct().getBranding()).hasSize(p.getProduct().getBranding().size());
    }

    @Test
    void productBrandingDidntChange() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "true")));
        Pool p = TestUtil.createPool(owner, TestUtil.createProduct());

        // Add some branding to the subscription and do an update:
        Branding b1 = new Branding(p.getProduct(), "8000", "Awesome OS Branded", "OS");
        Branding b2 = new Branding(p.getProduct(), "8001", "Awesome OS Branded 2", "OS");
        Product product = p.getProduct();
        product.setBranding(Arrays.asList(b1, b2));
        p.setProduct(product);

        // Copy the pool with the branding to begin with:
        Pool p1 = this.clonePool(p);

        List<PoolUpdate> updates = poolRules.updatePools(p, List.of(p1), p.getQuantity(),
            Collections.emptyMap());

        assertThat(updates).hasSize(0);
    }

    @Test
    void virtOnlyQuantityChanged() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "false")));
        Pool p = TestUtil.createPool(owner, TestUtil.createProduct());
        p.getProduct().setAttribute(Product.Attributes.VIRT_LIMIT, "5");
        p.setQuantity(10L);

        // Setup a pool with a single (different) provided product:
        Pool p1 = this.clonePool(p);
        p1.setAttribute(Product.Attributes.VIRT_ONLY, "true");
        p1.setAttribute(Pool.Attributes.DERIVED_POOL, "true");
        p1.setQuantity(40L);

        List<PoolUpdate> updates = poolRules.updatePools(p, List.of(p1), p.getQuantity(), null);
        assertThat(updates).hasSize(1);

        PoolUpdate update = updates.get(0);
        assertThat(update.getProductsChanged()).isFalse();
        assertThat(update.getDatesChanged()).isFalse();
        assertThat(update.getProductAttributesChanged()).isFalse();
        assertThat(update.getQuantityChanged()).isTrue();
        assertThat(update.getPool().getQuantity()).isEqualTo(50L);
    }

    @Test
    void updatePoolSubProvidedProductsChanged() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "true")));

        // Pool with two provided products:
        Product product1 = TestUtil.createProduct();
        Product product2 = TestUtil.createProduct();
        Product product3 = TestUtil.createProduct();

        Product subProduct1 = TestUtil.createProduct();
        subProduct1.addProvidedProduct(product1);
        subProduct1.addProvidedProduct(product2);

        Product mktProduct1 = TestUtil.createProduct();
        mktProduct1.setDerivedProduct(subProduct1);

        Pool pool1 = TestUtil.createPool(owner, mktProduct1);

        // Setup a pool with a single (different) provided product:
        Product subProduct2 = TestUtil.createProduct();
        subProduct2.addProvidedProduct(product3);

        Product mktProduct2 = (Product) mktProduct1.clone();
        mktProduct2.setDerivedProduct(subProduct2);

        Pool pool2 = this.clonePool(pool1)
            .setProduct(mktProduct2);

        List<PoolUpdate> updates = poolRules.updatePools(pool1, List.of(pool2), pool1.getQuantity(),
            TestUtil.stubChangedProducts(mktProduct1, subProduct1));

        assertThat(updates).hasSize(1);
        assertThat(updates.get(0).getPool().getDerivedProduct().getProvidedProducts()).hasSize(2);
    }

    /*
     * Bonus pools should be created at pool creation time if the host_limited attribute is present on
     * the product. A tag will be added to the created pool. Host specific bonus pools will still be
     * created during binding.
     */
    @Test
    void virtLimitWithHostLimitedCreatesTaggedBonusPool() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "true")));
        Pool p1 = createVirtLimitPool("virtLimitProduct", 10, 10);
        p1.getProduct().setAttribute(Product.Attributes.HOST_LIMITED, "true");
        List<Pool> pools = poolRules.createAndEnrichPools(p1, new LinkedList<>());
        assertThat(pools).hasSize(2);
        for (Pool p : pools) {
            if (p.getSourceSubscription().getSubscriptionSubKey().equals(DERIVED_POOL_SUB_KEY)) {
                assertThat(p.hasAttribute(Pool.Attributes.UNMAPPED_GUESTS_ONLY)).isTrue();
                assertThat(p.getAttributeValue(Pool.Attributes.UNMAPPED_GUESTS_ONLY)).isEqualTo("true");
            }
        }
    }

    // Make sure host_limited false is working:
    @Test
    void hostedVirtLimitWithHostLimitedFalseCreatesBonusPools() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "false")));
        Pool p = createVirtLimitPool("virtLimitProduct", 10, 10);
        p.getProduct().setAttribute(Product.Attributes.HOST_LIMITED, "false");

        List<Pool> pools = poolRules.createAndEnrichPools(p, new LinkedList<>());

        assertThat(pools).hasSize(2);
    }

    @Test
    void hostedVirtLimitSubCreatesBonusVirtOnlyPool() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "false")));
        Pool p = createVirtLimitPool("virtLimitProduct", 10, 10);
        List<Pool> pools = poolRules.createAndEnrichPools(p, new LinkedList<>());
        assertThat(pools).hasSize(2);

        Pool physicalPool = pools.get(0);
        Pool virtBonusPool = pools.get(1);

        assertThat(physicalPool.getQuantity()).isEqualTo(10L);
        assertThat(physicalPool.getAttributes()).isEmpty();

        // Quantity on bonus pool should be virt limit * sub quantity:
        assertThat(virtBonusPool.getQuantity()).isEqualTo(100L);
        assertThat(virtBonusPool.getAttributeValue(Product.Attributes.VIRT_ONLY)).isEqualTo("true");
        assertThat(virtBonusPool.getProduct().getAttributeValue(Product.Attributes.VIRT_LIMIT)).isEqualTo("10");
    }

    @Test
    void hostedVirtLimitSubCreatesUnlimitedBonusVirtOnlyPool() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "false")));
        Pool p = createVirtLimitPool("virtLimitProduct", 10, 10);
        p.getProduct().setAttribute(Product.Attributes.VIRT_LIMIT, "unlimited");
        List<Pool> pools = poolRules.createAndEnrichPools(p, new LinkedList<>());
        assertThat(pools).hasSize(2);

        Pool virtBonusPool = pools.get(1);

        // Quantity on bonus pool should be unlimited:
        assertThat(virtBonusPool.getQuantity()).isEqualTo(-1L);
    }

    @Test
    void hostedVirtLimitSubUpdatesUnlimitedBonusVirtOnlyPool() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "false")));
        Pool p = createVirtLimitPool("virtLimitProduct", 10, 10);
        p.getProduct().setAttribute(Product.Attributes.VIRT_LIMIT, "unlimited");
        List<Pool> pools = poolRules.createAndEnrichPools(p, new LinkedList<>());
        assertThat(pools).hasSize(2);

        Pool virtBonusPool = pools.get(1);

        // Quantity on bonus pool should be unlimited:
        assertThat(virtBonusPool.getQuantity()).isEqualTo(-1L);

        // Now we update the sub and see if that unlimited pool gets adjusted:
        p.getProduct().setAttribute(Product.Attributes.VIRT_LIMIT, "10");
        List<PoolUpdate> updates = poolRules.updatePools(p, pools, p.getQuantity(),
            TestUtil.stubChangedProducts(p.getProduct()));
        assertThat(updates).hasSize(2);

        PoolUpdate virtUpdate = updates.get(1);
        assertThat(virtUpdate.getPool().getQuantity()).isEqualTo(100L);
    }

    @Test
    void hostedVirtLimitRemovedFromSkuWithoutDerivedProduct() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "false")));
        Pool p = createVirtLimitPool("virtLimitProduct", 10, 10);
        p.getProduct().setAttribute(Product.Attributes.VIRT_LIMIT, "4");
        List<Pool> pools = poolRules.createAndEnrichPools(p, new LinkedList<>());
        assertThat(pools).hasSize(2);

        // Now we remove virt_limit on the incoming subscription product and see if
        // the unlimited pool gets adjusted and flagged for cleanup:
        p.setProduct(TestUtil.createProduct(p.getProduct().getId(), p.getProduct().getName()));
        List<PoolUpdate> updates = poolRules.updatePools(p, pools, p.getQuantity(),
            TestUtil.stubChangedProducts(p.getProduct()));
        assertThat(updates).hasSize(2);

        // Regular pool should be in a sane state:
        PoolUpdate baseUpdate = updates.get(0);
        assertThat(baseUpdate.getPool().getQuantity()).isEqualTo(10L);
        assertThat(baseUpdate.getPool().isMarkedForDelete()).isFalse();

        // Virt bonus pool should have quantity 0 and be flagged for cleanup:
        PoolUpdate virtUpdate = updates.get(1);
        assertThat(virtUpdate.getPool().getQuantity()).isZero();
        assertThat(virtUpdate.getPool().isMarkedForDelete()).isTrue();
    }

    @Test
    void hostedVirtLimitRemovedFromSkuWithDerivedProduct() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "false")));
        Pool p = createVirtLimitPool("virtLimitProduct", 10, 10);

        // also add a derived product
        Product derivedProd = TestUtil.createProduct("test_derived_prod", "test_derived_prod");
        p.getProduct().setDerivedProduct(derivedProd);

        p.getProduct().setAttribute(Product.Attributes.VIRT_LIMIT, "4");
        List<Pool> pools = poolRules.createAndEnrichPools(p, new LinkedList<>());
        assertThat(pools).hasSize(2);

        // Now we remove virt_limit on the incoming subscription product and see if
        // the unlimited pool gets adjusted and flagged for cleanup:
        p.setProduct(TestUtil.createProduct(p.getProduct().getId(), p.getProduct().getName()));
        List<PoolUpdate> updates = poolRules.updatePools(p, pools, p.getQuantity(),
            TestUtil.stubChangedProducts(p.getProduct()));
        assertThat(updates).hasSize(2);

        // Regular pool should be in a sane state:
        PoolUpdate baseUpdate = updates.get(0);
        assertThat(baseUpdate.getPool().getQuantity()).isEqualTo(10L);
        assertThat(baseUpdate.getPool().isMarkedForDelete()).isFalse();

        // Virt bonus pool should have quantity 0 and be flagged for cleanup:
        PoolUpdate virtUpdate = updates.get(1);
        assertThat(virtUpdate.getPool().getQuantity()).isZero();
        assertThat(virtUpdate.getPool().isMarkedForDelete()).isTrue();
    }

    @Test
    void hostedVirtLimitSubWithMultiplierCreatesUnlimitedBonusVirtOnlyPool() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "false")));
        Pool p = createVirtLimitPool("virtLimitProduct", 10, 10);
        p.getProduct().setAttribute(Product.Attributes.VIRT_LIMIT, "unlimited");
        p.getProduct().setMultiplier(5L);
        List<Pool> pools = poolRules.createAndEnrichPools(p, new LinkedList<>());
        assertThat(pools).hasSize(2);

        Pool virtBonusPool = pools.get(1);

        // Quantity on bonus pool should be unlimited:
        assertThat(virtBonusPool.getQuantity()).isEqualTo(-1L);
    }

    @Test
    void hostedVirtLimitSubCreateAttributesTest() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "false")));
        Pool p = createVirtLimitPool("virtLimitProduct", 10, 10);
        p.getProduct().setAttribute(Pool.Attributes.PHYSICAL_ONLY, "true");
        List<Pool> pools = poolRules.createAndEnrichPools(p, new LinkedList<>());

        // Should be no virt_only bonus pool:
        assertThat(pools).hasSize(2);

        int virtOnlyCount = 0;
        for (Pool pool : pools) {
            String virtAttr = pool.getAttributeValue(Pool.Attributes.VIRT_ONLY);

            if ("true".equals(virtAttr)) {
                virtOnlyCount++;
                assertThat(pool.getAttributeValue(Pool.Attributes.PHYSICAL_ONLY)).isEqualTo("false");
            }
        }

        assertThat(virtOnlyCount).isOne();
    }

    @Test
    void standaloneVirtLimitSubCreate() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "true")));
        Pool p = createVirtLimitPool("virtLimitProduct", 10, 10);

        Product provided1 = TestUtil.createProduct();
        Product provided2 = TestUtil.createProduct();
        Product derivedProd = TestUtil.createProduct();
        Product derivedProvidedProd1 = TestUtil.createProduct();
        Product derivedProvidedProd2 = TestUtil.createProduct();

        this.mockProductLookup(null, p.getProduct(), provided1, provided2, derivedProd, derivedProvidedProd1,
            derivedProvidedProd2);

        p.setId("mockPoolRuleTestID");
        p.getProduct().addProvidedProduct(provided1);
        p.getProduct().addProvidedProduct(provided2);

        p.getProduct().setDerivedProduct(derivedProd);
        derivedProd.addProvidedProduct(derivedProvidedProd1);
        derivedProd.addProvidedProduct(derivedProvidedProd2);

        List<Pool> pools = poolRules.createAndEnrichPools(p, new LinkedList<>());

        // Should be virt_only pool for unmapped guests:
        assertThat(pools).hasSize(2);

        Pool physicalPool = pools.get(0);
        assertThat(physicalPool.getAttributes()).isEmpty();
        assertProvidedProducts((Set<Product>) p.getProduct().getProvidedProducts(),
            (Set<Product>) physicalPool.getProduct().getProvidedProducts());

        assertProvidedProducts((Set<Product>) p.getDerivedProduct().getProvidedProducts(),
            (Set<Product>) physicalPool.getDerivedProduct().getProvidedProducts());

        Pool unmappedVirtPool = pools.get(1);
        assertThat(unmappedVirtPool.getAttributeValue(Product.Attributes.VIRT_ONLY)).isEqualTo("true");
        assertThat(unmappedVirtPool.getAttributeValue(Pool.Attributes.UNMAPPED_GUESTS_ONLY)).isEqualTo("true");

        // The derived provided products of the sub should be promoted to provided products
        // on the unmappedVirtPool
        assertProvidedProducts((Set<Product>) p.getDerivedProduct().getProvidedProducts(),
            (Set<Product>) unmappedVirtPool.getProduct().getProvidedProducts());
        assertThat(unmappedVirtPool.getDerivedProduct()).isNull();
        // Test for BZ 1204311 - Refreshing pools should not change unmapped guest pools
        // Refresh is a no-op in multiorg
        // List<PoolUpdate> updates = poolRules.updatePools(s, pools);
        // assertTrue(updates.isEmpty());
    }

    @Test
    void standaloneVirtLimitSubCreateDerived() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "true")));

        Subscription s = createVirtLimitSubWithDerivedProducts("virtLimitProduct", "derivedProd", 10, 10);

        Pool p = TestUtil.copyFromSub(s)
            .setId("mockVirtLimitSubCreateDerived")
            .setUpstreamPoolId("upstream_pool_id");

        List<Pool> pools = poolRules.createAndEnrichPools(p, new LinkedList<>());

        // Should be virt_only pool for unmapped guests:
        assertThat(pools).hasSize(2);

        Pool physicalPool = pools.get(0);
        assertThat(physicalPool.getAttributes()).isEmpty();
        assertThat(physicalPool.getProduct().hasAttribute(DERIVED_ATTR)).isFalse();

        Pool unmappedVirtPool = pools.get(1);
        assert ("true".equals(unmappedVirtPool.getAttributeValue(Product.Attributes.VIRT_ONLY)));
        assert ("true".equals(unmappedVirtPool.getAttributeValue(Pool.Attributes.UNMAPPED_GUESTS_ONLY)));

        assertThat(unmappedVirtPool.getProductId()).isEqualTo("derivedProd");
        assertProvidedProductsForSub((Set<ProductData>) s.getDerivedProvidedProducts(),
            (Set<Product>) unmappedVirtPool.getProduct().getProvidedProducts());
        assertThat(unmappedVirtPool.getDerivedProduct()).isNull();
        assertThat(unmappedVirtPool.getProduct().hasAttribute(DERIVED_ATTR)).isTrue();
    }

    @Test
    void standaloneVirtLimitSubUpdate() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "true")));
        Pool p = createVirtLimitPool("virtLimitProduct", 10, 10);
        List<Pool> pools = poolRules.createAndEnrichPools(p, new LinkedList<>());

        // Should be unmapped virt_only pool:
        assertThat(pools).hasSize(2);

        Pool physicalPool = pools.get(0);
        assertThat(physicalPool.getAttributes()).isEmpty();

        p = createVirtLimitPool("virtLimitProduct", 10, 10);
        p.setQuantity(50L);

        List<PoolUpdate> updates = poolRules.updatePools(p, pools, p.getQuantity(), Map.of());
        assertThat(updates).hasSize(2);
        physicalPool = updates.get(0).getPool();
        assertThat(physicalPool.getQuantity()).isEqualTo(50L);
        assertThat(physicalPool.getAttributes()).isEmpty();
    }

    private void assertProvidedProducts(Set<Product> expectedProducts, Set<Product> providedProducts) {
        assertThat(providedProducts).hasSize(expectedProducts.size());
        for (Product expected : expectedProducts) {
            boolean found = false;
            for (Product provided : providedProducts) {
                if (provided.getId().equals(expected.getId())) {
                    found = true;
                    break;
                }
            }
            assertThat(found).isTrue();
        }
    }

    private Pool createVirtLimitPool(String productId, int quantity, int virtLimit) {
        Product product = TestUtil.createProduct(productId, productId);
        product.setAttribute(Product.Attributes.VIRT_LIMIT, Integer.toString(virtLimit));
        Pool p = TestUtil.createPool(owner, product);
        p.setUpstreamPoolId("upstreamId-" + p.getId());
        p.setQuantity((long) quantity);
        return p;
    }

    private void assertProvidedProductsForSub(Set<ProductData> expectedProducts,
        Set<Product> providedProducts) {

        assertThat(providedProducts).hasSize(expectedProducts.size());
        for (ProductData expected : expectedProducts) {
            boolean found = false;
            for (Product provided : providedProducts) {
                if (provided.getId().equals(expected.getId())) {
                    found = true;
                    break;
                }
            }
            assertThat(found).isTrue();
        }
    }

    private Subscription createVirtLimitSubWithDerivedProducts(String productId, String derivedProductId,
        long quantity, int virtLimit) {

        // Create some provided products:
        Product provided1 = TestUtil.createProduct();
        Product provided2 = TestUtil.createProduct();

        // Create some derived provided products:
        Product derivedProvided1 = TestUtil.createProduct();
        Product derivedProvided2 = TestUtil.createProduct();

        Product derivedProd = TestUtil.createProduct(derivedProductId, derivedProductId)
            // We'll look for this to make sure it makes it to correct pools:
            .setAttribute(DERIVED_ATTR, "nobodycares")
            .setProvidedProducts(Arrays.asList(derivedProvided1, derivedProvided2));

        Product product = TestUtil.createProduct(productId, productId)
            .setAttribute(Product.Attributes.VIRT_LIMIT, Integer.toString(virtLimit))
            .setDerivedProduct(derivedProd)
            .setProvidedProducts(Arrays.asList(provided1, provided2));

        this.mockProductLookup(null, product, provided1, provided2, derivedProd, derivedProvided1,
            derivedProvided2);

        return TestUtil.createSubscription(owner, product)
            .setQuantity(quantity);
    }

    private Pool createVirtOnlyPool(String productId, int quantity) {
        Product product = TestUtil.createProduct(productId, productId);
        product.setAttribute(Product.Attributes.VIRT_ONLY, "true");
        Pool p = TestUtil.createPool(owner, product);
        p.setQuantity((long) quantity);
        return p;
    }

    @Test
    void hostedVirtOnlySubCreate() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "true")));
        Pool p = createVirtOnlyPool("virtOnlyProduct", 10);

        List<Pool> pools = poolRules.createAndEnrichPools(p, new LinkedList<>());

        assertThat(pools).hasSize(1);
        assertThat(pools.get(0).getProduct().getAttributeValue(Product.Attributes.VIRT_ONLY)).isEqualTo("true");
        assertThat(pools.get(0).getQuantity()).isEqualTo(10L);
    }

    @Test
    void hostedVirtOnlySubCreateWithMultiplier() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "true")));
        Pool p = createVirtOnlyPool("virtOnlyProduct", 10);
        p.getProduct().setMultiplier(5L);

        List<Pool> pools = poolRules.createAndEnrichPools(p, new LinkedList<>());

        assertThat(pools).hasSize(1);
        assertThat(pools.get(0).getProduct().getAttributeValue(Product.Attributes.VIRT_ONLY)).isEqualTo("true");
        assertThat(pools.get(0).getQuantity()).isEqualTo(50L);
    }

    @Test
    void hostedVirtOnlySubUpdate() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "true")));
        Pool p = createVirtOnlyPool("virtOnlyProduct", 10);
        List<Pool> pools = poolRules.createAndEnrichPools(p, new LinkedList<>());
        assertThat(pools).hasSize(1);

        p = createVirtOnlyPool("virtOnlyProduct", 20);
        List<PoolUpdate> updates = poolRules.updatePools(p, pools, p.getQuantity(),
            Collections.emptyMap());
        assertThat(updates).hasSize(1);
        Pool updated = updates.get(0).getPool();
        assertThat(updated.getQuantity()).isEqualTo(20L);
    }

    @Test
    void standaloneVirtSubPoolUpdateNoChanges() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "true")));
        Pool p = createVirtLimitPool("virtLimitProduct", 10, 10);
        List<Pool> pools = poolRules.createAndEnrichPools(p, new LinkedList<>());
        assertThat(pools).hasSize(2);
        Entitlement ent = mock(Entitlement.class);
        when(ent.getQuantity()).thenReturn(1);

        // Now make a pool that would have been created for guests only after a host
        // bound to the parent pool:
        Pool consumerSpecificPool = this.clonePool(p);
        consumerSpecificPool.setAttribute(Pool.Attributes.REQUIRES_HOST, "FAKEUUID");
        consumerSpecificPool.setAttribute(Pool.Attributes.DERIVED_POOL, "true");
        consumerSpecificPool.setAttribute(Product.Attributes.VIRT_ONLY, "true");
        consumerSpecificPool.setQuantity(10L);
        consumerSpecificPool.setSourceEntitlement(ent);
        pools.add(consumerSpecificPool);

        List<PoolUpdate> updates = poolRules.updatePools(p, pools, p.getQuantity(),
            Collections.emptyMap());
        assertThat(updates).hasSize(0);
    }

    @Test
    void standaloneVirtSubPoolUpdateVirtLimitChanged() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "true")));
        Pool p = createVirtLimitPool("virtLimitProduct", 10, 10);
        List<Pool> pools = poolRules.createAndEnrichPools(p, new LinkedList<>());
        assertThat(pools).hasSize(2);
        p.setQuantity(20L);
        Entitlement ent = mock(Entitlement.class);
        when(ent.getQuantity()).thenReturn(4);

        // Now make a pool that would have been created for guests only after a host
        // bound to the parent pool:
        Pool consumerSpecificPool = this.clonePool(p);
        consumerSpecificPool.setAttribute(Pool.Attributes.REQUIRES_HOST, "FAKEUUID");
        consumerSpecificPool.setAttribute(Pool.Attributes.DERIVED_POOL, "true");
        consumerSpecificPool.setAttribute(Product.Attributes.VIRT_ONLY, "true");
        consumerSpecificPool.setQuantity(10L);
        consumerSpecificPool.setSourceEntitlement(ent);
        pools.add(consumerSpecificPool);

        p.getProduct().setAttribute(Product.Attributes.VIRT_LIMIT, "40");
        List<PoolUpdate> updates = poolRules.updatePools(p, pools, p.getQuantity(),
            TestUtil.stubChangedProducts(p.getProduct()));
        assertThat(updates).hasSize(3);
        Pool regular = updates.get(0).getPool();
        Pool unmappedSubPool = updates.get(1).getPool();
        Pool subPool = updates.get(2).getPool();
        assertThat(regular.getProduct().getAttributeValue(Product.Attributes.VIRT_LIMIT)).isEqualTo("40");
        assertThat(subPool.getQuantity()).isEqualTo(40L);
        assertThat(unmappedSubPool.getQuantity()).isEqualTo(800L);
    }

    @Test
    void dontUpdateVirtOnlyNoVirtLimit() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "false")));
        Pool p = TestUtil.createPool(owner, TestUtil.createProduct());
        p.setQuantity(10L);

        // Setup a pool with a single (different) provided product:
        Pool p1 = this.clonePool(p);
        p1.setAttribute(Product.Attributes.VIRT_ONLY, "true");
        p1.setAttribute(Pool.Attributes.DERIVED_POOL, "true");
        p1.setQuantity(10L);

        List<PoolUpdate> updates = poolRules.updatePools(p, List.of(p1), p.getQuantity(),
            Collections.emptyMap());
        assertThat(updates).hasSize(0);
    }

    @Test
    void updateVirtOnlyNoVirtLimit() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "false")));
        Pool p = TestUtil.createPool(owner, TestUtil.createProduct());
        p.setQuantity(10L);

        // Setup a pool with a single (different) provided product:
        Pool p1 = this.clonePool(p);
        p1.setAttribute(Product.Attributes.VIRT_ONLY, "true");
        p1.setAttribute(Pool.Attributes.DERIVED_POOL, "true");
        p1.setQuantity(20L);

        List<PoolUpdate> updates = poolRules.updatePools(p, List.of(p1), p.getQuantity(),
            Collections.emptyMap());
        assertThat(updates).hasSize(1);

        PoolUpdate update = updates.get(0);
        assertThat(update.getProductsChanged()).isFalse();
        assertThat(update.getDatesChanged()).isFalse();
        assertThat(update.getQuantityChanged()).isTrue();
        assertThat(update.getPool().getQuantity()).isEqualTo(Long.valueOf(10));
    }

    @Test
    void contractNumberChanged() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "true")));
        Pool p = TestUtil.createPool(owner, TestUtil.createProduct());
        p.setContractNumber("123");

        // Setup a pool with a single (different) provided product:
        Pool p1 = this.clonePool(p);
        p1.setQuantity(2000L);
        p1.setContractNumber("ABC");

        List<PoolUpdate> updates = poolRules.updatePools(p, List.of(p1), p.getQuantity(),
            Collections.emptyMap());
        assertThat(updates).hasSize(1);

        PoolUpdate update = updates.get(0);
        assertThat(update.getOrderChanged()).isTrue();
        assertThat(update.getPool().getContractNumber()).isEqualTo("123");
    }

    @Test
    void orderNumberChanged() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "true")));
        Pool p = TestUtil.createPool(owner, TestUtil.createProduct());
        p.setOrderNumber("123");

        // Setup a pool with a single (different) order number:
        Pool p1 = this.clonePool(p);
        p1.setQuantity(2000L);
        p1.setOrderNumber("ABC");

        List<PoolUpdate> updates = poolRules.updatePools(p, List.of(p1), p.getQuantity(),
            Collections.emptyMap());
        assertThat(updates).hasSize(1);

        PoolUpdate update = updates.get(0);
        assertThat(update.getOrderChanged()).isTrue();
        assertThat(update.getPool().getOrderNumber()).isEqualTo("123");
    }

    @Test
    void accountNumberChanged() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "true")));
        Pool p = TestUtil.createPool(owner, TestUtil.createProduct());
        p.setAccountNumber("123");

        // Setup a pool with a single (different) account number:
        Pool p1 = this.clonePool(p);
        p1.setQuantity(2000L);
        p1.setAccountNumber("ABC");

        List<PoolUpdate> updates = poolRules.updatePools(p, List.of(p1), p.getQuantity(),
            Collections.emptyMap());
        assertThat(updates).hasSize(1);

        PoolUpdate update = updates.get(0);
        assertThat(update.getOrderChanged()).isTrue();
        assertThat(update.getPool().getAccountNumber()).isEqualTo("123");
    }

    @Test
    void noPoolsCreatedTest() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "true")));
        Product product = TestUtil.createProduct();
        List<Pool> existingPools = new ArrayList<>();
        Pool primaryPool = TestUtil.createPool(product);
        primaryPool.setSubscriptionSubKey(PRIMARY_POOL_SUB_KEY);
        existingPools.add(primaryPool);
        Pool derivedPool = TestUtil.createPool(product);
        derivedPool.setSubscriptionSubKey(DERIVED_POOL_SUB_KEY);
        existingPools.add(derivedPool);

        List<Pool> pools = poolRules.createAndEnrichPools(primaryPool, existingPools);

        assertThat(pools).hasSize(0);
    }

    @Test
    void derivedPoolCreateCreatedTest() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "true")));
        Product product = TestUtil.createProduct();
        product.setAttribute(Product.Attributes.VIRT_LIMIT, "4");
        List<Pool> existingPools = new ArrayList<>();
        Pool primaryPool = TestUtil.createPool(product)
            .setSubscriptionSubKey(PRIMARY_POOL_SUB_KEY)
            .setUpstreamPoolId("upstream_pool_id");
        existingPools.add(primaryPool);

        List<Pool> pools = poolRules.createAndEnrichPools(primaryPool, existingPools);

        assertThat(pools).hasSize(1);
        assertThat(pools.get(0).getSubscriptionSubKey()).isEqualTo(DERIVED_POOL_SUB_KEY);
    }

    @Test
    void cantCreatePrimaryPoolFromDerivedPoolTest() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "true")));
        Product product = TestUtil.createProduct();
        List<Pool> existingPools = new ArrayList<>();
        Pool primaryPool = TestUtil.createPool(product);
        primaryPool.setSubscriptionSubKey(DERIVED_POOL_SUB_KEY);
        existingPools.add(primaryPool);

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> poolRules.createAndEnrichPools(primaryPool, existingPools));
    }

    @Test
    void updatePoolDetectsDirtyPoolProducts() {
        PoolRules poolRules = createRules(new DevConfig(Map.of(ConfigProperties.STANDALONE, "true")));

        Owner owner = TestUtil.createOwner();
        Product prod = TestUtil.createProduct();

        Pool pool = TestUtil.createPool(owner, prod)
            .setDirtyProduct(true);

        List<PoolUpdate> updates = poolRules.updatePools(pool, List.of(pool), pool.getQuantity(), Map.of());

        assertThat(updates)
            .singleElement()
            .returns(true, PoolUpdate::getProductsChanged);

        // We're expecting that it cleared the dirty flag once inspecting it
        assertThat(pool.hasDirtyProduct()).isFalse();
    }

    private PoolRules createRules(Configuration config) {
        return new PoolRules(config, entitlementCurator, poolConverter);
    }

    /**
     * Creates a copy of the input pool
     *
     * @param pool
     *     the pool to clone
     *
     * @return a deep copy of the input pool
     */
    private Pool clonePool(Pool pool) {
        Pool copy = new Pool()
            .setOwner(pool.getOwner())
            .setQuantity(pool.getQuantity())
            .setStartDate(pool.getStartDate())
            .setEndDate(pool.getEndDate())
            .setContractNumber(pool.getContractNumber())
            .setAccountNumber(pool.getAccountNumber())
            .setOrderNumber(pool.getOrderNumber());

        Product srcProduct = pool.getProduct();
        if (srcProduct != null) {
            copy.setProduct(srcProduct.clone());
        }

        SourceSubscription srcSourceSub = pool.getSourceSubscription();
        if (srcSourceSub != null) {
            SourceSubscription destSourceSub = new SourceSubscription()
                .setSubscriptionId(srcSourceSub.getSubscriptionId())
                .setSubscriptionSubKey(srcSourceSub.getSubscriptionSubKey());

            copy.setSourceSubscription(destSourceSub);
        }

        return copy;
    }

}
