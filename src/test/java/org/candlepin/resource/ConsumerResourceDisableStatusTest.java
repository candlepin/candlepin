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
package org.candlepin.resource;

import static org.assertj.core.api.Assertions.assertThat;

import org.candlepin.dto.api.server.v1.ComplianceStatusDTO;
import org.candlepin.dto.api.server.v1.SystemPurposeComplianceStatusDTO;
import org.candlepin.model.Consumer;
import org.candlepin.model.ConsumerInstalledProduct;
import org.candlepin.model.ConsumerType;
import org.candlepin.model.Owner;
import org.candlepin.model.Pool;
import org.candlepin.model.Product;
import org.candlepin.test.DatabaseTestFixture;
import org.candlepin.test.TestUtil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


/**
 * ConsumerResourceEntitlementRulesTest
 */
class ConsumerResourceDisableStatusTest extends DatabaseTestFixture {
    private ConsumerResource consumerResource;

    private Consumer consumer;

    private Owner owner;

    @BeforeEach
    void setUp() {
        consumerResource = injector.getInstance(ConsumerResource.class);
        ConsumerType standardSystemType = consumerTypeCurator.create(new ConsumerType("standard-system"));

        this.owner = this.ownerCurator.create(new Owner()
            .setKey("test-owner")
            .setDisplayName("test-owner")
            .setContentAccessMode("org_environment"));

        Product product = this.createProduct();

        Pool pool = createPool(owner, product, 10L, TestUtil.createDate(2010, 1, 1),
            TestUtil.createDate(2020, 12, 31));
        poolCurator.create(pool);

        consumer = TestUtil.createConsumer(standardSystemType, owner);
        consumer.setRole("myrole");
        consumer.addInstalledProduct(new ConsumerInstalledProduct()
            .setProductId(product.getId())
            .setProductName(product.getName()));

        consumerCurator.create(consumer);
    }

    @Test
    void complianceStatusWhenGoldenTicketEnabled() {
        ComplianceStatusDTO status = consumerResource.getComplianceStatus(consumer.getUuid(), null);
        assertThat(status.getStatus()).isEqualTo("disabled");
        assertThat(status.getNonCompliantProducts()).isEmpty();
        assertThat(consumerResource.getConsumer(consumer.getUuid())
            .getInstalledProducts().iterator().next().getStatus()).isEqualTo("gray");
    }

    @Test
    void systemPurposeStatusWhenGoldenTicketEnabled() {
        SystemPurposeComplianceStatusDTO status = consumerResource
            .getSystemPurposeComplianceStatus(consumer.getUuid(), null);
        assertThat(status.getStatus()).isEqualTo("disabled");
        assertThat(status.getNonCompliantRole()).isNull();
    }

    @Test
    void systemPurposeStatusWhenGoldenTicketDisabled() {
        owner.setContentAccessMode("entitlement");
        ownerCurator.merge(owner);
        SystemPurposeComplianceStatusDTO status = consumerResource
            .getSystemPurposeComplianceStatus(consumer.getUuid(), null);
        assertThat(status.getStatus()).isEqualTo("mismatched");
        assertThat(status.getNonCompliantRole()).isEqualTo("myrole");
    }

    @Test
    void systemPurposeStatusWhenGoldenTicketReenabled() {
        owner.setContentAccessMode("entitlement");
        ownerCurator.merge(owner);
        SystemPurposeComplianceStatusDTO status = consumerResource
            .getSystemPurposeComplianceStatus(consumer.getUuid(), null);
        assertThat(status.getStatus()).isEqualTo("mismatched");

        owner.setContentAccessMode("org_environment");
        ownerCurator.merge(owner);
        status = consumerResource.getSystemPurposeComplianceStatus(consumer.getUuid(), null);
        assertThat(status.getStatus()).isEqualTo("disabled");
        assertThat(status.getNonCompliantRole()).isNull();
    }
}
