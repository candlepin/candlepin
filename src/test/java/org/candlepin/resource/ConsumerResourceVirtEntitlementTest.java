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
package org.candlepin.resource;

import static org.assertj.core.api.Assertions.assertThat;

import org.candlepin.config.ConfigProperties;
import org.candlepin.config.DevConfig;
import org.candlepin.controller.ContentAccessMode;
import org.candlepin.controller.PoolManager;
import org.candlepin.controller.PoolService;
import org.candlepin.controller.RefresherFactory;
import org.candlepin.dto.manifest.v1.OwnerDTO;
import org.candlepin.dto.manifest.v1.ProductDTO;
import org.candlepin.dto.manifest.v1.SubscriptionDTO;
import org.candlepin.model.Consumer;
import org.candlepin.model.ConsumerType;
import org.candlepin.model.Owner;
import org.candlepin.model.Pool;
import org.candlepin.model.Product;
import org.candlepin.policy.js.entitlement.Enforcer;
import org.candlepin.policy.js.entitlement.EntitlementRules;
import org.candlepin.service.SubscriptionServiceAdapter;
import org.candlepin.service.impl.ImportSubscriptionServiceAdapter;
import org.candlepin.test.DatabaseTestFixture;
import org.candlepin.test.TestUtil;
import org.candlepin.util.Util;

import com.google.inject.AbstractModule;
import com.google.inject.Module;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;


class ConsumerResourceVirtEntitlementTest extends DatabaseTestFixture {

    private ConsumerResource consumerResource;
    private PoolManager poolManager;
    private PoolService poolService;
    private RefresherFactory refresherFactory;
    private SubscriptionServiceAdapter subAdapter;

    private ConsumerType manifestType;
    private ConsumerType systemType;
    private Consumer manifestConsumer;
    private Consumer systemConsumer;
    private Product productLimit;
    private Product productUnlimit;
    private List<Pool> limitPools;
    private List<Pool> unlimitPools;

    private Owner owner;

    @Override
    protected Module getGuiceOverrideModule() {
        return new ConsumerResourceVirtEntitlementModule(this.config);
    }

    @BeforeEach
    @Override
    public void init() throws Exception {
        super.init(false);

        poolService = injector.getInstance(PoolService.class);
        consumerResource = injector.getInstance(ConsumerResource.class);
        poolManager = injector.getInstance(PoolManager.class);
        refresherFactory = injector.getInstance(RefresherFactory.class);
        subAdapter = injector.getInstance(SubscriptionServiceAdapter.class);

        List<SubscriptionDTO> subscriptions = new ArrayList<>();
        subAdapter = new ImportSubscriptionServiceAdapter(subscriptions);

        manifestType = consumerTypeCurator.create(
            new ConsumerType(ConsumerType.ConsumerTypeEnum.CANDLEPIN));
        systemType = consumerTypeCurator.create(
            new ConsumerType(ConsumerType.ConsumerTypeEnum.SYSTEM));

        this.owner = this.ownerCurator.create(new Owner()
            .setKey("test-owner")
            .setDisplayName("test-owner")
            .setContentAccessMode(ContentAccessMode.ENTITLEMENT.toDatabaseValue()));

        manifestConsumer = TestUtil.createConsumer(manifestType, owner);
        consumerCurator.create(manifestConsumer);

        systemConsumer = TestUtil.createConsumer(systemType, owner);
        consumerCurator.create(systemConsumer);

        // create a physical pool with numeric virt_limit
        productLimit = TestUtil.createProduct();
        productLimit.setAttribute(Product.Attributes.VIRT_LIMIT, "10");
        productLimit.setAttribute(Pool.Attributes.MULTI_ENTITLEMENT, "yes");
        productLimit = this.createProduct(productLimit);

        SubscriptionDTO limitSub = new SubscriptionDTO();
        limitSub.setId(Util.generateDbUUID());
        limitSub.setOwner(this.modelTranslator.translate(owner, OwnerDTO.class));
        limitSub.setProduct(this.modelTranslator.translate(productLimit, ProductDTO.class));
        limitSub.setQuantity(10L);
        limitSub.setStartDate(TestUtil.createDate(2010, 1, 1));
        limitSub.setEndDate(TestUtil.createDateOffset(1, 0, 0));
        limitSub.setLastModified(TestUtil.createDate(2000, 1, 1));
        subscriptions.add(limitSub);

        limitPools = poolManager.createAndEnrichPools(limitSub);

        // create a physical pool with unlimited virt_limit
        productUnlimit = TestUtil.createProduct();
        productUnlimit.setAttribute(Product.Attributes.VIRT_LIMIT, "unlimited");
        productUnlimit.setAttribute(Pool.Attributes.MULTI_ENTITLEMENT, "yes");
        productUnlimit = this.createProduct(productUnlimit);

        SubscriptionDTO unlimitSub = new SubscriptionDTO();
        unlimitSub.setId(Util.generateDbUUID());
        unlimitSub.setOwner(this.modelTranslator.translate(owner, OwnerDTO.class));
        unlimitSub.setProduct(this.modelTranslator.translate(productUnlimit, ProductDTO.class));
        unlimitSub.setQuantity(10L);
        unlimitSub.setStartDate(TestUtil.createDate(2010, 1, 1));
        unlimitSub.setEndDate(TestUtil.createDateOffset(1, 0, 0));
        unlimitSub.setLastModified(TestUtil.createDate(2000, 1, 1));
        subscriptions.add(unlimitSub);

        unlimitPools = poolManager.createAndEnrichPools(unlimitSub);
    }

    /**
     * Checking behavior when the physical pool has a numeric virt_limit
     */
    @Test
    void limitedPool() {
        List<Pool> subscribedTo = new ArrayList<>();
        Consumer guestConsumer = TestUtil.createConsumer(systemType, owner);
        guestConsumer.setFact("virt.is_guest", "true");

        consumerCurator.create(guestConsumer);
        Pool parentPool = null;

        assertThat(limitPools).isNotNull();

        assertThat(limitPools).hasSize(2);
        for (Pool p : limitPools) {
            // bonus pools have the attribute pool_derived
            if (null != p.getAttributeValue(Pool.Attributes.DERIVED_POOL)) {
                // consume 2 times so one can get revoked later.
                consumerResource.bind(guestConsumer.getUuid(), p.getId(), null,
                    10, null, null, false, null, null);
                consumerResource.bind(guestConsumer.getUuid(), p.getId(), null,
                    10, null, null, false, null, null);
                p = this.poolService.get(p.getId());
                // ensure the correct # consumed from the bonus pool
                assertThat(p.getConsumed()).isEqualTo(20L);
                assertThat(p.getQuantity()).isEqualTo(100L);
                // keep this list so we don't need to search again
                subscribedTo.add(p);
            }
            else {
                parentPool = p;
            }
        }
        // manifest consume from the physical pool and then check bonus pool quantities
        consumerResource.bind(manifestConsumer.getUuid(), parentPool.getId(), null, 7, null,
            null, false, null, null);
        for (Pool p : subscribedTo) {
            p = this.poolService.get(p.getId());
            assertThat(p.getConsumed()).isEqualTo(20L);
            assertThat(p.getQuantity()).isEqualTo(30L);
        }
        // manifest consume from the physical pool and then check bonus pool quantities.
        // Should result in a revocation of one of the 10 count entitlements.
        consumerResource.bind(manifestConsumer.getUuid(), parentPool.getId(), null, 2, null,
            null, false, null, null);
        for (Pool p : subscribedTo) {
            p = this.poolService.get(p.getId());
            assertThat(p.getConsumed()).isEqualTo(10L);
            assertThat(p.getQuantity()).isEqualTo(10L);
        }
        // system consume from the physical pool and then check bonus pool quantities.
        // Should result in no change in the entitlements for the guest.
        consumerResource.bind(systemConsumer.getUuid(), parentPool.getId(), null, 1, null,
            null, false, null, null);
        for (Pool p : subscribedTo) {
            p = this.poolService.get(p.getId());
            assertThat(p.getConsumed()).isEqualTo(10L);
            assertThat(p.getQuantity()).isEqualTo(10L);
        }
    }

    @Test
    void unlimitedPool() {
        List<Pool> subscribedTo = new ArrayList<>();
        Consumer guestConsumer = TestUtil.createConsumer(systemType, owner);
        guestConsumer.setFact("virt.is_guest", "true");

        consumerCurator.create(guestConsumer);
        Pool parentPool = null;

        assertThat(unlimitPools).isNotNull();

        assertThat(unlimitPools).hasSize(2);
        for (Pool p : unlimitPools) {
            // bonus pools have the attribute pool_derived
            if (null != p.getAttributeValue(Pool.Attributes.DERIVED_POOL)) {
                // consume 2 times so they can get revoked separately.
                consumerResource.bind(guestConsumer.getUuid(), p.getId(), null,
                    10, null, null, false, null, null);
                consumerResource.bind(guestConsumer.getUuid(), p.getId(), null,
                    10, null, null, false, null, null);
                p = this.poolService.get(p.getId());
                assertThat(p.getConsumed()).isEqualTo(20L);
                assertThat(p.getQuantity()).isEqualTo(-1L);

                this.refresherFactory.getRefresher(this.subAdapter)
                    .add(owner)
                    .run();

                // double check after pools refresh
                assertThat(p.getConsumed()).isEqualTo(20L);
                assertThat(p.getQuantity()).isEqualTo(-1L);
                subscribedTo.add(p);
            }
            else {
                parentPool = p;
            }
        }
        // Incomplete consumption of physical pool leaves unlimited pool unchanged.
        consumerResource.bind(manifestConsumer.getUuid(), parentPool.getId(), null, 7, null,
            null, false, null, null);
        for (Pool p : subscribedTo) {
            assertThat(p.getConsumed()).isEqualTo(20);
            assertThat(p.getQuantity()).isEqualTo(-1L);
        }
        // Full consumption of physical pool causes revocation of bonus pool entitlements
        // and quantity change to 0
        consumerResource.bind(manifestConsumer.getUuid(), parentPool.getId(), null, 3, null,
            null, false, null, null);
        for (Pool p : subscribedTo) {
            p = this.poolService.get(p.getId());
            assertThat(p.getConsumed()).isZero();
            assertThat(p.getQuantity()).isZero();
        }
    }

    private static class ConsumerResourceVirtEntitlementModule extends AbstractModule {
        private final DevConfig config;

        ConsumerResourceVirtEntitlementModule(DevConfig config) {
            this.config = config;
        }

        @Override
        protected void configure() {
            this.config.setProperty(ConfigProperties.STANDALONE, "false");
            this.config.setProperty(ConfigProperties.CONSUMER_FACTS_MATCHER, "^virt.*");
            this.config.setProperty(ConfigProperties.CONSUMER_SYSTEM_NAME_PATTERN,
                "[\\#\\?\\'\\`\\!@{}()\\[\\]\\?&\\w-\\.]+");
            this.config.setProperty(ConfigProperties.CONSUMER_PERSON_NAME_PATTERN,
                "[\\#\\?\\'\\`\\!@{}()\\[\\]\\?&\\w-\\.]+");
            bind(Enforcer.class).to(EntitlementRules.class);
        }
    }
}
