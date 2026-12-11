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
package org.candlepin.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.candlepin.async.JobException;
import org.candlepin.async.JobManager;
import org.candlepin.async.tasks.RevokeEntitlementsJob.RevokeEntitlementsJobConfig;
import org.candlepin.audit.EventSink;
import org.candlepin.exceptions.IseException;
import org.candlepin.model.AbstractHibernateObject;
import org.candlepin.model.AnonymousCloudConsumerCurator;
import org.candlepin.model.CertificateSerial;
import org.candlepin.model.CertificateSerialCurator;
import org.candlepin.model.Consumer;
import org.candlepin.model.ConsumerCapability;
import org.candlepin.model.ConsumerCurator;
import org.candlepin.model.ConsumerType;
import org.candlepin.model.ConsumerTypeCurator;
import org.candlepin.model.Content;
import org.candlepin.model.ContentAccessCertificateCurator;
import org.candlepin.model.Owner;
import org.candlepin.model.OwnerCurator;
import org.candlepin.model.Pool;
import org.candlepin.model.Product;
import org.candlepin.model.SCACertificate;
import org.candlepin.test.TestUtil;
import org.candlepin.util.Util;
import org.candlepin.util.X509V3ExtensionUtil;

import com.google.inject.Provider;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.invocation.InvocationOnMock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.mockito.stubbing.Answer;
import org.xnap.commons.i18n.I18n;

import java.security.KeyPair;
import java.util.Date;
import java.util.Set;

import jakarta.persistence.EntityManager;


@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ContentAccessManagerTest {

    private static KeyPair testingKeyPair;

    @Mock
    private EventSink mockEventSink;
    @Mock
    private CertificateSerialCurator mockCertSerialCurator;
    @Mock
    private ConsumerCurator mockConsumerCurator;
    @Mock
    private ConsumerTypeCurator mockConsumerTypeCurator;
    @Mock
    private ContentAccessCertificateCurator mockContentAccessCertCurator;
    @Mock
    private OwnerCurator mockOwnerCurator;
    @Mock
    private AnonymousCloudConsumerCurator mockAnonCloudConsumerCurator;
    @Mock
    private JobManager jobManager;
    @Mock
    private I18n i18n;

    private Provider<EventSink> eventSinkProvider;

    private final String entitlementMode = ContentAccessMode.ENTITLEMENT.toDatabaseValue();
    private final String orgEnvironmentMode = ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue();

    @BeforeEach
    void setup() throws Exception {
        // FIXME: This mess of mocks is why we should not be using mocks in this way. We should be
        // using a test database framework and our actual curators and objects.

        eventSinkProvider = () -> mockEventSink;

        doAnswer(new PersistSimulator<>()).when(this.mockOwnerCurator).merge(any(Owner.class));
        doAnswer(new PersistSimulator<>()).when(this.mockConsumerCurator).merge(any(Consumer.class));
        doAnswer(new PersistSimulator<>()).when(this.mockContentAccessCertCurator)
            .create(any(SCACertificate.class));

        doAnswer(iom -> {
            CertificateSerial serial = iom.getArgument(0);

            if (serial != null) {
                serial.setId(Util.generateUniqueLong());
            }

            return serial;
        }).when(this.mockCertSerialCurator).create(any(CertificateSerial.class));

        EntityManager entityManager = mock(EntityManager.class);
        TestUtil.mockTransactionalFunctionality(entityManager, this.mockConsumerCurator,
            this.mockAnonCloudConsumerCurator);
    }

    public static class PersistSimulator<T extends AbstractHibernateObject> implements Answer<T> {
        public T answer(InvocationOnMock iom) {
            T obj = iom.getArgument(0);

            if (obj != null) {
                Date now = new Date();

                if (obj.getCreated() == null) {
                    obj.setCreated(now);
                }

                obj.setUpdated(now);
            }

            return obj;
        }
    }

    private ContentAccessManager createManager() {
        return new ContentAccessManager(this.mockContentAccessCertCurator, this.mockOwnerCurator,
            this.mockConsumerCurator, this.eventSinkProvider, this.jobManager, this.i18n);
    }

    private Owner mockOwner() {
        Owner owner = new Owner()
            .setId("test_owner")
            .setKey("test_owner")
            .setContentAccessModeList(entitlementMode + "," + orgEnvironmentMode)
            .setContentAccessMode(orgEnvironmentMode);

        doReturn(owner).when(this.mockOwnerCurator).findOwnerById(owner.getId());

        return owner;
    }

    private Consumer mockConsumer(Owner owner) {
        ConsumerType type = new ConsumerType(ConsumerType.ConsumerTypeEnum.SYSTEM);
        type.setId("test-id");

        Consumer consumer = new Consumer()
            .setUuid("test-consumer-uuid")
            .setId("test-consumer-id")
            .setName("Test Consumer")
            .setUsername("bob")
            .setOwner(owner)
            .setType(type)
            .setFact(Consumer.Facts.SYSTEM_CERTIFICATE_VERSION, X509V3ExtensionUtil.CERT_VERSION)
            .setCapabilities(Set.of(new ConsumerCapability("cert_v3")));

        doReturn(type).when(this.mockConsumerTypeCurator).getConsumerType(consumer);

        return consumer;
    }

    private Content mockContent(Owner owner) {
        Content content = new Content("1234")
            .setUuid("test_content-uuid")
            .setName("test_content")
            .setLabel("test_content-label")
            .setType("yum")
            .setVendor("vendor")
            .setContentUrl("/content/dist/rhel/$releasever/$basearch/os")
            .setGpgUrl("gpgUrl")
            .setArches("x86_64")
            .setMetadataExpiration(3200L)
            .setRequiredTags("TAG1,TAG2");

        return content;
    }

    private Product mockProduct(Owner owner, Content content) {
        Product product = new Product()
            .setId(TestUtil.randomString("test_product-"))
            .setName("test_product")
            .setAttribute(Product.Attributes.VERSION, "version")
            .setAttribute(Product.Attributes.VARIANT, "variant")
            .setAttribute(Product.Attributes.TYPE, "SVC")
            .setAttribute(Product.Attributes.ARCHITECTURE, "x86_64");
        product.addContent(content, false);

        return product;
    }

    private Pool mockPool(Product product) {
        Pool pool = new Pool();
        pool.setQuantity(1L);
        pool.setProduct(product);
        pool.setStartDate(Util.yesterday());
        pool.setEndDate(Util.tomorrow());

        return pool;
    }

    private SCACertificate mockContentAccessCertificate(Consumer consumer) {
        SCACertificate cert = new SCACertificate();
        cert.setId("123456789");
        cert.setKey("test-key");
        cert.setCert("test-cert");
        cert.setConsumer(consumer);
        return cert;
    }

    @Test
    void contentAccessModeResolveNameWithValidNames() {
        ContentAccessMode output = ContentAccessMode.resolveModeName(entitlementMode);
        assertThat(output).isSameAs(ContentAccessMode.ENTITLEMENT);

        output = ContentAccessMode.resolveModeName(orgEnvironmentMode);
        assertThat(output).isSameAs(ContentAccessMode.ORG_ENVIRONMENT);
    }

    @Test
    void contentAccessModeResolveNameWithValidNamesAndNullResolution() {
        ContentAccessMode output = ContentAccessMode.resolveModeName(entitlementMode, true);
        assertThat(output).isSameAs(ContentAccessMode.ENTITLEMENT);

        output = ContentAccessMode.resolveModeName(orgEnvironmentMode, true);
        assertThat(output).isSameAs(ContentAccessMode.ORG_ENVIRONMENT);
    }

    @Test
    void contentAccessModeDefaultIsOrgEntitlement() {
        ContentAccessMode output = ContentAccessMode.getDefault();
        assertThat(output).isSameAs(ContentAccessMode.ORG_ENVIRONMENT);
    }

    @Test
    void contentAccessModeResolveNameWithEmptyName() {
        ContentAccessMode output = ContentAccessMode.resolveModeName("");
        assertThat(output).isSameAs(ContentAccessMode.getDefault());
    }

    @Test
    void contentAccessModeResolveNameWithNullName() {
        ContentAccessMode output = ContentAccessMode.resolveModeName(null);
        assertThat(output).isNull();
    }

    @Test
    void contentAccessModeResolveNameWithEmptyNameAndNullResolution() {
        ContentAccessMode output = ContentAccessMode.resolveModeName("", true);
        assertThat(output).isSameAs(ContentAccessMode.getDefault());
    }

    @Test
    void contentAccessModeResolveNameWithNullNameAndNullResolution() {
        ContentAccessMode output = ContentAccessMode.resolveModeName(null, true);
        assertThat(output).isSameAs(ContentAccessMode.getDefault());
    }

    @Test
    void updateOwnerContentAccessSetEmpty() {
        Owner owner = new Owner();

        String contentAccessModeList = "";
        String contentAccessMode = "";

        ContentAccessManager manager = this.createManager();
        manager.updateOwnerContentAccess(owner, contentAccessModeList, contentAccessMode);

        assertThat(ContentAccessManager.defaultContentAccessModeList()).isEqualTo(owner.getContentAccessModeList());
        assertThat(ContentAccessMode.getDefault().toDatabaseValue()).isEqualTo(owner.getContentAccessMode());
    }

    @Test
    void updateOwnerContentAccessSetNull() {
        Owner owner = new Owner();

        String initialAccessModeList = owner.getContentAccessModeList();
        String initialAccessMode = owner.getContentAccessMode();

        String contentAccessModeList = null;
        String contentAccessMode = null;

        ContentAccessManager manager = this.createManager();
        manager.updateOwnerContentAccess(owner, contentAccessModeList, contentAccessMode);

        assertThat(owner.getContentAccessModeList()).isEqualTo(initialAccessModeList);
        assertThat(owner.getContentAccessMode()).isEqualTo(initialAccessMode);
    }

    @Test
    void updateOwnerContentAccessSetNullRemainsUnchanged() {
        String initialAccessModeList = entitlementMode + "," + orgEnvironmentMode;
        String initialAccessMode = entitlementMode;

        Owner owner = new Owner()
            .setContentAccessModeList(initialAccessModeList)
            .setContentAccessMode(initialAccessMode);

        String updatedAccessModeList = null;
        String updatedAccessMode = null;

        ContentAccessManager manager = this.createManager();
        manager.updateOwnerContentAccess(owner, updatedAccessModeList, updatedAccessMode);

        assertThat(owner.getContentAccessModeList()).isEqualTo(initialAccessModeList);
        assertThat(owner.getContentAccessMode()).isEqualTo(initialAccessMode);
    }

    @Test
    void updateOwnerContentAccessUpdateListValidExistingMode() {
        String initialAccessModeList = entitlementMode + "," + orgEnvironmentMode;
        String initialAccessMode = orgEnvironmentMode;

        Owner owner = new Owner()
            .setKey("test_owner")
            .setDisplayName("test_owner")
            .setContentAccessModeList(initialAccessModeList)
            .setContentAccessMode(initialAccessMode);

        String updatedAccessModeList = orgEnvironmentMode;
        String updatedAccessMode = null;

        ContentAccessManager manager = this.createManager();
        manager.updateOwnerContentAccess(owner, updatedAccessModeList, updatedAccessMode);

        assertThat(owner.getContentAccessModeList()).isEqualTo(updatedAccessModeList);
        assertThat(owner.getContentAccessMode()).isEqualTo(orgEnvironmentMode);
    }

    @Test
    void updateOwnerContentAccessModeNotOnList() {
        Owner owner = new Owner()
            .setKey("test_owner")
            .setDisplayName("test_owner");

        String updatedAccessModeList = entitlementMode;
        String updatedAccessMode = orgEnvironmentMode;

        ContentAccessManager manager = this.createManager();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> manager.updateOwnerContentAccess(owner, updatedAccessModeList, updatedAccessMode));
    }

    @Test
    void updateOwnerContentAccessExistingModeNotInUpdatedListDefaultPresent() {
        String initialAccessModeList = entitlementMode + "," + orgEnvironmentMode;
        String initialAccessMode = orgEnvironmentMode;

        Owner owner = new Owner()
            .setKey("test_owner")
            .setDisplayName("test_owner")
            .setContentAccessModeList(initialAccessModeList)
            .setContentAccessMode(initialAccessMode);

        String updatedAccessModeList = entitlementMode;
        String updatedAccessMode = null;

        ContentAccessManager manager = this.createManager();
        manager.updateOwnerContentAccess(owner, updatedAccessModeList, updatedAccessMode);

        // If the default mode (entitlement) is present in the new list, and we're not explicitly
        // updating the mode, *and* the current mode is no longer valid, it should be set to
        // "entitlement"

        assertThat(owner.getContentAccessModeList()).isEqualTo(updatedAccessModeList);
        assertThat(owner.getContentAccessMode()).isEqualTo(entitlementMode);
    }

    @Test
    void updateOwnerContentAccessExistingModeNotInUpdatedList() {
        String initialAccessModeList = entitlementMode + "," + orgEnvironmentMode;
        String initialAccessMode = entitlementMode;

        Owner owner = new Owner()
            .setKey("test_owner")
            .setDisplayName("test_owner")
            .setContentAccessModeList(initialAccessModeList)
            .setContentAccessMode(initialAccessMode);

        String updatedAccessModeList = orgEnvironmentMode;
        String updatedAccessMode = null;

        ContentAccessManager manager = this.createManager();
        manager.updateOwnerContentAccess(owner, updatedAccessModeList, updatedAccessMode);

        // If the default mode (entitlement) is not present in the new list, and we're not
        // explicitly updating the mode, *and* the current mode is no longer valid, it should
        // be set to the first value in the list.

        assertThat(owner.getContentAccessModeList()).isEqualTo(updatedAccessModeList);
        assertThat(owner.getContentAccessMode()).isEqualTo(orgEnvironmentMode);
    }

    @Test
    void updateOwnerContentAccessUpdatedModeNotInUpdatedList() {
        String initialAccessModeList = entitlementMode + "," + orgEnvironmentMode;
        String initialAccessMode = orgEnvironmentMode;

        Owner owner = new Owner()
            .setKey("test_owner")
            .setDisplayName("test_owner")
            .setContentAccessModeList(initialAccessModeList)
            .setContentAccessMode(initialAccessMode);

        String updatedAccessModeList = orgEnvironmentMode;
        String updatedAccessMode = entitlementMode;

        ContentAccessManager manager = this.createManager();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> manager.updateOwnerContentAccess(owner, updatedAccessModeList, updatedAccessMode));
    }

    @Test
    void updateOwnerContentAccessDefaultModeNotInUpdatedList() {
        String initialAccessModeList = entitlementMode + "," + orgEnvironmentMode;
        String initialAccessMode = orgEnvironmentMode;

        Owner owner = new Owner()
            .setKey("test_owner")
            .setDisplayName("test_owner")
            .setContentAccessModeList(initialAccessModeList)
            .setContentAccessMode(initialAccessMode);

        String updatedAccessModeList = entitlementMode;
        String updatedAccessMode = "";

        // We should convert the requested access mode to the default value, which is still invalid
        // as the default is not in the list.

        ContentAccessManager manager = this.createManager();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> manager.updateOwnerContentAccess(owner, updatedAccessModeList, updatedAccessMode));
    }

    @Test
    void updateOwnerContentAccessModeNoList() {
        Owner owner = new Owner()
            .setKey("test_owner")
            .setDisplayName("test_owner");

        String contentAccessModeList = "";
        String contentAccessMode = orgEnvironmentMode;

        ContentAccessManager manager = this.createManager();
        Owner updatedOwner = manager.updateOwnerContentAccess(owner,
            contentAccessModeList, contentAccessMode);
        assertThat(updatedOwner.getContentAccessModeList()).isEqualTo(ContentAccessManager.defaultContentAccessModeList());
    }

    @Test
    void updateOwnerContentAccessModeChangedFromEntModeToSCA() throws Exception {
        Owner owner = new Owner()
            .setKey(TestUtil.randomString())
            .setContentAccessMode(entitlementMode);

        Date initialLastContentUpdate = owner.getLastContentUpdate();

        String contentAccessModeList = entitlementMode + "," + orgEnvironmentMode;
        String contentAccessMode = orgEnvironmentMode;

        // Sleep to gaurantee the last content update dates will be different
        Thread.sleep(5);

        ContentAccessManager manager = this.createManager();
        manager.updateOwnerContentAccess(owner, contentAccessModeList, contentAccessMode);

        assertThat(contentAccessModeList).isEqualTo(owner.getContentAccessModeList());
        assertThat(contentAccessMode).isEqualTo(owner.getContentAccessMode());
        verify(jobManager).queueJob(any(RevokeEntitlementsJobConfig.class));
        assertThat(owner.getLastContentUpdate()).isNotEqualTo(initialLastContentUpdate);
    }

    @Test
    void updateOwnerContentAccessModeChangedWithErrorSchedulingEntitlementRevokeJob()
        throws Exception {
        Owner owner = new Owner();
        owner.setKey(TestUtil.randomString());
        owner.setContentAccessMode(entitlementMode);

        doThrow(JobException.class).when(jobManager).queueJob(any(RevokeEntitlementsJobConfig.class));

        String contentAccessModeList = entitlementMode + "," + orgEnvironmentMode;
        String contentAccessMode = orgEnvironmentMode;

        ContentAccessManager manager = this.createManager();
        assertThatExceptionOfType(IseException.class).isThrownBy(() -> manager
            .updateOwnerContentAccess(owner, contentAccessModeList, contentAccessMode));
    }

    @Test
    void updateOwnerContentAccessThrowsExceptionWhenOwnerIsNull() {
        String contentAccessModeList = entitlementMode + "," + orgEnvironmentMode;
        String contentAccessMode = orgEnvironmentMode;

        ContentAccessManager manager = this.createManager();
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> manager.updateOwnerContentAccess(null, contentAccessModeList, contentAccessMode));
    }

    @Test
    void removeContentAccessCert() {
        Owner owner = this.mockOwner();
        Consumer consumer = this.mockConsumer(owner);
        ContentAccessManager manager = this.createManager();
        SCACertificate cert = this.mockContentAccessCertificate(consumer);
        consumer.setContentAccessCert(cert);
        manager.removeContentAccessCert(consumer);

        assertThat(consumer.getContentAccessCert()).isNull();
    }

}
