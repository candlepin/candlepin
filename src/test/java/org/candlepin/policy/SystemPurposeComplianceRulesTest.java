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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;

import org.candlepin.audit.EventSink;
import org.candlepin.controller.ContentAccessMode;
import org.candlepin.model.Consumer;
import org.candlepin.model.ConsumerCurator;
import org.candlepin.model.ConsumerInstalledProduct;
import org.candlepin.model.ConsumerType;
import org.candlepin.model.ConsumerTypeCurator;
import org.candlepin.model.Entitlement;
import org.candlepin.model.Owner;
import org.candlepin.model.Pool;
import org.candlepin.model.PoolCurator;
import org.candlepin.model.Product;
import org.candlepin.test.TestUtil;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.xnap.commons.i18n.I18n;
import org.xnap.commons.i18n.I18nFactory;

import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;


class SystemPurposeComplianceRulesTest {
    private AutoCloseable mocks;

    private SystemPurposeComplianceRules complianceRules;

    private Owner owner;
    @Mock private EventSink eventSink;
    @Mock private ConsumerCurator consumerCurator;
    @Mock private ConsumerTypeCurator consumerTypeCurator;
    @Mock private PoolCurator poolCurator;

    @BeforeEach
    void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        Locale locale = new Locale("en_US");
        I18n i18n = I18nFactory.getI18n(getClass(), "org.candlepin.i18n.Messages", locale,
            I18nFactory.FALLBACK);
        complianceRules = new SystemPurposeComplianceRules(eventSink, consumerCurator, consumerTypeCurator,
                i18n, poolCurator);

        this.owner = new Owner()
            .setId(TestUtil.randomString())
            .setKey("test")
            .setDisplayName("test")
            .setContentAccessMode(String.valueOf(ContentAccessMode.ORG_ENVIRONMENT));
    }

    private Entitlement mockEntitlement(Consumer consumer, Product product, Product ... providedProducts) {
        // Make the end date relative to now so it won't outrun it over time.
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.YEAR, 50);

        return mockEntitlement(
            consumer,
            product,
            TestUtil.createDate(2000, 1, 1),
            cal.getTime(),
            providedProducts
        );
    }

    private Entitlement mockEntitlement(Consumer consumer, Product product, Date start, Date end,
        Product ... providedProducts) {

        product.setProvidedProducts(Arrays.asList(providedProducts));

        Pool pool = new Pool()
            .setId("pool-" + TestUtil.randomInt())
            .setOwner(owner)
            .setProduct(product)
            .setQuantity(1000L)
            .setStartDate(start)
            .setEndDate(end)
            .setContractNumber("1000")
            .setAccountNumber("1000")
            .setOrderNumber("1000");

        pool.setUpdated(new Date());
        pool.setCreated(new Date());

        Entitlement e = new Entitlement(pool, consumer, owner, 1);
        e.setId("ent_" + TestUtil.randomInt());
        e.setUpdated(new Date());
        e.setCreated(new Date());

        return e;
    }

    private Consumer mockConsumer(Product ... installedProducts) {
        ConsumerType ctype = new ConsumerType(ConsumerType.ConsumerTypeEnum.SYSTEM);
        ctype.setId("test-ctype-" + TestUtil.randomInt());

        Consumer consumer = new Consumer();
        consumer.setType(ctype);
        consumer.setOwner(owner);

        when(this.consumerTypeCurator.get(eq(ctype.getId()))).thenReturn(ctype);
        when(this.consumerTypeCurator.getConsumerType(eq(consumer))).thenReturn(ctype);

        for (Product product : installedProducts) {
            consumer.addInstalledProduct(new ConsumerInstalledProduct()
                .setProductId(product.getId())
                .setProductName(product.getName()));
        }

        consumer.setFact("cpu.cpu_socket(s)", "8"); // 8 socket machine

        return consumer;
    }

    /*
     * Tests that a consumer is syspurpose compliant when their specified role value matches their
     * entitlement's role value case insensitively.
     */
    @Test
    void consumerRoleIsCompliantCaseInsensitively() {
        Consumer consumer = mockConsumer();
        consumer.setRole("mY_rOlE");

        Product prod1 = new Product();
        prod1.setAttribute(Product.Attributes.ROLES, "my_role");
        List<Entitlement> ents = new LinkedList<>();
        ents.add(mockEntitlement(consumer, TestUtil.createProduct("Awesome Product"), prod1));

        SystemPurposeComplianceStatus status =
            complianceRules.getStatus(consumer, ents, null, false);

        assertThat(status.isCompliant()).isTrue();
        assertThat(status.getNonCompliantRole()).isNull();
        assertThat(status.getReasons()).isEmpty();
    }

    /*
     * Tests that a consumer is syspurpose compliant when their specified addon value matches their
     * entitlement's addon value case insensitively.
     */
    @Test
    void consumerAddonIsCompliantCaseInsensitively() {
        Consumer consumer = mockConsumer();
        Set<String> addons = new HashSet<>();
        addons.add("mY_aDDoN");
        consumer.setAddOns(addons);

        Product prod1 = new Product();
        prod1.setAttribute(Product.Attributes.ADDONS, "my_addon");
        List<Entitlement> ents = new LinkedList<>();
        ents.add(mockEntitlement(consumer, TestUtil.createProduct("Awesome Product"), prod1));

        SystemPurposeComplianceStatus status =
            complianceRules.getStatus(consumer, ents, null, false);

        assertThat(status.isCompliant()).isTrue();
        assertThat(status.getNonCompliantAddOns()).isEmpty();
        assertThat(status.getReasons()).isEmpty();
    }

    /*
     * Tests that a consumer is syspurpose compliant when their specified usage value matches their
     * entitlement's usage value case insensitively.
     */
    @Test
    void consumerUsageIsCompliantCaseInsensitively() {
        Consumer consumer = mockConsumer();
        consumer.setUsage("mY_uSaGe");

        Product prod1 = new Product();
        prod1.setAttribute(Product.Attributes.USAGE, "my_usage");
        List<Entitlement> ents = new LinkedList<>();
        ents.add(mockEntitlement(consumer, TestUtil.createProduct("Awesome Product"), prod1));

        SystemPurposeComplianceStatus status =
            complianceRules.getStatus(consumer, ents, null, false);

        assertThat(status.isCompliant()).isTrue();
        assertThat(status.getNonCompliantUsage()).isNull();
        assertThat(status.getReasons()).isEmpty();
    }

    /*
     * Tests that a consumer is syspurpose compliant when their specified SLA value matches their
     * entitlement's SLA value case insensitively.
     */
    @Test
    void consumerSLAIsCompliantCaseInsensitively() {
        Consumer consumer = mockConsumer();
        consumer.setServiceLevel("mY_sLA");

        Product prod1 = new Product();
        prod1.setAttribute(Product.Attributes.SUPPORT_LEVEL, "my_sla");
        List<Entitlement> ents = new LinkedList<>();
        ents.add(mockEntitlement(consumer, TestUtil.createProduct("Awesome Product"), prod1));

        SystemPurposeComplianceStatus status =
            complianceRules.getStatus(consumer, ents, null, false);

        assertThat(status.isCompliant()).isTrue();
        assertThat(status.getNonCompliantSLA()).isNull();
        assertThat(status.getReasons()).isEmpty();
    }

    @Test
    void getStatusWithOwnerHavingNullServiceLevelAndCompliantSLA() {
        Consumer consumer = mockConsumer();
        String sla = "test-sla";

        Product prod1 = new Product();
        prod1.setAttribute(Product.Attributes.SUPPORT_LEVEL, sla);
        List<Entitlement> ents = new LinkedList<>();
        ents.add(mockEntitlement(consumer, TestUtil.createProduct("Awesome Product"), prod1));

        Set<String> levels = new TreeSet<>();
        levels.add("new-SLA-level");
        doReturn(levels).when(poolCurator)
            .retrieveServiceLevelsForOwner(any(Owner.class), any(Boolean.class));

        SystemPurposeComplianceStatus status =
            complianceRules.getStatus(consumer, ents, null, false);

        assertThat(status.isCompliant()).isTrue();
        assertThat(status.getNonCompliantSLA()).isNull();
        assertThat(status.getReasons()).isEmpty();
    }

    /*
     * Tests that a consumer is syspurpose compliant when their specified role value matches their
     * entitlement's role value which happens to have trailing white space.
     */
    @Test
    void consumerRoleIsCompliantAgainstPoolRoleWithTrailingSpaces() {
        Consumer consumer = mockConsumer();
        consumer.setRole("mY_rOlE");

        Product prod1 = new Product();
        prod1.setAttribute(Product.Attributes.ROLES, " my_role ");
        List<Entitlement> ents = new LinkedList<>();
        ents.add(mockEntitlement(consumer, TestUtil.createProduct("Awesome Product"), prod1));

        SystemPurposeComplianceStatus status =
            complianceRules.getStatus(consumer, ents, null, false);

        assertThat(status.isCompliant()).isTrue();
        assertThat(status.getNonCompliantRole()).isNull();
        assertThat(status.getReasons()).isEmpty();
    }

    /*
     * Tests that a consumer is syspurpose compliant when their specified addon value matches their
     * entitlement's addon value which happens to have trailing white space.
     */
    @Test
    void consumerAddonIsCompliantAgainstPoolAddonWithTrailingSpaces() {
        Consumer consumer = mockConsumer();
        Set<String> addons = new HashSet<>();
        addons.add("mY_aDDoN");
        consumer.setAddOns(addons);

        Product prod1 = new Product();
        prod1.setAttribute(Product.Attributes.ADDONS, " random_addon , my_addon , another_addon ");
        List<Entitlement> ents = new LinkedList<>();
        ents.add(mockEntitlement(consumer, TestUtil.createProduct("Awesome Product"), prod1));

        SystemPurposeComplianceStatus status =
            complianceRules.getStatus(consumer, ents, null, false);

        assertThat(status.isCompliant()).isTrue();
        assertThat(status.getNonCompliantAddOns()).isEmpty();
        assertThat(status.getReasons()).isEmpty();
    }

    /*
     * Tests that a consumer is syspurpose compliant when their specified role value (which has trailing
     * whitespaces) matches their entitlement's role value (which doesn't have trailing whitespaces).
     */
    @Test
    void consumerRoleWithTrailingWhitespaceIsCompliant() {
        Consumer consumer = mockConsumer();
        consumer.setRole(" mY_rOlE ");

        Product prod1 = new Product();
        prod1.setAttribute(Product.Attributes.ROLES, "my_role");
        List<Entitlement> ents = new LinkedList<>();
        ents.add(mockEntitlement(consumer, TestUtil.createProduct("Awesome Product"), prod1));

        SystemPurposeComplianceStatus status =
            complianceRules.getStatus(consumer, ents, null, false);

        assertThat(status.isCompliant()).isTrue();
        assertThat(status.getNonCompliantRole()).isNull();
        assertThat(status.getReasons()).isEmpty();
    }

    /*
     * Tests that a consumer is syspurpose compliant when their specified addon value (which has trailing
     * whitespaces) matches their entitlement's addon value (which doesn't have trailing whitespaces).
     */
    @Test
    void consumerAddonWithTrailingWhitespaceIsCompliant() {
        Consumer consumer = mockConsumer();
        Set<String> addons = new HashSet<>();
        addons.add(" mY_aDDoN ");
        consumer.setAddOns(addons);

        Product prod1 = new Product();
        prod1.setAttribute(Product.Attributes.ADDONS, "random_addon,my_addon,another_addon");
        List<Entitlement> ents = new LinkedList<>();
        ents.add(mockEntitlement(consumer, TestUtil.createProduct("Awesome Product"), prod1));

        SystemPurposeComplianceStatus status =
            complianceRules.getStatus(consumer, ents, null, false);

        assertThat(status.isCompliant()).isTrue();
        assertThat(status.getNonCompliantAddOns()).isEmpty();
        assertThat(status.getReasons()).isEmpty();
    }

    /*
     * Tests that a consumer is syspurpose compliant when their specified service type value matches their
     * entitlement's service type value case insensitively.
     */
    @Test
    void consumerServiceTypeIsCompliantCaseInsensitively() {
        Consumer consumer = mockConsumer();
        consumer.setServiceType("ServicE_TypE");

        Product prod1 = new Product();
        prod1.setAttribute(Product.Attributes.SUPPORT_TYPE, "service_type");
        List<Entitlement> ents = new LinkedList<>();
        ents.add(mockEntitlement(consumer, TestUtil.createProduct("Awesome Product"), prod1));

        SystemPurposeComplianceStatus status =
            complianceRules.getStatus(consumer, ents, null, false);

        assertThat(status.isCompliant()).isTrue();
        assertThat(status.getNonCompliantServiceType()).isNull();
        assertThat(status.getReasons()).isEmpty();
    }

    /*
     * Tests that the syspurpose status hash is used to determine syspurpose
     *  status changes and that the compliance status hash is not changed
     */
    @Test
    void consumerSystemPurposeStatusHash() {
        Consumer consumer = mockConsumer();
        consumer.setRole(" my_role ");

        Product prod1 = new Product();
        prod1.setAttribute(Product.Attributes.ROLES, " my_role ");
        List<Entitlement> ents = new LinkedList<>();
        ents.add(mockEntitlement(consumer, TestUtil.createProduct("Awesome Product"), prod1));

        consumer.setSystemPurposeStatusHash("hash1");
        consumer.setComplianceStatusHash("hash2");
        SystemPurposeComplianceStatus status =
            complianceRules.getStatus(consumer, ents, null, false);
        assertThat(consumer.getSystemPurposeStatusHash()).isNotNull();
        assertThat(consumer.getSystemPurposeStatusHash()).isNotEqualTo("hash1");
        assertThat(consumer.getComplianceStatusHash()).isNotNull();
        assertThat(consumer.getComplianceStatusHash()).isEqualTo("hash2");
    }

    @AfterEach
    void tearDown() throws Exception {
        mocks.close();
    }
}
