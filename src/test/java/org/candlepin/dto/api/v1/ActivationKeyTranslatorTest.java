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

import org.candlepin.dto.AbstractTranslatorTest;
import org.candlepin.dto.ModelTranslator;
import org.candlepin.dto.api.server.v1.ActivationKeyDTO;
import org.candlepin.dto.api.server.v1.ActivationKeyPoolDTO;
import org.candlepin.dto.api.server.v1.ActivationKeyProductDTO;
import org.candlepin.dto.api.server.v1.ContentOverrideDTO;
import org.candlepin.dto.api.server.v1.ReleaseVerDTO;
import org.candlepin.model.ContentOverride;
import org.candlepin.model.Pool;
import org.candlepin.model.Product;
import org.candlepin.model.Release;
import org.candlepin.model.activationkeys.ActivationKey;
import org.candlepin.model.activationkeys.ActivationKeyContentOverride;
import org.candlepin.model.activationkeys.ActivationKeyPool;

import org.apache.commons.lang3.builder.EqualsBuilder;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;


/**
 * Test suite for the ActivationKeyTranslator class
 */
class ActivationKeyTranslatorTest extends
    AbstractTranslatorTest<ActivationKey, ActivationKeyDTO, ActivationKeyTranslator> {

    protected NestedOwnerTranslatorTest nestedOwnerTranslatorTest = new NestedOwnerTranslatorTest();
    protected ContentOverrideTranslatorTest overrideTranslatorTest = new ContentOverrideTranslatorTest();

    @Override
    protected ActivationKeyTranslator initObjectTranslator() {
        this.nestedOwnerTranslatorTest.initObjectTranslator();
        this.overrideTranslatorTest.initObjectTranslator();

        this.translator = new ActivationKeyTranslator();
        return this.translator;
    }

    @Override
    protected void initModelTranslator(ModelTranslator modelTranslator) {
        this.nestedOwnerTranslatorTest.initModelTranslator(modelTranslator);
        this.overrideTranslatorTest.initModelTranslator(modelTranslator);

        modelTranslator.registerTranslator(this.translator, ActivationKey.class, ActivationKeyDTO.class);
    }

    @Override
    protected ActivationKey initSourceObject() {
        ActivationKey source = new ActivationKey();
        source.setId("key-id");
        source.setName("key-name");
        source.setDescription("key-description");
        source.setOwner(this.nestedOwnerTranslatorTest.initSourceObject());
        source.setReleaseVer(new Release("key-release-ver"));
        source.setServiceLevel("key-service-level");
        source.setAutoAttach(true);

        Set<ActivationKeyContentOverride> overrides = new HashSet<>();

        for (int i = 0; i < 3; ++i) {
            Product product = new Product();
            product.setId("test_prod-" + i);

            Pool pool = new Pool();
            pool.setId("test_pool-" + i);

            ActivationKeyContentOverride override = new ActivationKeyContentOverride();
            override.setKey(source);
            override.setContentLabel("test_content_label-" + i);
            override.setName("test_name-" + i);
            override.setValue("test_value-" + i);

            source.addProduct(product);
            source.addPool(pool, 1L);
            overrides.add(override);
        }

        source.setContentOverrides(overrides);

        return source;
    }

    @Override
    protected ActivationKeyDTO initDestinationObject() {
        return new ActivationKeyDTO();
    }

    @Override
    protected void verifyOutput(ActivationKey source, ActivationKeyDTO dest, boolean childrenGenerated) {
        if (source != null) {
            assertThat(dest.getId()).isEqualTo(source.getId());
            assertThat(dest.getName()).isEqualTo(source.getName());
            assertThat(dest.getDescription()).isEqualTo(source.getDescription());
            assertThat(dest.getServiceLevel()).isEqualTo(source.getServiceLevel());
            assertThat(dest.getAutoAttach()).isEqualTo(source.isAutoAttach());

            // Check product IDs
            Collection<String> productIds = source.getProductIds();
            Collection<ActivationKeyProductDTO> productDTOs = dest.getProducts();

            if (productIds != null) {
                assertThat(productDTOs).isNotNull();
                assertThat(productDTOs).hasSize(productIds.size());

                Set<String> dtoProductIds = productDTOs.stream()
                    .map(ActivationKeyProductDTO::getProductId)
                    .collect(Collectors.toSet());

                for (String pid : productIds) {
                    assertThat(pid).isNotNull();
                    assertThat(dtoProductIds).contains(pid);
                }
            }
            else {
                assertThat(productDTOs).isNull();
            }

            // Check release version
            Release releaseSource = source.getReleaseVer();
            ReleaseVerDTO releaseDestination = dest.getReleaseVer();

            if (releaseSource != null && releaseDestination != null) {
                assertThat(releaseDestination.getReleaseVer()).isEqualTo(releaseSource.getReleaseVer());
            }
            else {
                assertThat(releaseDestination).isNull();
            }

            if (source.getPools() != null) {
                for (ActivationKeyPool akPool : source.getPools()) {
                    for (ActivationKeyPoolDTO akPoolDto : dest.getPools()) {

                        assertThat(akPoolDto).isNotNull();

                        if (akPoolDto.getPoolId().equals(akPool.getId())) {
                            assertThat(akPoolDto.getQuantity()).isEqualTo(akPool.getQuantity());
                        }
                    }
                }
            }
            else {
                assertThat(dest.getPools()).isNull();
            }

            // Check nested DTOs
            if (childrenGenerated) {
                this.nestedOwnerTranslatorTest.verifyOutput(source.getOwner(), dest.getOwner(), true);

                // Check content overrides
                Collection<? extends ContentOverride> overrides = source.getContentOverrides();
                Collection<ContentOverrideDTO> overrideDTOs = dest.getContentOverrides();

                if (overrides != null) {
                    int matches = 0;
                    assertThat(overrideDTOs).isNotNull();
                    assertThat(overrideDTOs).hasSize(overrides.size());

                    for (ContentOverride override : overrides) {
                        assertThat(override).isNotNull();

                        for (ContentOverrideDTO odto : overrideDTOs) {
                            assertThat(odto).isNotNull();

                            EqualsBuilder builder = new EqualsBuilder()
                                .append(override.getContentLabel(), odto.getContentLabel())
                                .append(override.getName(), odto.getName());

                            if (builder.isEquals()) {
                                this.overrideTranslatorTest.verifyOutput(override, odto, true);
                                ++matches;
                            }
                        }
                    }

                    assertThat(matches).isEqualTo(overrides.size());
                }
                else {
                    assertThat(overrideDTOs).isNull();
                }
            }
            else {
                assertThat(dest.getOwner()).isNull();
            }
        }
        else {
            assertThat(dest).isNull();
        }
    }
}
