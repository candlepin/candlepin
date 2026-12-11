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
package org.candlepin.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.candlepin.auth.Principal;
import org.candlepin.auth.UserPrincipal;
import org.candlepin.auth.permissions.Permission;
import org.candlepin.auth.permissions.UsernameConsumersPermission;
import org.candlepin.dto.api.server.v1.ConsumptionTypeCountsDTO;
import org.candlepin.dto.api.server.v1.OwnerInfo;
import org.candlepin.policy.js.compliance.ComplianceStatus;
import org.candlepin.test.DatabaseTestFixture;
import org.candlepin.test.TestUtil;
import org.candlepin.util.Util;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;


/**
 * OwnerInfoCuratorTest
 */
class OwnerInfoCuratorTest extends DatabaseTestFixture {

    private Owner owner;
    private Pool pool1;

    @BeforeEach
    void setUp() {
        owner = this.createOwner();

        Product product1 = this.createProduct();

        pool1 = createPool(owner, product1, 1L, Util.yesterday(), Util.tomorrow());
        poolCurator.create(pool1);

        Product product2 = this.createProduct();

        ConsumerType consumerType = new ConsumerType("system");
        consumerTypeCurator.create(consumerType);

        consumerType = new ConsumerType("domain");
        consumerTypeCurator.create(consumerType);

        consumerType = new ConsumerType("uebercert");
        consumerTypeCurator.create(consumerType);
    }

    @Test
    void ownerInfoNoConsumers() {
        OwnerInfo info = ownerInfoCurator.getByOwner(owner);

        Map<String, Integer> expectedConsumers = new HashMap<String, Integer>() {
            {
                put("system", 0);
                put("domain", 0);
                put("uebercert", 0);
            }
        };
        Map<String, Integer> expectedEntitlementsConsumed = new HashMap<String, Integer>() {
            {
                put("system", 0);
                put("domain", 0);
                put("uebercert", 0);
            }
        };

        assertThat(info.getConsumerCounts()).containsExactlyInAnyOrderEntriesOf(expectedConsumers);
        assertThat(info.getEntitlementsConsumedByType()).containsExactlyInAnyOrderEntriesOf(expectedEntitlementsConsumed);
    }

    @Test
    void ownerInfoOneSystemNoEntitlements() {
        ConsumerType type = consumerTypeCurator.getByLabel("system");
        Consumer consumer = new Consumer()
            .setName("test-consumer")
            .setUsername("test-user")
            .setOwner(owner)
            .setType(type);
        consumerCurator.create(consumer);

        OwnerInfo info = ownerInfoCurator.getByOwner(owner);

        Map<String, Integer> expectedConsumers = new HashMap<String, Integer>() {
            {
                put("system", 1);
                put("domain", 0);
                put("uebercert", 0);
            }
        };
        Map<String, Integer> expectedEntitlementsConsumed = new HashMap<String, Integer>() {
            {
                put("system", 0);
                put("domain", 0);
                put("uebercert", 0);
            }
        };

        assertThat(info.getConsumerCounts()).containsExactlyInAnyOrderEntriesOf(expectedConsumers);
        assertThat(info.getEntitlementsConsumedByType()).containsExactlyInAnyOrderEntriesOf(expectedEntitlementsConsumed);
    }

    @Test
    void ownerInfoOneSystemEntitlement() {
        ConsumerType type = consumerTypeCurator.getByLabel("system");
        Consumer consumer = new Consumer()
            .setName("test-consumer")
            .setUsername("test-user")
            .setOwner(owner)
            .setType(type);
        consumerCurator.create(consumer);

        EntitlementCertificate cert = createEntitlementCertificate("fake", "fake");
        Entitlement entitlement = createEntitlement(owner, consumer, pool1, cert);
        entitlement.setQuantity(1);
        entitlementCurator.create(entitlement);

        OwnerInfo info = ownerInfoCurator.getByOwner(owner);

        Map<String, Integer> expectedConsumers = new HashMap<String, Integer>() {
            {
                put("system", 1);
                put("domain", 0);
                put("uebercert", 0);
            }
        };
        Map<String, Integer> expectedEntitlementsConsumed = new HashMap<String, Integer>() {
            {
                put("system", 1);
                put("domain", 0);
                put("uebercert", 0);
            }
        };

        assertThat(info.getConsumerCounts()).containsExactlyInAnyOrderEntriesOf(expectedConsumers);
        assertThat(info.getEntitlementsConsumedByType()).containsExactlyInAnyOrderEntriesOf(expectedEntitlementsConsumed);
    }

    @Test
    void ownerInfoOneSystemEntitlementWithQuantityOfTwo() {
        ConsumerType type = consumerTypeCurator.getByLabel("system");
        Consumer consumer = new Consumer()
            .setName("test-consumer")
            .setUsername("test-user")
            .setOwner(owner)
            .setType(type);
        consumerCurator.create(consumer);

        EntitlementCertificate cert = createEntitlementCertificate("fake", "fake");
        Entitlement entitlement = createEntitlement(owner, consumer, pool1, cert);
        entitlement.setQuantity(2);
        entitlementCurator.create(entitlement);

        OwnerInfo info = ownerInfoCurator.getByOwner(owner);

        Map<String, Integer> expectedConsumers = new HashMap<String, Integer>() {
            {
                put("system", 1);
                put("domain", 0);
                put("uebercert", 0);
            }
        };
        Map<String, Integer> expectedEntitlementsConsumed = new HashMap<String, Integer>() {
            {
                put("system", 2);
                put("domain", 0);
                put("uebercert", 0);
            }
        };

        assertThat(info.getConsumerCounts()).containsExactlyInAnyOrderEntriesOf(expectedConsumers);
        assertThat(info.getEntitlementsConsumedByType()).containsExactlyInAnyOrderEntriesOf(expectedEntitlementsConsumed);
    }

    @Test
    void ownerInfoOneOfEachEntitlement() {
        ConsumerType type = consumerTypeCurator.getByLabel("system");
        Consumer consumer = new Consumer()
            .setName("test-consumer")
            .setUsername("test-user")
            .setOwner(owner)
            .setType(type);
        consumerCurator.create(consumer);
        EntitlementCertificate cert = createEntitlementCertificate("fake", "fake");
        Entitlement entitlement = createEntitlement(owner, consumer, pool1, cert);
        entitlement.setQuantity(1);
        entitlementCurator.create(entitlement);

        type = consumerTypeCurator.getByLabel("domain");
        consumer = new Consumer()
            .setName("test-consumer")
            .setUsername("test-user")
            .setOwner(owner)
            .setType(type);
        consumerCurator.create(consumer);

        cert = createEntitlementCertificate("fake", "fake");
        entitlement = createEntitlement(owner, consumer, pool1, cert);
        entitlement.setQuantity(1);
        entitlementCurator.create(entitlement);

        OwnerInfo info = ownerInfoCurator.getByOwner(owner);

        Map<String, Integer> expectedConsumers = new HashMap<String, Integer>() {
            {
                put("system", 1);
                put("domain", 1);
                put("uebercert", 0);
            }
        };
        Map<String, Integer> expectedEntitlementsConsumed = new HashMap<String, Integer>() {
            {
                put("system", 1);
                put("domain", 1);
                put("uebercert", 0);
            }
        };

        assertThat(info.getConsumerCounts()).containsExactlyInAnyOrderEntriesOf(expectedConsumers);
        assertThat(info.getEntitlementsConsumedByType()).containsExactlyInAnyOrderEntriesOf(expectedEntitlementsConsumed);
    }

    @Test
    void ownerPoolEntitlementCountPoolOnly() {
        ConsumerType type = consumerTypeCurator.getByLabel("domain");
        pool1.setAttribute(Pool.Attributes.REQUIRES_CONSUMER_TYPE, type.getLabel());
        owner.addPool(pool1);
        this.poolCurator.merge(pool1);

        OwnerInfo info = ownerInfoCurator.getByOwner(owner);

        Map<String, Integer> expectedPoolCount = new HashMap<String, Integer>() {
            {
                put("system", 0);
                put("domain", 1);
                put("uebercert", 0);
            }
        };

        assertThat(info.getConsumerTypeCountByPool()).containsExactlyInAnyOrderEntriesOf(expectedPoolCount);

    }

    @Test
    void ownerPoolEntitlementCountProductOnly() {
        ConsumerType type = consumerTypeCurator.getByLabel("system");
        Product prod = new Product("sysProd", "sysProd")
            .setAttribute(Pool.Attributes.ENABLED_CONSUMER_TYPES, type.getLabel());
        this.createProduct(prod);
        pool1.setProduct(prod);

        owner.addPool(pool1);

        OwnerInfo info = ownerInfoCurator.getByOwner(owner);

        Map<String, Integer> expectedPoolCount = new HashMap<String, Integer>() {
            {
                put("system", 1);
                put("domain", 0);
                put("uebercert", 0);
            }
        };

        assertThat(info.getConsumerTypeCountByPool()).containsExactlyInAnyOrderEntriesOf(expectedPoolCount);
    }

    @Test
    void ownerPoolEntitlementPoolOverridesProduct() {
        ConsumerType type = consumerTypeCurator.getByLabel("domain");
        ConsumerType type2 = consumerTypeCurator.getByLabel("system");
        pool1.setAttribute(Pool.Attributes.REQUIRES_CONSUMER_TYPE, type.getLabel());
        Product prod = new Product("sysProd", "sysProd")
            .setAttribute(Pool.Attributes.ENABLED_CONSUMER_TYPES, type2.getLabel());
        this.createProduct(prod);
        pool1.setProduct(prod);
        owner.addPool(pool1);
        this.poolCurator.merge(pool1);

        OwnerInfo info = ownerInfoCurator.getByOwner(owner);

        Map<String, Integer> expectedPoolCount = new HashMap<String, Integer>() {
            {
                put("system", 0);
                put("domain", 1);
                put("uebercert", 0);
            }
        };

        assertThat(info.getConsumerTypeCountByPool()).containsExactlyInAnyOrderEntriesOf(expectedPoolCount);
    }

    @Test
    void consumerTypeCountByPoolExcludesFuturePools() {
        ConsumerType type = consumerTypeCurator.getByLabel("system");
        pool1.setAttribute(Pool.Attributes.REQUIRES_CONSUMER_TYPE, type.getLabel());
        pool1.setStartDate(Util.tomorrow());
        owner.addPool(pool1);
        this.poolCurator.merge(pool1);

        OwnerInfo info = ownerInfoCurator.getByOwner(owner);

        Map<String, Integer> expectedPoolCount = new HashMap<String, Integer>() {
            {
                put("system", 0);
                put("domain", 0);
                put("uebercert", 0);
            }
        };

        assertThat(info.getConsumerTypeCountByPool()).containsExactlyInAnyOrderEntriesOf(expectedPoolCount);
    }

    @Test
    void consumerTypeCountByPoolExcludesExpiredPools() {
        ConsumerType type = consumerTypeCurator.getByLabel("system");
        pool1.setAttribute(Pool.Attributes.REQUIRES_CONSUMER_TYPE, type.getLabel());
        pool1.setEndDate(Util.yesterday());
        owner.addPool(pool1);
        this.poolCurator.merge(pool1);

        OwnerInfo info = ownerInfoCurator.getByOwner(owner);

        Map<String, Integer> expectedPoolCount = new HashMap<String, Integer>() {
            {
                put("system", 0);
                put("domain", 0);
                put("uebercert", 0);
            }
        };

        assertThat(info.getConsumerTypeCountByPool()).containsExactlyInAnyOrderEntriesOf(expectedPoolCount);

    }

    @Test
    void consumerTypeCountByPoolPutsDefaultsIntoSystem() {
        owner.addPool(pool1);

        OwnerInfo info = ownerInfoCurator.getByOwner(owner);

        Map<String, Integer> expectedPoolCount = new HashMap<String, Integer>() {
            {
                put("system", 1);
                put("domain", 0);
                put("uebercert", 0);
            }
        };

        assertThat(info.getConsumerTypeCountByPool()).containsExactlyInAnyOrderEntriesOf(expectedPoolCount);
    }

    @Test
    void ownerPoolEnabledCountPoolOnly() {
        ConsumerType type = consumerTypeCurator.getByLabel("domain");
        pool1.setAttribute(Pool.Attributes.ENABLED_CONSUMER_TYPES, type.getLabel());
        owner.addPool(pool1);
        this.poolCurator.merge(pool1);

        OwnerInfo info = ownerInfoCurator.getByOwner(owner);

        Map<String, Integer> expectedPoolCount = new HashMap<String, Integer>() {
            {
                put("domain", 1);
            }
        };

        assertThat(info.getEnabledConsumerTypeCountByPool()).containsExactlyInAnyOrderEntriesOf(expectedPoolCount);
    }

    @Test
    void ownerPoolEnabledCountProductOnly() {
        ConsumerType type = consumerTypeCurator.getByLabel("system");
        Product prod = new Product("sysProd", "sysProd")
            .setAttribute(Pool.Attributes.ENABLED_CONSUMER_TYPES, type.getLabel());
        this.createProduct(prod);
        pool1.setProduct(prod);
        owner.addPool(pool1);
        this.poolCurator.merge(pool1);

        OwnerInfo info = ownerInfoCurator.getByOwner(owner);

        Map<String, Integer> expectedPoolCount = new HashMap<String, Integer>() {
            {
                put("system", 1);
            }
        };

        assertThat(info.getEnabledConsumerTypeCountByPool()).containsExactlyInAnyOrderEntriesOf(expectedPoolCount);
    }

    @Test
    void ownerPoolEnabledPoolOverridesProduct() {
        ConsumerType type = consumerTypeCurator.getByLabel("domain");
        ConsumerType type2 = consumerTypeCurator.getByLabel("system");
        pool1.setAttribute(Pool.Attributes.ENABLED_CONSUMER_TYPES, type.getLabel());
        Product prod = new Product("sysProd", "sysProd")
            .setAttribute(Pool.Attributes.ENABLED_CONSUMER_TYPES, type2.getLabel());
        this.createProduct(prod);
        pool1.setProduct(prod);

        owner.addPool(pool1);
        this.poolCurator.merge(pool1);

        OwnerInfo info = ownerInfoCurator.getByOwner(owner);

        Map<String, Integer> expectedPoolCount = new HashMap<String, Integer>() {
            {
                put("domain", 1);
            }
        };

        assertThat(info.getEnabledConsumerTypeCountByPool()).containsExactlyInAnyOrderEntriesOf(expectedPoolCount);
    }

    @Test
    void enabledConsumerTypeCountByPoolExcludesFuturePools() {
        ConsumerType type = consumerTypeCurator.getByLabel("system");
        pool1.setAttribute(Pool.Attributes.ENABLED_CONSUMER_TYPES, type.getLabel());
        pool1.setStartDate(Util.tomorrow());
        owner.addPool(pool1);

        OwnerInfo info = ownerInfoCurator.getByOwner(owner);

        Map<String, Integer> expectedPoolCount = new HashMap<>();

        assertThat(info.getEnabledConsumerTypeCountByPool()).containsExactlyInAnyOrderEntriesOf(expectedPoolCount);
    }

    @Test
    void enabledConsumerTypeCountByPoolExcludesExpiredPools() {
        ConsumerType type = consumerTypeCurator.getByLabel("system");
        pool1.setAttribute(Pool.Attributes.ENABLED_CONSUMER_TYPES, type.getLabel());
        pool1.setEndDate(Util.yesterday());
        owner.addPool(pool1);

        OwnerInfo info = ownerInfoCurator.getByOwner(owner);

        Map<String, Integer> expectedPoolCount = new HashMap<>();

        assertThat(info.getEnabledConsumerTypeCountByPool()).containsExactlyInAnyOrderEntriesOf(expectedPoolCount);
    }

    @Test
    void ownerPoolMultiEnabledCount() {
        ConsumerType type1 = consumerTypeCurator.getByLabel("domain");
        ConsumerType type2 = consumerTypeCurator.getByLabel("system");
        pool1.setAttribute(Pool.Attributes.ENABLED_CONSUMER_TYPES, type1.getLabel() + "," + type2.getLabel());
        owner.addPool(pool1);
        this.poolCurator.merge(pool1);

        OwnerInfo info = ownerInfoCurator.getByOwner(owner);

        Map<String, Integer> expectedPoolCount = new HashMap<String, Integer>() {
            {
                put("domain", 1);
                put("system", 1);
            }
        };

        assertThat(info.getEnabledConsumerTypeCountByPool()).containsExactlyInAnyOrderEntriesOf(expectedPoolCount);
    }

    @Test
    void ownerPoolEnabledZeroCount() {
        pool1.setAttribute(Pool.Attributes.ENABLED_CONSUMER_TYPES, "non-type");
        owner.addPool(pool1);

        OwnerInfo info = ownerInfoCurator.getByOwner(owner);

        Map<String, Integer> expectedPoolCount = new HashMap<>();

        assertThat(info.getEnabledConsumerTypeCountByPool()).containsExactlyInAnyOrderEntriesOf(expectedPoolCount);
    }



    @Test
    void ownerInfoEntitlementsConsumedByFamilyPutsFamilylessInNone() {
        owner.addPool(pool1);

        ConsumerType type = consumerTypeCurator.getByLabel("system");
        Consumer consumer = new Consumer()
            .setName("test-consumer")
            .setUsername("test-user")
            .setOwner(owner)
            .setType(type);
        consumerCurator.create(consumer);

        EntitlementCertificate cert = createEntitlementCertificate("fake", "fake");
        Entitlement entitlement = createEntitlement(owner, consumer, pool1, cert);
        entitlement.setQuantity(1);
        entitlementCurator.create(entitlement);
        pool1.getEntitlements().add(entitlement);

        OwnerInfo info = ownerInfoCurator.getByOwner(owner);

        Map<String, ConsumptionTypeCountsDTO> expected = new HashMap<>();
        expected.put("none", new ConsumptionTypeCountsDTO().physical(1).guest(0));

        assertThat(info.getEntitlementsConsumedByFamily()).isEqualTo(expected);
    }

    @Test
    void ownerInfoEntitlementsConsumedByFamilyPoolOverridesProduct() {
        owner.addPool(pool1);

        pool1.setAttribute(Pool.Attributes.PRODUCT_FAMILY, "test family");
        Product product = new Product("testProd", "testProd")
            .setAttribute(Pool.Attributes.PRODUCT_FAMILY, "bad test family");
        this.createProduct(product);
        pool1.setProduct(product);

        ConsumerType type = consumerTypeCurator.getByLabel("system");
        Consumer consumer = new Consumer()
            .setName("test-consumer")
            .setUsername("test-user")
            .setOwner(owner)
            .setType(type);
        consumerCurator.create(consumer);

        EntitlementCertificate cert = createEntitlementCertificate("fake", "fake");
        Entitlement entitlement = createEntitlement(owner, consumer, pool1, cert);
        entitlement.setQuantity(1);
        entitlementCurator.create(entitlement);
        pool1.getEntitlements().add(entitlement);

        OwnerInfo info = ownerInfoCurator.getByOwner(owner);

        Map<String, ConsumptionTypeCountsDTO> expected = new HashMap<>();
        expected.put("test family", new ConsumptionTypeCountsDTO().physical(1).guest(0));

        assertThat(info.getEntitlementsConsumedByFamily()).isEqualTo(expected);
    }

    @Test
    void ownerInfoEntitlementsConsumedByFamilySortsByFamily() {
        owner.addPool(pool1);

        Product product = TestUtil.createProduct()
            .setAttribute(Pool.Attributes.PRODUCT_FAMILY, "test family");
        this.createProduct(product);
        pool1.setProduct(product);

        ConsumerType type = consumerTypeCurator.getByLabel("system");
        Consumer consumer = new Consumer()
            .setName("test-consumer")
            .setUsername("test-user")
            .setOwner(owner)
            .setType(type);
        consumerCurator.create(consumer);

        EntitlementCertificate cert = createEntitlementCertificate("fake", "fake");
        Entitlement entitlement = createEntitlement(owner, consumer, pool1, cert);
        entitlement.setQuantity(1);
        entitlementCurator.create(entitlement);
        pool1.getEntitlements().add(entitlement);

        OwnerInfo info = ownerInfoCurator.getByOwner(owner);

        Map<String, ConsumptionTypeCountsDTO> expected = new HashMap<>();
        expected.put("test family", new ConsumptionTypeCountsDTO().physical(1).guest(0));

        assertThat(info.getEntitlementsConsumedByFamily()).isEqualTo(expected);
    }

    @Test
    void ownerInfoEntitlementsConsumedByFamilySeperatesVirtAndPhysical() {
        // other tests look at physical, so just do virtual
        owner.addPool(pool1);

        Product product = TestUtil.createProduct()
            .setAttribute(Pool.Attributes.VIRT_ONLY, "true");
        this.createProduct(product);
        pool1.setProduct(product);

        ConsumerType type = consumerTypeCurator.getByLabel("system");
        Consumer consumer = new Consumer()
            .setName("test-consumer")
            .setUsername("test-user")
            .setOwner(owner)
            .setType(type);
        consumerCurator.create(consumer);

        EntitlementCertificate cert = createEntitlementCertificate("fake", "fake");
        Entitlement entitlement = createEntitlement(owner, consumer, pool1, cert);
        entitlement.setQuantity(1);
        entitlementCurator.create(entitlement);
        pool1.getEntitlements().add(entitlement);

        OwnerInfo info = ownerInfoCurator.getByOwner(owner);

        Map<String, ConsumptionTypeCountsDTO> expected = new HashMap<>();
        expected.put("none", new ConsumptionTypeCountsDTO().physical(0).guest(1));

        assertThat(info.getEntitlementsConsumedByFamily()).isEqualTo(expected);

    }

    @Test
    void ownerInfoEntitlementsConsumedByFamilySeperatesVirtExplicitFamily() {
        owner.addPool(pool1);

        Product product = TestUtil.createProduct()
            .setAttribute(Pool.Attributes.PRODUCT_FAMILY, "test family")
            .setAttribute(Pool.Attributes.VIRT_ONLY, "true");
        this.createProduct(product);
        pool1.setProduct(product);

        ConsumerType type = consumerTypeCurator.getByLabel("system");
        Consumer consumer = new Consumer()
            .setName("test-consumer")
            .setUsername("test-user")
            .setOwner(owner)
            .setType(type);
        consumerCurator.create(consumer);

        EntitlementCertificate cert = createEntitlementCertificate("fake", "fake");
        Entitlement entitlement = createEntitlement(owner, consumer, pool1, cert);
        entitlement.setQuantity(1);
        entitlementCurator.create(entitlement);
        pool1.getEntitlements().add(entitlement);

        OwnerInfo info = ownerInfoCurator.getByOwner(owner);

        Map<String, ConsumptionTypeCountsDTO> expected = new HashMap<>();
        expected.put("test family", new ConsumptionTypeCountsDTO().physical(0).guest(1));

        assertThat(info.getEntitlementsConsumedByFamily()).isEqualTo(expected);
    }

    @Test
    void consumerGuestCount() {
        ConsumerType type = consumerTypeCurator.getByLabel("system");
        Consumer guest1 = new Consumer()
            .setName("test-consumer")
            .setUsername("test-user")
            .setOwner(owner)
            .setType(type)
            .setFact(Consumer.Facts.VIRT_IS_GUEST, "true");
        consumerCurator.create(guest1);

        Consumer guest2 = new Consumer()
            .setName("test-consumer")
            .setUsername("test-user")
            .setOwner(owner)
            .setType(type)
            .setFact(Consumer.Facts.VIRT_IS_GUEST, "true");
        consumerCurator.create(guest2);

        Consumer physical1 = new Consumer()
            .setName("test-consumer")
            .setUsername("test-user")
            .setOwner(owner)
            .setType(type)
            .setFact(Consumer.Facts.VIRT_IS_GUEST, "false");
        consumerCurator.create(physical1);

        // Second physical machine with no is_guest fact set.
        Consumer physical2 = new Consumer()
            .setName("test-consumer2")
            .setUsername("test-user")
            .setOwner(owner)
            .setType(type);
        consumerCurator.create(physical2);

        OwnerInfo info = ownerInfoCurator.getByOwner(owner);
        assertThat(info.getConsumerGuestCounts()).containsEntry(OwnerInfoBuilder.GUEST, (Integer) 2);
        assertThat(info.getConsumerGuestCounts()).containsEntry(OwnerInfoBuilder.PHYSICAL, (Integer) 2);


        // Create another owner to make sure we don't see another owners consumers:
        Owner anotherOwner = createOwner();
        ownerCurator.create(anotherOwner);
        info = ownerInfoCurator.getByOwner(anotherOwner);
        assertThat(info.getConsumerGuestCounts()).containsEntry(OwnerInfoBuilder.GUEST, (Integer) 0);
        assertThat(info.getConsumerGuestCounts()).containsEntry(OwnerInfoBuilder.PHYSICAL, (Integer) 0);
    }

    @Test
    void consumerCountsByEntitlementStatus() {
        setupConsumerCountTest("test-user");

        OwnerInfo info = ownerInfoCurator.getByOwner(owner);
        assertConsumerCountsByEntitlementStatus(info);
    }

    @Test
    void permissionsAppliedWhenDeterminingConsumerCountsByEntStatus() {
        User mySystemsUser = setupOnlyMyConsumersPrincipal();
        setupConsumerCountTest("test-user");
        setupConsumerCountTest(mySystemsUser.getUsername());

        // Should only get the counts for a single setup case above.
        // The test-user consumers should be ignored.
        OwnerInfo info = ownerInfoCurator.getByOwner(owner);
        assertConsumerCountsByEntitlementStatus(info);
    }

    @Test
    void permissionsAppliedForConsumerCounts() {
        User mySystemsUser = setupOnlyMyConsumersPrincipal();

        ConsumerType type = consumerTypeCurator.getByLabel("system");
        Consumer consumer = new Consumer()
            .setName("my-system-1")
            .setUsername(mySystemsUser.getUsername())
            .setOwner(owner)
            .setType(type);
        consumerCurator.create(consumer);

        consumer = new Consumer()
            .setName("not-my-system")
            .setUsername("another-user")
            .setOwner(owner)
            .setType(type);
        consumerCurator.create(consumer);

        OwnerInfo info = ownerInfoCurator.getByOwner(owner);

        Map<String, Integer> expectedConsumers = Map.of(
            "system", 1,
            "domain", 0,
            "uebercert", 0);

        assertThat(info.getConsumerCounts()).containsExactlyInAnyOrderEntriesOf(expectedConsumers);
    }

    @Test
    void permissionsAppliedForConsumerTypeEntitlementEntitlementsConsumedByType() {
        User mySystemsUser = setupOnlyMyConsumersPrincipal();

        ConsumerType type = consumerTypeCurator.getByLabel("system");
        Consumer consumer = new Consumer()
            .setName("my-system-1")
            .setUsername(mySystemsUser.getUsername())
            .setOwner(owner)
            .setType(type);
        consumerCurator.create(consumer);

        EntitlementCertificate myConsumersCert = createEntitlementCertificate("mine",
            "mine");
        Entitlement myConsumerEntitlement = createEntitlement(owner, consumer, pool1,
            myConsumersCert);
        myConsumerEntitlement.setQuantity(2);
        entitlementCurator.create(myConsumerEntitlement);
        consumerCurator.merge(consumer);

        consumer = new Consumer()
            .setName("not-my-system")
            .setUsername("another-user")
            .setOwner(owner)
            .setType(type);
        consumerCurator.create(consumer);

        EntitlementCertificate otherCert = createEntitlementCertificate("other", "other");
        Entitlement otherEntitlement = createEntitlement(owner, consumer, pool1, otherCert);
        otherEntitlement.setQuantity(1);
        entitlementCurator.create(otherEntitlement);
        consumerCurator.merge(consumer);

        OwnerInfo info = ownerInfoCurator.getByOwner(owner);

        Map<String, Integer> expectedConsumers = new HashMap<String, Integer>() {
            {
                put("system", 1);
                put("domain", 0);
                put("uebercert", 0);
            }
        };

        Map<String, Integer> expectedEntitlementsConsumed = new HashMap<String, Integer>() {
            {
                put("system", 2);
                put("domain", 0);
                put("uebercert", 0);
            }
        };

        assertThat(info.getConsumerCounts()).containsExactlyInAnyOrderEntriesOf(expectedConsumers);
        assertThat(info.getEntitlementsConsumedByType()).containsExactlyInAnyOrderEntriesOf(expectedEntitlementsConsumed);
    }

    private void setupConsumerCountTest(String username) {
        ConsumerType systemType = consumerTypeCurator.getByLabel("system");

        Consumer consumer1 = new Consumer()
            .setName("test-consumer1")
            .setUsername(username)
            .setOwner(owner)
            .setType(systemType)
            .setEntitlementStatus(ComplianceStatus.GREEN);

        Consumer consumer2 = new Consumer()
            .setName("test-consumer2")
            .setUsername(username)
            .setOwner(owner)
            .setType(systemType)
            .setEntitlementStatus(ComplianceStatus.RED);

        Consumer consumer3 = new Consumer()
            .setName("test-consumer3")
            .setUsername(username)
            .setOwner(owner)
            .setType(systemType)
            .setEntitlementStatus(ComplianceStatus.GREEN);

        Consumer consumer4 = new Consumer()
            .setName("test-consumer3")
            .setUsername(username)
            .setOwner(owner)
            .setType(systemType)
            .setEntitlementStatus(ComplianceStatus.YELLOW);

        consumerCurator.create(consumer1);
        consumerCurator.create(consumer2);
        consumerCurator.create(consumer3);
        consumerCurator.create(consumer4);
    }

    private void assertConsumerCountsByEntitlementStatus(OwnerInfo info) {
        assertThat(info.getConsumerCountsByComplianceStatus()).containsEntry(ComplianceStatus.GREEN, (Integer) 2);
        assertThat(info.getConsumerCountsByComplianceStatus()).containsEntry(ComplianceStatus.RED, (Integer) 1);
        assertThat(info.getConsumerCountsByComplianceStatus()).containsEntry(ComplianceStatus.YELLOW, (Integer) 1);
    }

    private User setupOnlyMyConsumersPrincipal() {
        Set<Permission> perms = new HashSet<>();
        User u = new User("MySystemsAdmin", "passwd");
        perms.add(new UsernameConsumersPermission(u, owner));
        Principal p = new UserPrincipal(u.getUsername(), perms, false);
        setupPrincipal(p);
        return u;
    }

    @Test
    void ownerInfoBuilderWithNoGuests() {
        OwnerInfo info = new OwnerInfoBuilder().build();
        assertThat(info.getConsumerGuestCounts()).containsEntry(OwnerInfoBuilder.GUEST, (Integer) 0);
        assertThat(info.getConsumerGuestCounts()).containsEntry(OwnerInfoBuilder.PHYSICAL, (Integer) 0);
    }
}
