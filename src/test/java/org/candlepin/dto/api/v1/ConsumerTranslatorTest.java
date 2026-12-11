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
import org.candlepin.dto.api.server.v1.ConsumerActivationKeyDTO;
import org.candlepin.dto.api.server.v1.ConsumerDTO;
import org.candlepin.dto.api.server.v1.ConsumerInstalledProductDTO;
import org.candlepin.dto.api.server.v1.CryptographicCapabilitiesDTO;
import org.candlepin.dto.api.server.v1.EnvironmentDTO;
import org.candlepin.model.Consumer;
import org.candlepin.model.ConsumerActivationKey;
import org.candlepin.model.ConsumerCapability;
import org.candlepin.model.ConsumerInstalledProduct;
import org.candlepin.model.ConsumerType;
import org.candlepin.model.ConsumerTypeCurator;
import org.candlepin.model.Environment;
import org.candlepin.model.EnvironmentCurator;
import org.candlepin.model.GuestId;
import org.candlepin.model.IdentityCertificate;
import org.candlepin.model.Owner;
import org.candlepin.model.OwnerCurator;
import org.candlepin.model.Release;
import org.candlepin.util.Util;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Test suite for the ConsumerTranslator class
 */
class ConsumerTranslatorTest extends
    AbstractTranslatorTest<Consumer, ConsumerDTO, ConsumerTranslator> {

    protected ConsumerTypeCurator mockConsumerTypeCurator;
    protected EnvironmentCurator mockEnvironmentCurator;
    private OwnerCurator mockOwnerCurator;

    protected CertificateTranslatorTest certificateTranslatorTest = new CertificateTranslatorTest();
    protected ConsumerTypeTranslatorTest consumerTypeTranslatorTest = new ConsumerTypeTranslatorTest();
    protected OwnerTranslatorTest ownerTranslatorTest = new OwnerTranslatorTest();
    protected EnvironmentTranslatorTest environmentTranslatorTest = new EnvironmentTranslatorTest();
    protected ConsumerInstalledProductTranslatorTest cipTranslatorTest =
        new ConsumerInstalledProductTranslatorTest();
    protected CapabilityTranslatorTest capabilityTranslatorTest = new CapabilityTranslatorTest();
    protected HypervisorIdTranslatorTest hypervisorIdTranslatorTest = new HypervisorIdTranslatorTest();
    protected GuestIdTranslatorTest guestIdTranslatorTest = new GuestIdTranslatorTest();

    @Override
    protected ConsumerTranslator initObjectTranslator() {
        this.certificateTranslatorTest.initObjectTranslator();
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

        this.translator = new ConsumerTranslator(this.mockConsumerTypeCurator, this.mockEnvironmentCurator,
            this.mockOwnerCurator);

        return this.translator;
    }

    @Override
    protected void initModelTranslator(ModelTranslator modelTranslator) {
        this.certificateTranslatorTest.initModelTranslator(modelTranslator);
        this.consumerTypeTranslatorTest.initModelTranslator(modelTranslator);
        this.ownerTranslatorTest.initModelTranslator(modelTranslator);
        this.environmentTranslatorTest.initModelTranslator(modelTranslator);
        this.cipTranslatorTest.initModelTranslator(modelTranslator);
        this.capabilityTranslatorTest.initModelTranslator(modelTranslator);
        this.hypervisorIdTranslatorTest.initModelTranslator(modelTranslator);
        this.guestIdTranslatorTest.initModelTranslator(modelTranslator);

        modelTranslator.registerTranslator(this.translator, Consumer.class, ConsumerDTO.class);
    }

    @Override
    protected Consumer initSourceObject() {
        ConsumerType ctype = this.consumerTypeTranslatorTest.initSourceObject();
        Environment environment1 = this.environmentTranslatorTest.initSourceObject();
        environment1.setId("env-1");
        environment1.setName("env-name-1");
        Environment environment2 = this.environmentTranslatorTest.initSourceObject();
        environment2.setId("env-2");
        environment2.setName("env-name-2");
        List<Environment> environments = Arrays.asList(environment1, environment2);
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
        consumer.addEnvironment(environment1);
        consumer.addEnvironment(environment2);
        consumer.setEntitlementCount(0L);
        consumer.setLastCheckin(new Date());
        consumer.setHypervisorId(hypervisorIdTranslatorTest.initSourceObject());
        consumer.setAutoheal(Boolean.TRUE);
        consumer.setAnnotations("test_annotations");
        consumer.setContentAccessMode("test_content_access_mode");
        consumer.setIdCert((IdentityCertificate) this.certificateTranslatorTest.initSourceObject());
        consumer.setType(ctype);
        consumer.setSupportedKeyAlgorithmOids(List.of("1", "2", "3"));
        consumer.setSupportedSignatureAlgorithmOids(List.of("4", "5", "6"));

        Map<String, String> facts = new HashMap<>();
        for (int i = 0; i < 5; ++i) {
            facts.put("fact-" + i, "value-" + i);
        }
        consumer.setFacts(facts);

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

        Set<ConsumerActivationKey> keys = new HashSet<>();
        for (int i = 0; i < 5; ++i) {
            keys.add(new ConsumerActivationKey("keyId" + i, "keyName" + i));
        }
        consumer.setActivationKeys(keys);

        when(mockConsumerTypeCurator.get(eq(ctype.getId()))).thenReturn(ctype);
        when(mockConsumerTypeCurator.getConsumerType(eq(consumer))).thenReturn(ctype);

        when(mockEnvironmentCurator.get(eq(environment1.getId()))).thenReturn(environment1);
        when(mockEnvironmentCurator.get(eq(environment2.getId()))).thenReturn(environment2);
        when(mockEnvironmentCurator.getConsumerEnvironments(eq(consumer))).thenReturn(environments);

        return consumer;
    }

    @Override
    protected ConsumerDTO initDestinationObject() {
        // Nothing fancy to do here.
        return new ConsumerDTO();
    }

    @Override
    @SuppressWarnings("checkstyle:methodlength")
    protected void verifyOutput(Consumer source, ConsumerDTO dest, boolean childrenGenerated) {

        if (source != null) {
            assertThat(dest.getId()).isEqualTo(source.getId());
            assertThat(dest.getUuid()).isEqualTo(source.getUuid());
            assertThat(dest.getName()).isEqualTo(source.getName());
            assertThat(dest.getUsername()).isEqualTo(source.getUsername());
            assertThat(dest.getEntitlementStatus()).isEqualTo(source.getEntitlementStatus());
            assertThat(dest.getServiceLevel()).isEqualTo(source.getServiceLevel());
            assertThat(dest.getRole()).isEqualTo(source.getRole());
            assertThat(dest.getUsage()).isEqualTo(source.getUsage());
            assertThat(dest.getAddOns()).hasSameElementsAs(source.getAddOns());
            assertThat(dest.getSystemPurposeStatus()).isEqualTo(source.getSystemPurposeStatus());
            assertThat(dest.getServiceType()).isEqualTo(source.getServiceType());
            assertThat((long) dest.getEntitlementCount()).isEqualTo(source.getEntitlementCount());
            assertThat(dest.getFacts()).containsExactlyInAnyOrderEntriesOf(source.getFacts());
            assertThat(Util.toDate(dest.getLastCheckin())).isEqualTo(source.getLastCheckin());
            assertThat(dest.getContentTags()).hasSameElementsAs(source.getContentTags());
            assertThat(dest.getAutoheal()).isEqualTo(source.isAutoheal());
            assertThat(dest.getAnnotations()).isEqualTo(source.getAnnotations());
            assertThat(dest.getContentAccessMode()).isEqualTo(source.getContentAccessMode());

            if (childrenGenerated) {
                ConsumerType ctype = this.mockConsumerTypeCurator.getConsumerType(source);
                this.consumerTypeTranslatorTest.verifyOutput(ctype, dest.getType(), true);

                List<Environment> srcEnvironments = mockEnvironmentCurator.getConsumerEnvironments(source);
                List<EnvironmentDTO> destEnvironments = dest.getEnvironments();

                if (srcEnvironments != null && destEnvironments != null) {

                    assertThat(dest.getEnvironments()).hasSize(srcEnvironments.size());

                    for (int i = 0; i < srcEnvironments.size(); i++) {

                        Environment srcEnvironment = srcEnvironments.get(i);
                        EnvironmentDTO destEnvironmentDTO = destEnvironments.get(i);

                        assertThat(srcEnvironment).isNotNull();
                        assertThat(destEnvironmentDTO).isNotNull();

                        this.environmentTranslatorTest.verifyOutput(srcEnvironment, destEnvironmentDTO, true);
                    }

                    // Priority ordered environment names
                    assertThat(destEnvironments.stream()
                        .map(EnvironmentDTO::getName)
                        .collect(Collectors.joining(","))).isEqualTo(dest.getEnvironment().getName());
                }
                else {
                    assertThat(dest.getEnvironments()).isNull();
                }

                assertThat(dest.getReleaseVer().getReleaseVer()).isEqualTo(source.getReleaseVer().getReleaseVer());
                String destOwnerId = null;
                if (dest.getOwner() != null) {
                    destOwnerId = dest.getOwner().getId();
                }
                assertThat(destOwnerId).isEqualTo(source.getOwnerId());
                this.hypervisorIdTranslatorTest.verifyOutput(source.getHypervisorId(), dest.getHypervisorId(),
                    childrenGenerated);

                this.certificateTranslatorTest.verifyOutput(source.getIdCert(),
                    dest.getIdCert(), true);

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

                // crypto capabilities
                CryptographicCapabilitiesDTO cryptoCapabilities = dest.getCryptographicCapabilities();
                assertThat(cryptoCapabilities).isNotNull();

                assertThat(cryptoCapabilities.getKeyAlgorithms())
                    .containsExactlyInAnyOrderElementsOf(source.getSupportedKeyAlgorithmOids());

                assertThat(cryptoCapabilities.getSignatureAlgorithms())
                    .containsExactlyInAnyOrderElementsOf(source.getSupportedSignatureAlgorithmOids());

                // activation keys
                if (source.getActivationKeys() != null) {
                    for (ConsumerActivationKey key : source.getActivationKeys()) {
                        for (ConsumerActivationKeyDTO keyDTO : dest.getActivationKeys()) {

                            if (key.getActivationKeyId().equals(keyDTO.getActivationKeyId())) {
                                assertThat(keyDTO.getActivationKeyName()).isEqualTo(key.getActivationKeyName());
                            }
                        }
                    }
                }
                else {
                    assertThat(dest.getActivationKeys()).isNull();
                }

                assertThat(dest.getGuestIds()).hasSize(0);
            }
            else {
                assertThat(dest.getReleaseVer()).isNull();
                assertThat(dest.getOwner()).isNull();
                assertThat(dest.getEnvironments()).isNull();
                assertThat(dest.getHypervisorId()).isNull();
                assertThat(dest.getType()).isNull();
                assertThat(dest.getIdCert()).isNull();
                assertThat(dest.getInstalledProducts()).isNull();
                assertThat(dest.getCapabilities()).isNull();
                assertThat(dest.getGuestIds()).isNull();
                assertThat(dest.getActivationKeys()).isNull();
                assertThat(dest.getCryptographicCapabilities()).isNull();
            }
        }
        else {
            assertThat(dest).isNull();
        }
    }

    // Crypto capabilities are a tad weird, in the sense that internally they are a secondary object, and they
    // don't have a direct 1:1 ruleset for population. These will require explicit testing to validate.

    @Test
    void cryptoCapabilitiesAreOmittedWhenSupportedAlgorithmsAreAbsent() {
        Consumer consumer = new Consumer()
            .setSupportedKeyAlgorithmOids(null)
            .setSupportedSignatureAlgorithmOids(null);

        ConsumerDTO output = this.modelTranslator.translate(consumer, ConsumerDTO.class);

        assertThat(output)
            .isNotNull()
            .returns(null, ConsumerDTO::getCryptographicCapabilities);
    }

    @Test
    void cryptoCapabilitiesArePopulatedWhenKeyAlgorithmsArePresent() {
        List<String> algorithmOids = List.of("1", "2", "3");

        Consumer consumer = new Consumer()
            .setSupportedKeyAlgorithmOids(algorithmOids)
            .setSupportedSignatureAlgorithmOids(null);

        ConsumerDTO output = this.modelTranslator.translate(consumer, ConsumerDTO.class);

        assertThat(output)
            .isNotNull()
            .doesNotReturn(null, ConsumerDTO::getCryptographicCapabilities);

        CryptographicCapabilitiesDTO capabilities = output.getCryptographicCapabilities();

        assertThat(capabilities.getKeyAlgorithms())
            .containsExactlyInAnyOrderElementsOf(algorithmOids);

        assertThat(capabilities.getSignatureAlgorithms()).isNull();
    }

    @Test
    void cryptoCapabilitiesArePopulatedWhenSignatureAlgorithmsArePresent() {
        List<String> algorithmOids = List.of("1", "2", "3");

        Consumer consumer = new Consumer()
            .setSupportedKeyAlgorithmOids(null)
            .setSupportedSignatureAlgorithmOids(algorithmOids);

        ConsumerDTO output = this.modelTranslator.translate(consumer, ConsumerDTO.class);

        assertThat(output)
            .isNotNull()
            .doesNotReturn(null, ConsumerDTO::getCryptographicCapabilities);

        CryptographicCapabilitiesDTO capabilities = output.getCryptographicCapabilities();

        assertThat(capabilities.getKeyAlgorithms()).isNull();

        assertThat(capabilities.getSignatureAlgorithms())
            .containsExactlyInAnyOrderElementsOf(algorithmOids);
    }

    @Test
    void cryptoCapabilitiesArePopulatedWhenAllAlgorithmSetsArePresent() {
        List<String> keyAlgorithmOids = List.of("1", "2", "3");
        List<String> sigAlgorithmOids = List.of("4", "5", "6");

        Consumer consumer = new Consumer()
            .setSupportedKeyAlgorithmOids(keyAlgorithmOids)
            .setSupportedSignatureAlgorithmOids(sigAlgorithmOids);

        ConsumerDTO output = this.modelTranslator.translate(consumer, ConsumerDTO.class);

        assertThat(output)
            .isNotNull()
            .doesNotReturn(null, ConsumerDTO::getCryptographicCapabilities);

        CryptographicCapabilitiesDTO capabilities = output.getCryptographicCapabilities();

        assertThat(capabilities.getKeyAlgorithms())
            .containsExactlyInAnyOrderElementsOf(keyAlgorithmOids);

        assertThat(capabilities.getSignatureAlgorithms())
            .containsExactlyInAnyOrderElementsOf(sigAlgorithmOids);
    }
}
