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

import static org.apache.commons.collections4.CollectionUtils.isEmpty;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.candlepin.dto.AbstractTranslatorTest;
import org.candlepin.dto.ModelTranslator;
import org.candlepin.dto.api.server.v1.BrandingDTO;
import org.candlepin.dto.api.server.v1.CdnDTO;
import org.candlepin.dto.api.server.v1.CertificateDTO;
import org.candlepin.dto.api.server.v1.CertificateSerialDTO;
import org.candlepin.dto.api.server.v1.ContentDTO;
import org.candlepin.dto.api.server.v1.NestedOwnerDTO;
import org.candlepin.dto.api.server.v1.ProductContentDTO;
import org.candlepin.dto.api.server.v1.ProductDTO;
import org.candlepin.dto.api.server.v1.SubscriptionDTO;
import org.candlepin.dto.shim.ContentInfoTranslator;
import org.candlepin.model.Branding;
import org.candlepin.model.Cdn;
import org.candlepin.model.Certificate;
import org.candlepin.model.CertificateSerial;
import org.candlepin.model.Content;
import org.candlepin.model.Owner;
import org.candlepin.model.Pool;
import org.candlepin.model.Product;
import org.candlepin.model.ProductContent;
import org.candlepin.model.ProductCurator;
import org.candlepin.model.SubscriptionsCertificate;
import org.candlepin.service.model.ContentInfo;
import org.candlepin.test.TestUtil;
import org.candlepin.util.Util;

import org.junit.jupiter.api.Test;

import java.util.Date;


/**
 * Test suite for the PoolToSubscriptionTranslatorTest class
 */
class PoolToSubscriptionTranslatorTest extends
    AbstractTranslatorTest<Pool, SubscriptionDTO, PoolToSubscriptionTranslator> {

    ProductCurator productCurator;
    private PoolToSubscriptionTranslator translator = new PoolToSubscriptionTranslator();
    private CdnTranslatorTest cdnTest = new CdnTranslatorTest();
    private NestedOwnerTranslatorTest ownerTest = new NestedOwnerTranslatorTest();
    private ProductTranslatorTest productTest = new ProductTranslatorTest();

    @Override
    protected void initModelTranslator(ModelTranslator modelTranslator) {
        modelTranslator.registerTranslator(new BrandingTranslator(), Branding.class, BrandingDTO.class);
        modelTranslator.registerTranslator(new CdnTranslator(), Cdn.class, CdnDTO.class);
        modelTranslator.registerTranslator(
            new CertificateSerialTranslator(), CertificateSerial.class, CertificateSerialDTO.class);
        modelTranslator.registerTranslator(new ContentInfoTranslator(), ContentInfo.class, ContentDTO.class);
        modelTranslator.registerTranslator(
            new CertificateTranslator(), Certificate.class, CertificateDTO.class);
        modelTranslator.registerTranslator(
            new ContentTranslator(), Content.class, ContentDTO.class);
        modelTranslator.registerTranslator(new NestedOwnerTranslator(), Owner.class, NestedOwnerDTO.class);
        modelTranslator.registerTranslator(
            new ProductTranslator(), Product.class, ProductDTO.class);
        modelTranslator.registerTranslator(
            new ProductContentTranslator(), ProductContent.class, ProductContentDTO.class);
        modelTranslator.registerTranslator(this.translator, Pool.class, SubscriptionDTO.class);
    }

    @Override
    protected PoolToSubscriptionTranslator initObjectTranslator() {
        this.productCurator = mock(ProductCurator.class);
        this.translator = new PoolToSubscriptionTranslator();
        return this.translator;
    }

    @Override
    protected Pool initSourceObject() {
        Pool source = new Pool();

        source.setId("test_id");
        source.setSubscriptionId("sub_test_id");
        source.setOwner(this.ownerTest.initSourceObject());
        source.setProduct(this.productTest.initSourceObject());
        source.setQuantity(15L);
        source.setStartDate(new Date());
        source.setEndDate(new Date());
        source.setContractNumber("test_contact");
        source.setAccountNumber("test_acc_num");
        source.setUpdated(new Date());
        source.setCreated(new Date());
        source.setUpdated(new Date());
        source.setOrderNumber("test_order_num");
        source.setUpstreamPoolId("test_pool_id");
        source.setUpstreamEntitlementId("test_ent_id");
        source.setUpstreamConsumerId("test_cons_id");
        source.setCertificate(this.createCert());
        source.setCdn(this.cdnTest.initSourceObject());

        return source;
    }

    @Override
    protected SubscriptionDTO initDestinationObject() {
        // Nothing fancy to do here.
        return new SubscriptionDTO();
    }

    @Override
    protected void verifyOutput(
        Pool source, SubscriptionDTO dto, boolean childrenGenerated) {
        if (source != null) {
            assertThat(dto.getId()).isEqualTo(source.getSubscriptionId());
            assertThat(dto.getQuantity()).isEqualTo(source.getQuantity());
            assertThat(dto.getStartDate()).isEqualTo(Util.toDateTime(source.getStartDate()));
            assertThat(dto.getEndDate()).isEqualTo(Util.toDateTime(source.getEndDate()));
            assertThat(dto.getContractNumber()).isEqualTo(source.getContractNumber());
            assertThat(dto.getAccountNumber()).isEqualTo(source.getAccountNumber());
            assertThat(dto.getModified()).isEqualTo(Util.toDateTime(source.getUpdated()));
            assertThat(dto.getLastModified()).isEqualTo(Util.toDateTime(source.getLastModified()));
            assertThat(dto.getOrderNumber()).isEqualTo(source.getOrderNumber());
            assertThat(dto.getUpstreamPoolId()).isEqualTo(source.getUpstreamPoolId());
            assertThat(dto.getUpstreamEntitlementId()).isEqualTo(source.getUpstreamEntitlementId());
            assertThat(dto.getUpstreamConsumerId()).isEqualTo(source.getUpstreamConsumerId());
            assertThat(dto.getStacked()).isEqualTo(source.isStacked());
            assertThat(dto.getStackId()).isEqualTo(source.getStackId());
            assertThat(Util.toDate(dto.getCreated())).isEqualTo(source.getCreated());
            assertThat(Util.toDate(dto.getUpdated())).isEqualTo(source.getUpdated());

            if (childrenGenerated) {
                assertThat(source.getCertificate()).isNotNull();
                this.ownerTest.verifyOutput(source.getOwner(), dto.getOwner(), childrenGenerated);
                this.productTest.verifyOutput(source.getProduct(), dto.getProduct(), childrenGenerated);
                this.cdnTest.verifyOutput(source.getCdn(), dto.getCdn(), childrenGenerated);
            }
            else {
                assertThat(isEmpty(dto.getProvidedProducts())).isTrue();
                assertThat(isEmpty(dto.getDerivedProvidedProducts())).isTrue();
                assertThat(dto.getOwner()).isNull();
                assertThat(dto.getProduct()).isNull();
                assertThat(dto.getDerivedProduct()).isNull();
                assertThat(dto.getCertificate()).isNull();
                assertThat(dto.getCdn()).isNull();
            }
        }
        else {
            assertThat(dto).isNull();
        }
    }

    private SubscriptionsCertificate createCert() {
        SubscriptionsCertificate cert = new SubscriptionsCertificate();
        cert.setCert("HELLO");
        cert.setKey("CERT");
        return cert;
    }

    @Test
    void populateSubWithMultiplier() {
        Product product = TestUtil.createProduct("product", "Product");

        Pool pool = mock(Pool.class);

        Long quantity = 22L;
        Long multiplier = 2L;
        product.setMultiplier(multiplier);

        when(pool.getQuantity()).thenReturn(quantity);
        when(pool.getProduct()).thenReturn(product);

        SubscriptionDTO subDTO = new SubscriptionDTO();
        this.translator.populate(pool, subDTO);

        assertThat(subDTO.getQuantity()).isEqualTo((Long) (quantity / multiplier));
    }

    @Test
    void populateSubWithZeroInstanceMultiplier() {
        Product product = TestUtil.createProduct("product", "Product");

        Pool pool = mock(Pool.class);

        Long quantity = 64L;
        Long multiplier = 2L;

        product.setMultiplier(multiplier);
        product.setAttribute(Product.Attributes.INSTANCE_MULTIPLIER, "0");

        when(pool.getQuantity()).thenReturn(quantity);
        when(pool.getProduct()).thenReturn(product);

        SubscriptionDTO subDTO = new SubscriptionDTO();
        this.translator.populate(pool, subDTO);

        assertThat(subDTO.getQuantity()).isEqualTo((Long) 32L);
    }

    @Test
    void populateSubWithMultiplierAndInstanceMultiplier() {
        Product product = TestUtil.createProduct("product", "Product");

        Pool pool = mock(Pool.class);

        Long quantity = 64L;
        Long multiplier = 2L;

        product.setMultiplier(multiplier);
        product.setAttribute(Product.Attributes.INSTANCE_MULTIPLIER, "4");

        when(pool.getQuantity()).thenReturn(quantity);
        when(pool.getProduct()).thenReturn(product);

        SubscriptionDTO subDTO = new SubscriptionDTO();
        this.translator.populate(pool, subDTO);

        assertThat(subDTO.getQuantity()).isEqualTo((Long) 8L);
    }

}
