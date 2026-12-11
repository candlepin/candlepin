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
package org.candlepin.dto.api.v1;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.candlepin.dto.AbstractTranslatorTest;
import org.candlepin.dto.ModelTranslator;
import org.candlepin.dto.api.server.v1.CapabilityDTO;
import org.candlepin.dto.api.server.v1.ConsumerDTOArrayElement;
import org.candlepin.dto.api.server.v1.ConsumerInstalledProductDTO;
import org.candlepin.model.Consumer;
import org.candlepin.model.ConsumerCapability;
import org.candlepin.model.ConsumerInstalledProduct;
import org.candlepin.model.ConsumerType;
import org.candlepin.model.ConsumerTypeCurator;
import org.candlepin.model.EnvironmentCurator;
import org.candlepin.model.GuestId;
import org.candlepin.model.Owner;
import org.candlepin.model.OwnerCurator;
import org.candlepin.model.Release;
import org.candlepin.util.Util;

import java.util.Date;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Set;

/**
 * Test suite for the ConsumerArrayElementTranslator class
 */
class ConsumerArrayElementTranslatorTest extends
    AbstractTranslatorTest<Consumer, ConsumerDTOArrayElement, ConsumerArrayElementTranslator> {

    protected ConsumerTypeCurator mockConsumerTypeCurator;
    protected EnvironmentCurator mockEnvironmentCurator;
    private OwnerCurator mockOwnerCurator;

    protected ConsumerTypeTranslatorTest consumerTypeTranslatorTest = new ConsumerTypeTranslatorTest();
    protected OwnerTranslatorTest ownerTranslatorTest = new OwnerTranslatorTest();
    protected EnvironmentTranslatorTest environmentTranslatorTest = new EnvironmentTranslatorTest();
    protected ConsumerInstalledProductTranslatorTest cipTranslatorTest =
        new ConsumerInstalledProductTranslatorTest();
    protected CapabilityTranslatorTest capabilityTranslatorTest = new CapabilityTranslatorTest();
    protected HypervisorIdTranslatorTest hypervisorIdTranslatorTest = new HypervisorIdTranslatorTest();
    protected GuestIdTranslatorTest guestIdTranslatorTest = new GuestIdTranslatorTest();

    @Override
    protected ConsumerArrayElementTranslator initObjectTranslator() {
        this.consumerTypeTranslatorTest.initObjectTranslator();
        this.ownerTranslatorTest.initObjectTranslator();
        this.environmentTranslatorTest.initObjectTranslator();
        this.cipTranslatorTest.initObjectTranslator();
        this.capabilityTranslatorTest.initObjectTranslator();
        this.hypervisorIdTranslatorTest.initObjectTranslator();
        this.guestIdTranslatorTest.initObjectTranslator();

        this.mockConsumerTypeCurator = mock(ConsumerTypeCurator.class);
        this.mockEnvironmentCurator = mock(EnvironmentCurator.class);
        this.mockOwnerCurator = mock(OwnerCurator.class);

        this.translator = new ConsumerArrayElementTranslator(this.mockConsumerTypeCurator,
            this.mockOwnerCurator);

        return this.translator;
    }

    @Override
    protected void initModelTranslator(ModelTranslator modelTranslator) {
        this.consumerTypeTranslatorTest.initModelTranslator(modelTranslator);
        this.ownerTranslatorTest.initModelTranslator(modelTranslator);
        this.environmentTranslatorTest.initModelTranslator(modelTranslator);
        this.cipTranslatorTest.initModelTranslator(modelTranslator);
        this.capabilityTranslatorTest.initModelTranslator(modelTranslator);
        this.hypervisorIdTranslatorTest.initModelTranslator(modelTranslator);
        this.guestIdTranslatorTest.initModelTranslator(modelTranslator);

        modelTranslator.registerTranslator(this.translator, Consumer.class, ConsumerDTOArrayElement.class);
    }

    @Override
    protected Consumer initSourceObject() {
        ConsumerType ctype = this.consumerTypeTranslatorTest.initSourceObject();
        Owner owner = this.ownerTranslatorTest.initSourceObject();
        when(mockOwnerCurator.findOwnerById(eq(owner.getId()))).thenReturn(owner);

        Consumer consumer = new Consumer();

        consumer.setId("consumer_id");
        consumer.setUuid("consumer_uuid");
        consumer.setName("consumer_name");
        consumer.setUsername("consumer_user_name");
        consumer.setEntitlementStatus("consumer_ent_status");
        consumer.setServiceLevel("consumer_service_level");
        consumer.setRole("consumer_role");
        consumer.setUsage("consumer_usage");
        consumer.setSystemPurposeStatus("consumer_system_purpose_status");
        consumer.setServiceType("consumer_service_type");
        consumer.setReleaseVer(new Release("releaseVer"));
        consumer.setOwner(owner);
        consumer.setEntitlementCount(0L);
        consumer.setLastCheckin(new Date());
        consumer.setHypervisorId(hypervisorIdTranslatorTest.initSourceObject());
        consumer.setAutoheal(Boolean.TRUE);
        consumer.setAnnotations("test_annotations");
        consumer.setContentAccessMode("test_content_access_mode");
        consumer.setType(ctype);


        Set<String> addOns = new HashSet<>();
        for (int i = 0; i < 5; i++) {
            addOns.add("add-on-" + i);
        }
        consumer.setAddOns(addOns);

        Set<ConsumerInstalledProduct> installedProducts = new HashSet<>();
        for (int i = 0; i < 5; ++i) {
            ConsumerInstalledProduct installedProduct = cipTranslatorTest.initSourceObject();
            installedProduct.setId("installedProduct-" + i);
            installedProducts.add(installedProduct);
        }
        consumer.setInstalledProducts(installedProducts);

        Set<ConsumerCapability> capabilities = new HashSet<>();
        for (int i = 0; i < 5; ++i) {
            ConsumerCapability capability = capabilityTranslatorTest.initSourceObject();
            capability.setName("capability-" + i);
            capabilities.add(capability);
        }
        consumer.setCapabilities(capabilities);

        Set<String> contentTags = new HashSet<>();
        for (int i = 0; i < 5; ++i) {
            contentTags.add("contentTag-" + i);
        }
        consumer.setContentTags(contentTags);

        List<GuestId> guestIds = new LinkedList<>();
        for (int i = 0; i < 5; ++i) {
            GuestId guestId = guestIdTranslatorTest.initSourceObject();
            guestId.setId("guestId-" + i);
            guestIds.add(guestId);
        }
        consumer.setGuestIds(guestIds);

        when(mockConsumerTypeCurator.get(eq(ctype.getId()))).thenReturn(ctype);
        when(mockConsumerTypeCurator.getConsumerType(eq(consumer))).thenReturn(ctype);

        return consumer;
    }

    @Override
    protected ConsumerDTOArrayElement initDestinationObject() {
        // Nothing fancy to do here.
        return new ConsumerDTOArrayElement();
    }

    @Override
    protected void verifyOutput(Consumer source, ConsumerDTOArrayElement dest, boolean childrenGenerated) {

        if (source != null) {
            assertThat(dest.getId()).isEqualTo(source.getId());
            assertThat(dest.getUuid()).isEqualTo(source.getUuid());
            assertThat(dest.getName()).isEqualTo(source.getName());
            assertThat(dest.getUsername()).isEqualTo(source.getUsername());
            assertThat(dest.getEntitlementStatus()).isEqualTo(source.getEntitlementStatus());
            assertThat(dest.getServiceLevel()).isEqualTo(source.getServiceLevel());
            assertThat(dest.getRole()).isEqualTo(source.getRole());
            assertThat(dest.getUsage()).isEqualTo(source.getUsage());
            assertThat(dest.getAddOns()).isEqualTo(source.getAddOns());
            assertThat(dest.getSystemPurposeStatus()).isEqualTo(source.getSystemPurposeStatus());
            assertThat(dest.getServiceType()).isEqualTo(source.getServiceType());
            assertThat((long) dest.getEntitlementCount()).isEqualTo(source.getEntitlementCount());
            assertThat(Util.toDate(dest.getLastCheckin())).isEqualTo(source.getLastCheckin());
            assertThat(dest.getContentTags()).isEqualTo(source.getContentTags());
            assertThat(dest.getAutoheal()).isEqualTo(source.isAutoheal());
            assertThat(dest.getAnnotations()).isEqualTo(source.getAnnotations());
            assertThat(dest.getContentAccessMode()).isEqualTo(source.getContentAccessMode());

            if (childrenGenerated) {
                ConsumerType ctype = this.mockConsumerTypeCurator.getConsumerType(source);
                this.consumerTypeTranslatorTest.verifyOutput(ctype, dest.getType(), true);

                assertThat(dest.getReleaseVer().getReleaseVer()).isEqualTo(source.getReleaseVer().getReleaseVer());
                String destOwnerId = null;
                if (dest.getOwner() != null) {
                    destOwnerId = dest.getOwner().getId();
                }
                assertThat(destOwnerId).isEqualTo(source.getOwnerId());
                this.hypervisorIdTranslatorTest.verifyOutput(source.getHypervisorId(), dest.getHypervisorId(),
                    childrenGenerated);

                if (source.getInstalledProducts() != null) {
                    for (ConsumerInstalledProduct cip : source.getInstalledProducts()) {
                        for (ConsumerInstalledProductDTO cipDTO : dest.getInstalledProducts()) {
                            assertThat(cip).isNotNull();
                            assertThat(cipDTO).isNotNull();
                            this.cipTranslatorTest.verifyOutput(cip, cipDTO, childrenGenerated);
                        }
                    }
                }
                else {
                    assertThat(dest.getInstalledProducts()).isNull();
                }

                if (source.getCapabilities() != null) {
                    for (ConsumerCapability cc : source.getCapabilities()) {
                        boolean verified = false;
                        for (CapabilityDTO ccDTO : dest.getCapabilities()) {
                            assertThat(cc).isNotNull();
                            assertThat(ccDTO).isNotNull();
                            if (cc.getName().contentEquals(ccDTO.getName())) {
                                this.capabilityTranslatorTest.verifyOutput(cc, ccDTO, childrenGenerated);
                                verified = true;
                            }
                        }
                        assertThat(verified).isTrue();
                    }
                }
                else {
                    assertThat(dest.getCapabilities()).isNull();
                }

                assertThat(dest.getGuestIds()).hasSize(0);
            }
            else {
                assertThat(dest.getReleaseVer()).isNull();
                assertThat(dest.getOwner()).isNull();
                assertThat(dest.getHypervisorId()).isNull();
                assertThat(dest.getType()).isNull();
                assertThat(dest.getInstalledProducts()).isNull();
                assertThat(dest.getCapabilities()).isNull();
                assertThat(dest.getGuestIds()).isNull();
            }
        }
        else {
            assertThat(dest).isNull();
        }
    }
}
