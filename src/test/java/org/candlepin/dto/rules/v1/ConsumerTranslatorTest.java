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
package org.candlepin.dto.rules.v1;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.candlepin.dto.AbstractTranslatorTest;
import org.candlepin.dto.ModelTranslator;
import org.candlepin.model.Consumer;
import org.candlepin.model.ConsumerCapability;
import org.candlepin.model.ConsumerInstalledProduct;
import org.candlepin.model.ConsumerType;
import org.candlepin.model.ConsumerTypeCurator;
import org.candlepin.model.Owner;
import org.candlepin.model.OwnerCurator;

import java.util.HashMap;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Test suite for the ConsumerTranslator (Rules framework) class
 */
class ConsumerTranslatorTest extends
    AbstractTranslatorTest<Consumer, ConsumerDTO, ConsumerTranslator> {

    protected ConsumerTypeCurator mockConsumerTypeCurator;
    protected OwnerCurator mockOwnerCurator;

    protected ConsumerTypeTranslatorTest consumerTypeTranslatorTest = new ConsumerTypeTranslatorTest();
    protected OwnerTranslatorTest ownerTranslatorTest = new OwnerTranslatorTest();

    @Override
    protected ConsumerTranslator initObjectTranslator() {
        this.consumerTypeTranslatorTest.initObjectTranslator();
        this.ownerTranslatorTest.initObjectTranslator();

        this.mockConsumerTypeCurator = mock(ConsumerTypeCurator.class);
        this.mockOwnerCurator = mock(OwnerCurator.class);

        this.translator = new ConsumerTranslator(this.mockConsumerTypeCurator, this.mockOwnerCurator);
        return this.translator;
    }

    @Override
    protected void initModelTranslator(ModelTranslator modelTranslator) {
        this.consumerTypeTranslatorTest.initModelTranslator(modelTranslator);
        this.ownerTranslatorTest.initModelTranslator(modelTranslator);

        modelTranslator.registerTranslator(this.translator, Consumer.class, ConsumerDTO.class);
    }

    @Override
    protected Consumer initSourceObject() {
        ConsumerType ctype = this.consumerTypeTranslatorTest.initSourceObject();

        Consumer consumer = new Consumer();

        consumer.setUuid("consumer_uuid");
        consumer.setUsername("consumer_user_name");
        consumer.setServiceLevel("consumer_service_level");
        consumer.setRole("consumer_role");
        consumer.setUsage("consumer_usage");
        Owner owner = this.ownerTranslatorTest.initSourceObject();
        when(mockOwnerCurator.findOwnerById(eq(owner.getId()))).thenReturn(owner);
        consumer.setOwner(owner);
        consumer.setType(ctype);
        consumer.setServiceType("consumer_service_type");

        Set<String> addOns = new HashSet<>();
        for (int i = 0; i < 5; i++) {
            addOns.add("add-on-" + i);
        }
        consumer.setAddOns(addOns);

        Map<String, String> facts = new HashMap<>();
        for (int i = 0; i < 5; ++i) {
            facts.put("fact-" + i, "value-" + i);
        }
        consumer.setFacts(facts);

        Set<ConsumerInstalledProduct> installedProducts = new HashSet<>();
        for (int i = 0; i < 5; ++i) {
            ConsumerInstalledProduct installedProduct = new ConsumerInstalledProduct();
            installedProduct.setProductId("installedProduct-" + i);
            installedProducts.add(installedProduct);
        }
        consumer.setInstalledProducts(installedProducts);

        Set<ConsumerCapability> capabilities = new HashSet<>();
        for (int i = 0; i < 5; ++i) {
            ConsumerCapability capability = new ConsumerCapability();
            capability.setName("capability-" + i);
            capabilities.add(capability);
        }
        consumer.setCapabilities(capabilities);

        when(mockConsumerTypeCurator.get(eq(ctype.getId()))).thenReturn(ctype);
        when(mockConsumerTypeCurator.getConsumerType(eq(consumer))).thenReturn(ctype);

        return consumer;
    }

    @Override
    protected ConsumerDTO initDestinationObject() {
        // Nothing fancy to do here.
        return new ConsumerDTO();
    }

    @Override
    protected void verifyOutput(Consumer source, ConsumerDTO dest, boolean childrenGenerated) {

        if (source != null) {
            assertThat(dest.getUuid()).isEqualTo(source.getUuid());
            assertThat(dest.getUsername()).isEqualTo(source.getUsername());
            assertThat(dest.getServiceLevel()).isEqualTo(source.getServiceLevel());
            assertThat(dest.getRole()).isEqualTo(source.getRole());
            assertThat(dest.getUsage()).isEqualTo(source.getUsage());
            assertThat(dest.getAddOns()).hasSameElementsAs(source.getAddOns());
            assertThat(dest.getFacts()).containsExactlyInAnyOrderEntriesOf(source.getFacts());
            assertThat(dest.getCreated()).isEqualTo(source.getCreated());
            assertThat(dest.getUpdated()).isEqualTo(source.getUpdated());
            assertThat(dest.getServiceType()).isEqualTo(source.getServiceType());

            if (childrenGenerated) {
                ConsumerType ctype = this.mockConsumerTypeCurator.getConsumerType(source);

                assertThat(dest.getOwner() != null ? dest.getOwner().getId() : null).isEqualTo(source.getOwnerId());
                this.consumerTypeTranslatorTest.verifyOutput(ctype, dest.getType(), true);

                if (source.getInstalledProducts() != null) {
                    for (ConsumerInstalledProduct cip : source.getInstalledProducts()) {
                        boolean verified = false;
                        for (String cipDTO : dest.getInstalledProducts()) {
                            assertThat(cip).isNotNull();
                            assertThat(cipDTO).isNotNull();
                            if (cip.getProductId().contentEquals(cipDTO)) {
                                verified = true;
                            }
                        }
                        assertThat(verified).isTrue();
                    }
                }
                else {
                    assertThat(dest.getInstalledProducts()).isNull();
                }

                if (source.getCapabilities() != null) {
                    for (ConsumerCapability cc : source.getCapabilities()) {
                        boolean verified = false;
                        for (String ccDTO : dest.getCapabilities()) {
                            assertThat(cc).isNotNull();
                            assertThat(ccDTO).isNotNull();
                            if (cc.getName().contentEquals(ccDTO)) {
                                verified = true;
                            }
                        }
                        assertThat(verified).isTrue();
                    }
                }
                else {
                    assertThat(dest.getCapabilities()).isNull();
                }

            }
            else {
                assertThat(dest.getOwner()).isNull();
                assertThat(dest.getType()).isNull();
                assertThat(dest.getInstalledProducts()).isNull();
                assertThat(dest.getCapabilities()).isNull();
            }
        }
        else {
            assertThat(dest).isNull();
        }
    }
}
