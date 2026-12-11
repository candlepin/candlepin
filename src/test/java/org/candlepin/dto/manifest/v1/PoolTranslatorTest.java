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
package org.candlepin.dto.manifest.v1;


import static org.assertj.core.api.Assertions.assertThat;

import org.candlepin.dto.AbstractTranslatorTest;
import org.candlepin.dto.ModelTranslator;
import org.candlepin.model.Branding;
import org.candlepin.model.CertificateSerial;
import org.candlepin.model.Consumer;
import org.candlepin.model.Entitlement;
import org.candlepin.model.Pool;
import org.candlepin.model.Product;
import org.candlepin.model.SourceStack;
import org.candlepin.model.SourceSubscription;
import org.candlepin.model.SubscriptionsCertificate;

import java.util.Arrays;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;


/**
 * Test suite for the PoolTranslator (manifest import/export) class.
 */
class PoolTranslatorTest extends AbstractTranslatorTest<Pool, PoolDTO, PoolTranslator> {

    protected PoolTranslator translator = new PoolTranslator();

    // Using EntitlementTranslator instead of EntitlementTranslatorTest to avoid StackOverflow issues
    // caused by bidirectional reference between Pool and Entitlement.
    private EntitlementTranslator entitlementTranslator = new EntitlementTranslator();
    private ProductTranslatorTest productTranslatorTest = new ProductTranslatorTest();
    private OwnerTranslatorTest ownerTranslatorTest = new OwnerTranslatorTest();
    private BrandingTranslatorTest brandingTranslatorTest = new BrandingTranslatorTest();
    private CertificateTranslatorTest certificateTranslatorTest = new CertificateTranslatorTest();

    @Override
    protected void initModelTranslator(ModelTranslator modelTranslator) {
        this.productTranslatorTest.initModelTranslator(modelTranslator);
        this.ownerTranslatorTest.initModelTranslator(modelTranslator);
        this.brandingTranslatorTest.initModelTranslator(modelTranslator);
        this.certificateTranslatorTest.initModelTranslator(modelTranslator);

        modelTranslator.registerTranslator(this.translator, Pool.class, PoolDTO.class);
        modelTranslator.registerTranslator(this.entitlementTranslator,
            Entitlement.class, EntitlementDTO.class);
    }

    @Override
    protected PoolTranslator initObjectTranslator() {
        return this.translator;
    }

    private Product generateProduct(String prefix, int id) {
        return new Product()
            .setId(prefix + "-id-" + id)
            .setName(prefix + "-name-" + id)
            .setAttribute(prefix + "-attrib" + id + "-key", prefix + "-attrb" + id + "-value")
            .setAttribute(prefix + "-attrib" + id + "-key", prefix + "-attrb" + id + "-value")
            .setAttribute(prefix + "-attrib" + id + "-key", prefix + "-attrb" + id + "-value");
    }

    @Override
    protected Pool initSourceObject() {
        Pool source = new Pool();
        source.setId("pool-id");

        source.setOwner(this.ownerTranslatorTest.initSourceObject());

        Product mktProduct = this.generateProduct("mkt_product", 1);
        Product engProduct1 = this.generateProduct("eng_product", 1);
        Product engProduct2 = this.generateProduct("eng_product", 2);
        Product engProduct3 = this.generateProduct("eng_product", 3);

        Product derProduct = this.generateProduct("derived_product", 1);
        Product derEngProduct1 = this.generateProduct("derived_eng_prod", 1);
        Product derEngProduct2 = this.generateProduct("derived_eng_prod", 2);
        Product derEngProduct3 = this.generateProduct("derived_eng_prod", 3);

        mktProduct.setDerivedProduct(derProduct);
        mktProduct.setProvidedProducts(Arrays.asList(engProduct1, engProduct2, engProduct3));
        derProduct.setProvidedProducts(Arrays.asList(derEngProduct1, derEngProduct2, derEngProduct3));

        source.setProduct(mktProduct);

        Entitlement entitlement = new Entitlement();
        entitlement.setId("ent-id");
        source.setSourceEntitlement(entitlement);

        SubscriptionsCertificate subCert = new SubscriptionsCertificate();
        subCert.setId("cert-id");
        subCert.setKey("cert-key");
        subCert.setCert("cert-cert");
        subCert.setSerial(new CertificateSerial());
        source.setCertificate(subCert);

        SourceSubscription sourceSubscription = new SourceSubscription();
        sourceSubscription.setId("source-sub-id-1");
        sourceSubscription.setSubscriptionId("source-sub-subscription-id-1");
        sourceSubscription.setSubscriptionSubKey("source-sub-subscription-sub-key-1");
        source.setSourceSubscription(sourceSubscription);

        source.setActiveSubscription(true);

        source.setQuantity(1L);
        source.setStartDate(new Date());
        source.setEndDate(new Date());

        Map<String, String> attributes = new HashMap<>();
        attributes.put(Pool.Attributes.SOURCE_POOL_ID, "true");
        source.setAttributes(attributes);

        source.setRestrictedToUsername("restricted-to-username-value");
        source.setContractNumber("333");
        source.setAccountNumber("444");
        source.setOrderNumber("555");
        source.setConsumed(6L);
        source.setExported(7L);

        Map<String, String> calculatedAttributes = new HashMap<>();
        calculatedAttributes.put("calc-attribute-key-3", "calc-attribute-value-3");
        calculatedAttributes.put("calc-attribute-key-4", "calc-attribute-value-4");
        source.setCalculatedAttributes(calculatedAttributes);

        source.setUpstreamPoolId("upstream-pool-id-2");
        source.setUpstreamEntitlementId("upstream-entitlement-id-2");
        source.setUpstreamConsumerId("upstream-consumer-id-2");

        Consumer sourceConsumer = new Consumer();
        sourceConsumer.setUuid("source-consumer-uuid");

        SourceStack sourceStack = new SourceStack();
        sourceStack.setSourceStackId("source-stack-source-stack-id-1");
        sourceStack.setId("source-stack-id-1");
        sourceStack.setSourceConsumer(sourceConsumer);
        source.setSourceStack(sourceStack);

        return source;
    }

    @Override
    protected PoolDTO initDestinationObject() {
        return new PoolDTO();
    }

    @Override
    @SuppressWarnings("MethodLength")
    protected void verifyOutput(Pool source, PoolDTO dest, boolean childrenGenerated) {
        if (source != null) {
            assertThat(dest.getId()).isEqualTo(source.getId());
            assertThat(dest.getType()).isEqualTo(source.getType().toString());
            assertThat(dest.isActiveSubscription()).isEqualTo(source.getActiveSubscription());
            assertThat(dest.getQuantity()).isEqualTo(source.getQuantity());
            assertThat(dest.getStartDate()).isEqualTo(source.getStartDate());
            assertThat(dest.getEndDate()).isEqualTo(source.getEndDate());
            assertThat(dest.getAttributes()).containsExactlyInAnyOrderEntriesOf(source.getAttributes());
            assertThat(dest.getRestrictedToUsername()).isEqualTo(source.getRestrictedToUsername());
            assertThat(dest.getContractNumber()).isEqualTo(source.getContractNumber());
            assertThat(dest.getAccountNumber()).isEqualTo(source.getAccountNumber());
            assertThat(dest.getOrderNumber()).isEqualTo(source.getOrderNumber());
            assertThat(dest.getConsumed()).isEqualTo(source.getConsumed());
            assertThat(dest.getExported()).isEqualTo(source.getExported());
            assertThat(dest.getCalculatedAttributes()).containsExactlyInAnyOrderEntriesOf(source.getCalculatedAttributes());
            assertThat(dest.getUpstreamPoolId()).isEqualTo(source.getUpstreamPoolId());
            assertThat(dest.getUpstreamEntitlementId()).isEqualTo(source.getUpstreamEntitlementId());
            assertThat(dest.getUpstreamConsumerId()).isEqualTo(source.getUpstreamConsumerId());
            assertThat(dest.getStackId()).isEqualTo(source.getStackId());
            assertThat(dest.isStacked()).isEqualTo(source.isStacked());
            assertThat(dest.getSourceStackId()).isEqualTo(source.getSourceStackId());
            assertThat(dest.getSubscriptionSubKey()).isEqualTo(source.getSubscriptionSubKey());
            assertThat(dest.getSubscriptionId()).isEqualTo(source.getSubscriptionId());

            // Check data originating from the product
            Product srcProduct = source.getProduct();
            Product srcDerived = null;

            if (srcProduct != null) {
                assertThat(dest.getProductId()).isEqualTo(srcProduct.getId());
                assertThat(dest.getProductName()).isEqualTo(srcProduct.getName());
                assertThat(dest.getProductAttributes()).containsExactlyInAnyOrderEntriesOf(srcProduct.getAttributes());

                verifyProductCollection(srcProduct.getProvidedProducts(), dest.getProvidedProducts());

                srcDerived = srcProduct.getDerivedProduct();
            }
            else {
                assertThat(dest.getProductId()).isNull();
                assertThat(dest.getProductName()).isNull();
                assertThat(dest.getProductAttributes()).isNull();

                verifyProductCollection(null, dest.getProvidedProducts());
            }

            if (srcDerived != null) {
                assertThat(dest.getDerivedProductId()).isEqualTo(srcDerived.getId());
                assertThat(dest.getDerivedProductName()).isEqualTo(srcDerived.getName());
                assertThat(dest.getDerivedProductAttributes()).containsExactlyInAnyOrderEntriesOf(srcDerived.getAttributes());

                verifyProductCollection(srcDerived.getProvidedProducts(), dest.getDerivedProvidedProducts());
            }
            else {
                assertThat(dest.getDerivedProductId()).isNull();
                assertThat(dest.getDerivedProductName()).isNull();
                assertThat(dest.getDerivedProductAttributes()).isNull();

                verifyProductCollection(null, dest.getDerivedProvidedProducts());
            }

            // Validate other children that require the model translator
            if (childrenGenerated) {
                this.ownerTranslatorTest
                    .verifyOutput(source.getOwner(), dest.getOwner(), true);

                this.certificateTranslatorTest
                    .verifyOutput(source.getCertificate(), dest.getCertificate(), true);

                // Source entitlements
                Entitlement srcSourceEntitlement = source.getSourceEntitlement();
                if (srcSourceEntitlement != null) {
                    assertThat(dest.getSourceEntitlement()).isNotNull();
                    assertThat(dest.getSourceEntitlement().getId()).isEqualTo(srcSourceEntitlement.getId());
                }
                else {
                    assertThat(dest.getSourceEntitlement()).isNull();
                }

                // Check branding
                if (srcProduct != null && srcProduct.getBranding() != null) {
                    int matched = 0;

                    for (Branding brandingSource : srcProduct.getBranding()) {
                        for (BrandingDTO brandingDTO : dest.getBranding()) {

                            assertThat(brandingDTO).isNotNull();
                            assertThat(brandingDTO.getProductId()).isNotNull();

                            if (brandingDTO.getProductId().equals(brandingSource.getProductId())) {
                                this.brandingTranslatorTest.verifyOutput(brandingSource, brandingDTO, true);
                                ++matched;
                            }
                        }
                    }

                    assertThat(matched).isEqualTo(srcProduct.getBranding().size());
                }
                else {
                    assertThat(dest.getBranding()).isNull();
                }
            }
            else {
                assertThat(dest.getOwner()).isNull();
                assertThat(dest.getSourceEntitlement()).isNull();
                assertThat(dest.getBranding()).isNull();
                assertThat(dest.getCertificate()).isNull();
            }
        }
        else {
            assertThat(dest).isNull();
        }
    }

    /**
     * Verifies that collections of products have been properly translated into collections of DTOs.
     *
     * @param source
     *  the source collection of untranslated products
     *
     * @param output
     *  the output collection of translated products
     */
    private static void verifyProductCollection(Collection<Product> source,
        Collection<PoolDTO.ProvidedProductDTO> output) {

        if (source != null) {
            Map<String, Product> srcProductMap = source.stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));

            Map<String, PoolDTO.ProvidedProductDTO> outProductMap = output.stream()
                .collect(Collectors.toMap(PoolDTO.ProvidedProductDTO::getProductId, Function.identity()));

            assertThat(outProductMap.keySet()).isEqualTo(srcProductMap.keySet());

            for (String id : srcProductMap.keySet()) {
                Product srcProduct = srcProductMap.get(id);
                PoolDTO.ProvidedProductDTO outProduct = outProductMap.get(id);

                assertThat(srcProduct).isNotNull();
                assertThat(outProduct).isNotNull();

                assertThat(outProduct.getProductId()).isEqualTo(srcProduct.getId());
                assertThat(outProduct.getProductName()).isEqualTo(srcProduct.getName());
            }
        }
        else {
            assertThat(output).isNull();
        }
    }
}
