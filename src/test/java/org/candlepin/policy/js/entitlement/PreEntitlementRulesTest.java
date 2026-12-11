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
package org.candlepin.policy.js.entitlement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import org.candlepin.config.ConfigProperties;
import org.candlepin.model.Consumer;
import org.candlepin.model.ConsumerType;
import org.candlepin.model.ConsumerType.ConsumerTypeEnum;
import org.candlepin.model.Entitlement;
import org.candlepin.model.Pool;
import org.candlepin.model.PoolQuantity;
import org.candlepin.model.Product;
import org.candlepin.policy.ValidationResult;
import org.candlepin.policy.js.entitlement.Enforcer.CallerType;
import org.candlepin.test.TestUtil;
import org.candlepin.util.Util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;


@Execution(ExecutionMode.CONCURRENT)
class PreEntitlementRulesTest extends EntitlementRulesTestFixture {

    @Test
    void bindForSameProductNotAllowed() {
        Product product = TestUtil.createProduct(productId, "A product for testing");
        Pool pool = createPool(owner, product);

        Entitlement e = new Entitlement(pool, consumer, owner, 1);
        consumer.addEntitlement(e);

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);

        assertThat(result.hasErrors()).isTrue();
        assertThat(result.isSuccessful()).isFalse();
    }

    @Test
    void listForSufficientCores() {
        Product product = TestUtil.createProduct(productId, "A product for testing");
        product.setAttribute(Product.Attributes.CORES, "10");
        Pool pool = createPool(owner, product);

        consumer.setFacts(new HashMap<>());
        consumer.setFact(Consumer.Facts.CPU_SOCKETS, "1");
        consumer.setFact(Consumer.Facts.CPU_CORES_PER_SOCKET, "10");

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);

        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isFalse();
        assertThat(result.isSuccessful()).isTrue();
    }

    @Test
    void listForInsufficientCores() {
        Product product = TestUtil.createProduct(productId, "A product for testing");
        product.setAttribute(Product.Attributes.CORES, "10");
        Pool pool = createPool(owner, product);

        consumer.setFacts(new HashMap<>());
        consumer.setFact(Consumer.Facts.CPU_SOCKETS, "2");
        consumer.setFact(Consumer.Facts.CPU_CORES_PER_SOCKET, "10");

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);

        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isTrue();
        assertThat(result.isSuccessful()).isTrue();
        assertThat(result.getWarnings().get(0).getResourceKey()).isEqualTo("rulewarning.unsupported.number.of.cores");
    }

    @Test
    void listForSufficientRAM() {
        Product product = TestUtil.createProduct(productId, "A product for testing");
        product.setAttribute(Product.Attributes.RAM, "16");
        Pool pool = createPool(owner, product);

        consumer.setFacts(new HashMap<>());
        consumer.setFact("memory.memtotal", "16777216");

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);

        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isFalse();
        assertThat(result.isSuccessful()).isTrue();
    }

    @Test
    void listForInsufficientRAM() {
        Product product = TestUtil.createProduct(productId, "A product for testing");
        product.setAttribute(Product.Attributes.RAM, "10");
        Pool pool = createPool(owner, product);

        consumer.setFacts(new HashMap<>());
        consumer.setFact("memory.memtotal", "16777216");

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);

        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isTrue();
        assertThat(result.isSuccessful()).isTrue();
        assertThat(result.getWarnings().get(0).getResourceKey()).isEqualTo("rulewarning.unsupported.ram");
    }

    @Test
    void listForSufficientSockets() {
        Product product = TestUtil.createProduct(productId, "A product for testing");
        product.setAttribute(Product.Attributes.SOCKETS, "2");
        Pool pool = createPool(owner, product);

        consumer.setFacts(new HashMap<>());
        consumer.setFact(Consumer.Facts.CPU_SOCKETS, "1");

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);

        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isFalse();
        assertThat(result.isSuccessful()).isTrue();
    }

    @Test
    void listForInsufficientSockets() {
        Product product = TestUtil.createProduct(productId, "A product for testing");
        product.setAttribute(Product.Attributes.SOCKETS, "2");
        Pool pool = createPool(owner, product);

        consumer.setFacts(new HashMap<>());
        consumer.setFact(Consumer.Facts.CPU_SOCKETS, "4");

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);

        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isTrue();
        assertThat(result.isSuccessful()).isTrue();
        assertThat(result.getWarnings().get(0).getResourceKey()).isEqualTo("rulewarning.unsupported.number.of.sockets");
    }

    @Test
    void bindWithQuantityNoMultiEntitle() {
        Product product = TestUtil.createProduct(productId, "A product for testing");
        Pool pool = createPool(owner, product);
        pool.setId("TaylorSwift");
        pool.setQuantity(100L);

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 10);

        assertThat(result.isSuccessful()).isFalse();
        assertThat(result.hasErrors()).isTrue();
        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().get(0).getResourceKey()).contains("multi-entitlement");
    }

    @Test
    void bindWithQuantityNoMultiEntitleBatch() {
        Product product = TestUtil.createProduct(productId, "A product for testing");
        Pool pool = createPool(owner, product);
        pool.setId("TaylorSwift");
        pool.setQuantity(100L);

        Pool pool2 = createPool(owner, product);
        pool2.setId("SwiftTaylor");
        pool2.setQuantity(100L);

        Map<String, ValidationResult> results = enforcer.preEntitlement(consumer,
            createPoolQuantities(100, pool, pool2), CallerType.UNKNOWN);

        assertThat(results).hasSize(2);
        for (ValidationResult result : results.values()) {
            assertThat(result.isSuccessful()).isFalse();
            assertThat(result.hasErrors()).isTrue();
            assertThat(result.getErrors()).hasSize(1);
            assertThat(result.getErrors().get(0).getResourceKey()).contains("multi-entitlement");
        }
    }

    @Test
    void bindFromSameProductAllowedWithMultiEntitlementAttribute() {
        Product product = TestUtil.createProduct(productId, "A product for testing");
        product.setAttribute(Pool.Attributes.MULTI_ENTITLEMENT, "yes");
        Pool pool = createPool(owner, product);

        Entitlement e = new Entitlement(pool, consumer, owner, 1);
        consumer.addEntitlement(e);

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.isSuccessful()).isTrue();
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasErrors()).isFalse();
    }

    @Test
    void bindFromExhaustedPoolShouldFail() {
        Product product = TestUtil.createProduct(productId, "A product for testing");
        Pool pool = TestUtil.createPool(owner, product, 0);
        pool.setId("fakeid" + TestUtil.randomInt());

        Entitlement e = new Entitlement(pool, consumer, owner, 1);
        consumer.addEntitlement(e);

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);

        assertThat(result.hasErrors()).isTrue();
        assertThat(result.isSuccessful()).isFalse();
    }

    @Test
    void architectureALLShouldNotGenerateWarnings() {
        Pool pool = setupArchTest("arch", "ALL", "arch", "i686");
        pool.setId("fakeid" + TestUtil.randomInt());

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isFalse();
    }

    @Test
    void architectureMismatchShouldGenerateWarning() {
        Pool pool = setupArchTest("arch", "x86_64", "uname.machine", "i686");

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isTrue();
    }

    @Test
    void missingConsumerArchitectureShouldGenerateWarning() {
        Pool pool = setupArchTest("arch", "x86_64", "uname.machine", "x86_64");

        // Get rid of the facts that setupTest set.
        consumer.setFacts(new HashMap<>());

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isTrue();
    }

    @Test
    void missingConsumerArchitectureShouldNotGenerateWarningForNonSystem() {

        String nonSystemType = "somethingElse";
        Product product = TestUtil.createProduct(productId, "A product for testing");
        product.setAttribute(Product.Attributes.ARCHITECTURE, "x86_64");
        product.setAttribute(Pool.Attributes.REQUIRES_CONSUMER_TYPE, nonSystemType);
        Pool pool = TestUtil.createPool(owner, product);
        pool.setId("fakeid" + TestUtil.randomInt());

        ConsumerType ctype = this.mockConsumerType(new ConsumerType(nonSystemType));
        consumer.setType(ctype);

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isFalse();
    }

    @Test
    void architectureMatches() {
        Pool pool = setupArchTest("arch", "x86_64", "uname.machine", "x86_64");
        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isFalse();
    }

    @Test
    void x86ArchitectureProvidesI386() {
        Pool pool = setupArchTest("arch", "x86", "uname.machine", "i386");
        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isFalse();
    }

    @Test
    void x86ArchitectureProvidesI586() {
        Pool pool = setupArchTest("arch", "x86", "uname.machine", "i586");
        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isFalse();
    }

    @Test
    void x86ArchitectureProvidesI686() {
        Pool pool = setupArchTest("arch", "x86", "uname.machine", "i686");
        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isFalse();
    }

    @Test
    void emptyUname() {
        Pool pool = setupArchTest("arch", "s390x,x86", "uname.machine", "");
        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isTrue();
    }

    @Test
    void emptyArch() {
        Pool pool = setupArchTest("arch", "", "uname.machine", "x86_64");
        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isTrue();
    }

    @Test
    void duplicateArchesMatches() {
        Pool pool = setupArchTest("arch", "x86_64,x86_64", "uname.machine", "x86_64");
        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isFalse();
    }

    @Test
    void duplicateArchesNoMatches() {
        Pool pool = setupArchTest("arch", "x86_64,x86_64", "uname.machine", "z80");
        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isTrue();
    }

    @Test
    void commaSplitArchesTrailingComma() {
        Pool pool = setupArchTest("arch", "x86_64,x86_64,", "uname.machine", "x86_64");
        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isFalse();
    }

    @Test
    void commaSplitArchesExtraSpaces() {
        Pool pool = setupArchTest("arch", "x86_64,  z80 ", "uname.machine", "x86_64");
        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isFalse();
    }

    @Test
    void multipleArchesNoMatches() {
        Pool pool = setupArchTest("arch", "s390x,z80,ppc64", "uname.machine", "i686");
        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isTrue();
    }

    @Test
    void multipleArchesMatches() {
        Pool pool = setupArchTest("arch", "s390x,x86", "uname.machine", "i686");
        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isFalse();
    }

    @Test
    void goodArchNoUnameMachine() {
        Pool pool = setupArchTest("arch", "x86", "something.not.uname", "i686");
        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isTrue();
    }

    @Test
    void fewerThanMaximumNumberOfSocketsShouldNotGenerateWarning() {
        Pool pool = setupArchTest("sockets", "128", Consumer.Facts.CPU_SOCKETS, "2");

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isFalse();
    }

    @Test
    void matchingNumberOfSocketsShouldNotGenerateWarning() {
        Pool pool = setupArchTest("sockets", "2", Consumer.Facts.CPU_SOCKETS, "2");

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isFalse();
    }

    @Test
    void matchingNumberOfSocketsShouldNotGenerateWarningBatch() {
        Pool pool = setupArchTest("sockets", "2", Consumer.Facts.CPU_SOCKETS, "2");
        Pool pool2 = setupArchTest("sockets", "2", Consumer.Facts.CPU_SOCKETS, "2");

        Map<String, ValidationResult> results = enforcer.preEntitlement(consumer,
            createPoolQuantities(1, pool, pool2), CallerType.UNKNOWN);
        assertThat(results).hasSize(2);
        for (ValidationResult result : results.values()) {
            assertThat(result.hasErrors()).isFalse();
            assertThat(result.hasWarnings()).isFalse();
        }
    }

    private List<PoolQuantity> createPoolQuantities(Integer quantity, Pool... pools) {
        List<PoolQuantity> poolQuantities = new ArrayList<>();
        for (Pool pool : pools) {
            poolQuantities.add(new PoolQuantity(pool, quantity));
        }
        return poolQuantities;
    }

    @Test
    void missingConsumerSocketsShouldNotGenerateWarning() {
        // non-system consumers do not have socket counts, no warning
        // should be generated (per IT)
        Pool pool = setupArchTest("sockets", "2", Consumer.Facts.CPU_SOCKETS, "2");

        // Get rid of the facts that setupTest set.
        consumer.setFacts(new HashMap<>());

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isFalse();
    }

    @Test
    void zeroConsumerSocketsShouldNotGenerateWarning() {
        // there was a bug in an IT adapter where a null socket count was being
        // set to zero. As a hotfix, we do not generate a warning when socket
        // count is zero.
        Pool pool = setupArchTest("sockets", "0", Consumer.Facts.CPU_SOCKETS, "2");

        // Get rid of the facts that setupTest set.
        consumer.setFacts(new HashMap<>());

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isFalse();
    }

    private Pool setupArchTest(final String attributeName,
        String attributeValue, final String factName, final String factValue) {

        Product product = TestUtil.createProduct(productId, "A product for testing");
        product
            .setAttribute(attributeName, attributeValue);
        Pool pool = TestUtil.createPool(owner, product);
        pool.setId("fakeid" + TestUtil.randomInt());

        consumer.setFacts(Map.of(factName, factValue));

        return pool;
    }

    @Test
    void exceedingNumberOfSocketsShouldGenerateWarning() {
        Pool pool = setupArchTest("sockets", "2", Consumer.Facts.CPU_SOCKETS, "4");

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isTrue();
    }

    @Test
    void consumerHavingLessRamThanProductShouldNotGenerateWarning() {
        // Fact specified in kb
        Pool pool = setupArchTest("ram", "4", "memory.memtotal", "2000000");

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isFalse();
    }

    @Test
    void consumerHavingEqualRamAsProductShouldNotGenerateWarning() {
        // Fact specified in kb
        Pool pool = setupArchTest("ram", "2", "memory.memtotal", "2000000");

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isFalse();
    }

    @Test
    void consumerRamIsRoundedToNearestGbAndShouldNotGenerateWarning() {
        // Fact specified in kb - actual value of 2 GiB in kb.
        Pool pool = setupArchTest("ram", "2", "memory.memtotal", "2097152");

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isFalse();
    }

    @Test
    void consumerHavingMoreRamThanProductGeneratesWarning() {
        Pool pool = setupArchTest("ram", "2", "memory.memtotal", "4000000");

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isTrue();
    }

    @Test
    void correctConsumerTypeShouldNotGenerateError() {
        ConsumerType ctype = this.mockConsumerType(new ConsumerType(ConsumerTypeEnum.DOMAIN));

        Pool pool = setupProductWithConsumerTypeAttribute(ConsumerTypeEnum.DOMAIN);
        consumer.setType(ctype);

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isFalse();
    }

    @Test
    void mismatchingConsumerTypeShouldGenerateError() {
        ConsumerType ctype = this.mockConsumerType(new ConsumerType(ConsumerTypeEnum.PERSON));

        Pool pool = setupProductWithConsumerTypeAttribute(ConsumerTypeEnum.DOMAIN);
        consumer.setType(ctype);

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isTrue();
        assertThat(result.hasWarnings()).isFalse();
    }

    @Test
    void userRestrictedPoolPassesPre() {
        Pool pool = setupUserRestrictedPool();
        consumer.setUsername("bob");
        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isFalse();
    }

    @Test
    void userRestrictedPoolFailsPre() {
        Pool pool = setupUserRestrictedPool();
        consumer.setUsername("notbob");

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isTrue();
        assertThat(result.hasWarnings()).isFalse();
    }

    @Test
    void virtOnlyPoolGuestHostMatches() {
        ConsumerType ctype = this.mockConsumerType(new ConsumerType(ConsumerTypeEnum.SYSTEM));

        Consumer parent = new Consumer()
            .setUuid(Util.generateUUID())
            .setName("test parent consumer")
            .setUsername("test user")
            .setOwner(owner)
            .setType(ctype);

        Pool pool = setupHostRestrictedPool(parent);

        String guestId = "virtguestuuid";
        consumer.setFact(Consumer.Facts.VIRT_IS_GUEST, "true");
        consumer.setFact(Consumer.Facts.VIRT_UUID, guestId);

        when(consumerCurator.getHost(guestId, owner.getId())).thenReturn(parent);

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isFalse();
    }

    @Test
    void virtOnlyPoolGuestHostDoesNotMatch() {
        ConsumerType ctype = this.mockConsumerType(new ConsumerType(ConsumerTypeEnum.SYSTEM));

        this.config.setProperty(ConfigProperties.STANDALONE, "true");
        // Parent consumer of our guest:
        Consumer parent = new Consumer()
            .setUuid(Util.generateUUID())
            .setName("test parent consumer")
            .setUsername("test user")
            .setOwner(owner)
            .setType(ctype);

        // Another parent we'll make a virt only pool for:
        Consumer otherParent = new Consumer()
            .setUuid(Util.generateUUID())
            .setName("test parent consumer")
            .setUsername("test user")
            .setOwner(owner)
            .setType(ctype);

        Pool pool = setupHostRestrictedPool(otherParent);

        String guestId = "virtguestuuid";
        consumer.setFact(Consumer.Facts.VIRT_IS_GUEST, "true");
        consumer.setFact(Consumer.Facts.VIRT_UUID, guestId);

        when(consumerCurator.getHost(guestId, owner.getId())).thenReturn(parent);

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasWarnings()).isFalse();
        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().get(0).getResourceKey()).isEqualTo("virt.guest.host.does.not.match.pool.owner");
    }

    @Test
    void virtOnlyPoolGuestNoHost() {
        ConsumerType ctype = this.mockConsumerType(new ConsumerType(ConsumerTypeEnum.SYSTEM));

        this.config.setProperty(ConfigProperties.STANDALONE, "true");
        // Another parent we'll make a virt only pool for:
        Consumer otherParent = new Consumer()
            .setUuid(Util.generateUUID())
            .setName("test parent consumer")
            .setUsername("test user")
            .setOwner(owner)
            .setType(ctype);

        Pool pool = setupHostRestrictedPool(otherParent);

        String guestId = "virtguestuuid";
        consumer.setFact(Consumer.Facts.VIRT_IS_GUEST, "true");
        consumer.setFact(Consumer.Facts.VIRT_UUID, guestId);

        when(consumerCurator.getHost(guestId, owner.getId())).thenReturn(null);

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasWarnings()).isFalse();
        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().get(0).getResourceKey()).isEqualTo("virt.guest.host.does.not.match.pool.owner");
    }

    @Test
    void virtOnlyPoolGuestNoHostIsPhysical() {
        Pool pool = setupVirtOnlyPool();

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasWarnings()).isTrue();
        assertThat(result.getWarnings()).hasSize(1);
        assertThat(result.getWarnings().get(0).getResourceKey()).isEqualTo("rulewarning.virt.only");
    }

    @Test
    void virtOnlyNonHostReqPool() {
        Pool pool = setupVirtOnlyPool();
        consumer.setFact(Consumer.Facts.VIRT_IS_GUEST, "true");

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isFalse();
    }

    @Test
    void physOnlyPoolGuestNoHostIsPhysical() {
        Pool pool = setupPhysOnlyPool();

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isFalse();
    }

    @Test
    void physOnlyVirtualConsumer() {
        Pool pool = setupPhysOnlyPool();
        consumer.setFact(Consumer.Facts.VIRT_IS_GUEST, "true");

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasWarnings()).isTrue();
        assertThat(result.getWarnings()).hasSize(1);
        assertThat(result.getWarnings().get(0).getResourceKey()).isEqualTo("rulewarning.physical.only");
    }

    @Test
    void unmappedGuestGoodDate() {
        ConsumerType ctype = this.mockConsumerType(new ConsumerType(ConsumerTypeEnum.SYSTEM));

        Pool pool = setupUnmappedGuestPool();
        Consumer newborn = new Consumer()
            .setUuid(Util.generateUUID())
            .setName("test newborn consumer")
            .setUsername("test user")
            .setOwner(owner)
            .setType(ctype)
            .setFact(Consumer.Facts.VIRT_IS_GUEST, "true")
            .setCreated(new Date());

        ValidationResult result = enforcer.preEntitlement(newborn, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isFalse();
    }

    @Test
    void unmappedGuestBadDate() {
        ConsumerType ctype = this.mockConsumerType(new ConsumerType(ConsumerTypeEnum.SYSTEM));

        Pool pool = setupUnmappedGuestPool();
        Consumer tooOld = new Consumer()
            .setUuid(Util.generateUUID())
            .setName("test newborn consumer")
            .setUsername("test user")
            .setOwner(owner)
            .setType(ctype)
            .setFact(Consumer.Facts.VIRT_IS_GUEST, "true");

        Date twentyFiveHoursAgo = new Date(new Date().getTime() - 25L * 60L * 60L * 1000L);
        tooOld.setCreated(twentyFiveHoursAgo);
        ValidationResult result = enforcer.preEntitlement(tooOld, pool, 1);
        assertThat(result.hasErrors()).isTrue();
        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().get(0).getResourceKey()).isEqualTo("virt.guest.cannot.use.unmapped.guest.pool.not.new");
    }

    @Test
    void unmappedGuestFuturePoolDate() {
        ConsumerType ctype = this.mockConsumerType(new ConsumerType(ConsumerTypeEnum.SYSTEM));

        Date fourHoursFromNow = new Date(new Date().getTime() + 4L * 60L * 60L * 1000L);
        Pool pool = setupUnmappedGuestPool();
        pool.setStartDate(fourHoursFromNow);

        Consumer consumer = new Consumer()
            .setUuid(Util.generateUUID())
            .setName("test newborn consumer")
            .setUsername("test user")
            .setOwner(owner)
            .setType(ctype)
            .setFact(Consumer.Facts.VIRT_IS_GUEST, "true")
            .setCreated(new Date());

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1, CallerType.BIND);
        assertThat(result.hasErrors()).isTrue();
        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().get(0).getResourceKey()).isEqualTo("virt.guest.cannot.bind.future.unmapped.guest.pool");
    }

    @Test
    void mappedGuest() {
        ConsumerType ctype = this.mockConsumerType(new ConsumerType(ConsumerTypeEnum.SYSTEM));

        Consumer parent = new Consumer()
            .setUuid(Util.generateUUID())
            .setName("test parent consumer")
            .setUsername("test user")
            .setOwner(owner)
            .setType(ctype);

        Consumer newborn = new Consumer()
            .setUuid(Util.generateUUID())
            .setName("test newborn consumer")
            .setUsername("test user")
            .setOwner(owner)
            .setType(ctype)
            .setCreated(new java.util.Date());

        Pool pool = setupUnmappedGuestPool();

        String guestId = "virtguestuuid";
        newborn.setFact(Consumer.Facts.VIRT_IS_GUEST, "true");
        newborn.setFact(Consumer.Facts.VIRT_UUID, guestId);
        when(consumerCurator.getHost(guestId, owner.getId())).thenReturn(parent);

        ValidationResult result = enforcer.preEntitlement(newborn, pool, 1);
        assertThat(result.hasErrors()).isTrue();
        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().get(0).getResourceKey()).isEqualTo("virt.guest.cannot.use.unmapped.guest.pool.has.host");
    }

    private Pool setupUserRestrictedPool() {
        Product product = TestUtil.createProduct(productId, "A user restricted product");
        Pool pool = TestUtil.createPool(owner, product);
        pool.setRestrictedToUsername("bob");
        pool.setId("fakeid" + TestUtil.randomInt());
        return pool;
    }

    private Pool setupHostRestrictedPool(Consumer parent) {
        Pool pool = setupVirtOnlyPool();
        pool.setAttribute(Pool.Attributes.REQUIRES_HOST, parent.getUuid());
        return pool;
    }

    private Pool setupUnmappedGuestPool() {
        Pool pool = setupVirtOnlyPool();
        pool.setAttribute(Pool.Attributes.UNMAPPED_GUESTS_ONLY, "true");
        return pool;
    }

    private Pool setupVirtOnlyPool() {
        Product product = TestUtil.createProduct(productId, "virt only product");
        Pool pool = TestUtil.createPool(owner, product);
        pool.setAttribute(Product.Attributes.VIRT_ONLY, "true");
        pool.setId("fakeid" + TestUtil.randomInt());
        return pool;
    }

    private Pool setupPhysOnlyPool() {
        Product product = TestUtil.createProduct(productId, "physical only product");
        Pool pool = TestUtil.createPool(owner, product);
        pool.setAttribute(Pool.Attributes.PHYSICAL_ONLY, "true");
        pool.setId("fakeid" + TestUtil.randomInt());
        return pool;
    }

    @Test
    void hypervisorForSystemNotGenerateError() {
        ConsumerType ctype = this.mockConsumerType(new ConsumerType(ConsumerTypeEnum.HYPERVISOR));

        Pool pool = setupProductWithConsumerTypeAttribute(ConsumerTypeEnum.SYSTEM);
        consumer.setType(ctype);

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isFalse();
    }

    @Test
    void systemForHypervisorGeneratesError() {
        ConsumerType ctype = this.mockConsumerType(new ConsumerType(ConsumerTypeEnum.SYSTEM));

        Pool pool = setupProductWithConsumerTypeAttribute(ConsumerTypeEnum.HYPERVISOR);
        consumer.setType(ctype);

        ValidationResult result = enforcer.preEntitlement(consumer, pool, 1);
        assertThat(result.hasErrors()).isTrue();
        assertThat(result.hasWarnings()).isFalse();
    }

    private Pool setupProductWithConsumerTypeAttribute(ConsumerTypeEnum consumerType) {
        Product product = TestUtil.createProduct(productId, "A product for testing");
        product.setAttribute(Pool.Attributes.REQUIRES_CONSUMER_TYPE,
            consumerType.toString());
        Pool pool = createPool(owner, product);
        return pool;
    }

    @Test
    void bindForSameProductNotAllowedList() {
        Product product = TestUtil.createProduct(productId, "A product for testing");
        Pool pool = createPool(owner, product);
        List<Pool> pools = new LinkedList<>();
        pools.add(pool);

        Entitlement e = new Entitlement(pool, consumer, owner, 1);
        consumer.addEntitlement(e);

        List<Pool> filtered = enforcer.filterPools(consumer, pools, true);
        assertThat(filtered).isEmpty();
    }

    @Test
    void listForSufficientCoresList() {
        Product product = TestUtil.createProduct(productId, "A product for testing");
        product.setAttribute(Product.Attributes.CORES, "10");
        Pool pool = createPool(owner, product);

        consumer.setFacts(new HashMap<>());
        consumer.setFact(Consumer.Facts.CPU_SOCKETS, "1");
        consumer.setFact(Consumer.Facts.CPU_CORES_PER_SOCKET, "10");

        List<Pool> pools = new LinkedList<>();
        pools.add(pool);
        List<Pool> filtered = enforcer.filterPools(consumer, pools, false);

        assertThat(filtered).hasSize(1);
        assertThat(filtered).contains(pool);
    }

}
