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
package org.candlepin.model;

import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.InstanceOfAssertFactories.collection;

import org.candlepin.model.exceptions.ValueTooLargeException;
import org.candlepin.test.DatabaseTestFixture;
import org.candlepin.test.TestUtil;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import jakarta.validation.ConstraintViolationException;


class AnonymousCloudConsumerTest extends DatabaseTestFixture {

    @Test
    void uuidGeneration() throws Exception {
        String expectedCloudAccountId = "cloud-account-id";
        String expectedInstanceId = "instance-id";
        String expectedOfferId = "offer-id";
        String expectedProductId = "product-id";
        String expectedCloudProviderShortName = TestUtil.randomString();
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setCloudAccountId(expectedCloudAccountId)
            .setCloudInstanceId(expectedInstanceId)
            .setCloudOfferingId(expectedOfferId)
            .setProductIds(List.of(expectedProductId))
            .setCloudProviderShortName(expectedCloudProviderShortName);

        AnonymousCloudConsumer actual = anonymousCloudConsumerCurator.create(consumer);

        assertThat(actual)
            .isNotNull()
            .doesNotReturn(null, AnonymousCloudConsumer::getId)
            .doesNotReturn(null, AnonymousCloudConsumer::getUuid)
            .returns(expectedCloudAccountId, AnonymousCloudConsumer::getCloudAccountId)
            .returns(expectedInstanceId, AnonymousCloudConsumer::getCloudInstanceId)
            .returns(expectedCloudProviderShortName, AnonymousCloudConsumer::getCloudProviderShortName)
            .returns(expectedOfferId, AnonymousCloudConsumer::getCloudOfferingId)
            .extracting(AnonymousCloudConsumer::getProductIds, as(collection(String.class)))
            .containsExactly(expectedProductId);
    }

    @Test
    void cloudAccountIdFieldRequired() throws Exception {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setProductIds(List.of("product-id"))
            .setCloudInstanceId("instance-id")
            .setCloudOfferingId("offer-id")
            .setCloudProviderShortName(TestUtil.randomString());

        assertThatExceptionOfType(ConstraintViolationException.class).isThrownBy(() -> anonymousCloudConsumerCurator.create(consumer));
    }

    @Test
    void cloudInstanceIdFieldRequired() throws Exception {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setCloudAccountId("cloud-account-id")
            .setProductIds(List.of("product-id"))
            .setCloudOfferingId("offer-id")
            .setCloudProviderShortName(TestUtil.randomString());

        assertThatExceptionOfType(ConstraintViolationException.class).isThrownBy(() -> anonymousCloudConsumerCurator.create(consumer));
    }

    @Test
    void cloudOfferingIdFieldRequired() throws Exception {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setCloudAccountId("cloud-account-id")
            .setProductIds(List.of("product-id"))
            .setCloudInstanceId("instance-id")
            .setCloudProviderShortName(TestUtil.randomString());

        assertThatExceptionOfType(ConstraintViolationException.class).isThrownBy(() -> anonymousCloudConsumerCurator.create(consumer));
    }

    @Test
    void productIdsFieldRequired() throws Exception {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setCloudAccountId("cloud-account-id")
            .setCloudInstanceId("instance-id")
            .setCloudOfferingId("offer-id")
            .setCloudProviderShortName(TestUtil.randomString());

        assertThatExceptionOfType(ConstraintViolationException.class).isThrownBy(() -> anonymousCloudConsumerCurator.create(consumer));
    }

    @Test
    void cloudProviderShortNameFieldRequired() throws Exception {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setCloudAccountId("cloud-account-id")
            .setCloudInstanceId("instance-id")
            .setCloudOfferingId("offer-id")
            .setProductIds(List.of("product-id"));

        assertThatExceptionOfType(ConstraintViolationException.class).isThrownBy(() -> anonymousCloudConsumerCurator.create(consumer));
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @NullAndEmptySource
    @ValueSource(strings = { "  " })
    void setIdWithInvalidValue(String id) {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> consumer.setId(id));
    }

    @Test
    void setIdWithGreaterThanMaxLength() {
        String id = generateString(AnonymousCloudConsumer.ID_MAX_LENGTH + 1);
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> consumer.setId(id));
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @NullAndEmptySource
    @ValueSource(strings = { "  " })
    void setUuidWithInvalidValue(String uuid) {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> consumer.setUuid(uuid));
    }

    @Test
    void setUuidWithGreaterThanMaxLength() {
        String uuid = generateString(AnonymousCloudConsumer.UUID_MAX_LENGTH + 1);
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> consumer.setUuid(uuid));
    }

    @Test
    void updateToUuid() {
        String expectedCloudAccountId = "cloud-account-id";
        String expectedProductId = "product-id";
        String expectedCloudProviderShortName = TestUtil.randomString();
        String expectedInstanceId = "instance-id";
        String expectedOfferId = "offer-id";
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setCloudAccountId(expectedCloudAccountId)
            .setCloudInstanceId(expectedInstanceId)
            .setCloudOfferingId(expectedOfferId)
            .setProductIds(List.of(expectedProductId))
            .setCloudProviderShortName(expectedCloudProviderShortName);

        consumer = anonymousCloudConsumerCurator.create(consumer);
        String expectedUuid = "updated-uuid";
        consumer.setUuid(expectedUuid);

        AnonymousCloudConsumer actual = anonymousCloudConsumerCurator.merge(consumer);

        assertThat(actual)
            .isNotNull()
            .doesNotReturn(null, AnonymousCloudConsumer::getId)
            .returns(expectedUuid, AnonymousCloudConsumer::getUuid)
            .returns(expectedCloudAccountId, AnonymousCloudConsumer::getCloudAccountId)
            .returns(expectedInstanceId, AnonymousCloudConsumer::getCloudInstanceId)
            .returns(expectedOfferId, AnonymousCloudConsumer::getCloudOfferingId)
            .returns(expectedCloudProviderShortName, AnonymousCloudConsumer::getCloudProviderShortName)
            .extracting(AnonymousCloudConsumer::getProductIds, as(collection(String.class)))
            .containsExactly(expectedProductId);
    }

    @Test
    void setCloudAccountIdWithNullValue() {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> consumer.setCloudAccountId(null));
    }

    @Test
    void setCloudAccountIdWithGreaterThanMaxLength() {
        String cloudAccountId = generateString(AnonymousCloudConsumer.CLOUD_ACCOUNT_ID_MAX_LENGTH + 1);
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> consumer.setCloudAccountId(cloudAccountId));
    }

    @Test
    void updateToCloudAccountId() {
        String expectedInstanceId = "instance-id";
        String expectedProductId = "product-id";
        String expectedOfferId = "offer-id";
        String expectedCloudProviderShortName = TestUtil.randomString();
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setCloudAccountId("initial-cloud-account-id")
            .setCloudInstanceId("instance-id")
            .setCloudOfferingId(expectedOfferId)
            .setProductIds(List.of(expectedProductId))
            .setCloudProviderShortName(expectedCloudProviderShortName);

        consumer = anonymousCloudConsumerCurator.create(consumer);
        String expectedCloudAccountId = "cloud-account-id";
        consumer.setCloudAccountId(expectedCloudAccountId);

        AnonymousCloudConsumer actual = anonymousCloudConsumerCurator.merge(consumer);

        assertThat(actual)
            .isNotNull()
            .doesNotReturn(null, AnonymousCloudConsumer::getId)
            .returns(consumer.getUuid(), AnonymousCloudConsumer::getUuid)
            .returns(expectedCloudAccountId, AnonymousCloudConsumer::getCloudAccountId)
            .returns(expectedInstanceId, AnonymousCloudConsumer::getCloudInstanceId)
            .returns(expectedOfferId, AnonymousCloudConsumer::getCloudOfferingId)
            .returns(expectedCloudProviderShortName, AnonymousCloudConsumer::getCloudProviderShortName)
            .extracting(AnonymousCloudConsumer::getProductIds, as(collection(String.class)))
            .containsExactly(expectedProductId);
    }

    @Test
    void setCloudInstanceIdWithNull() {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> consumer.setCloudInstanceId(null));
    }

    @Test
    void setCloudInstanceIdWithGreaterThanMaxLength() {
        String instanceId = generateString(AnonymousCloudConsumer.CLOUD_INSTANCE_ID_MAX_LENGTH + 1);
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> consumer.setCloudInstanceId(instanceId));
    }

    @Test
    void updateToCloudInstanceId() {
        String expectedCloudAccountId = "cloud-account-id";
        String expectedOfferId = "offer-id";
        String expectedProductId = "product-id";
        String expectedCloudProviderShortName = TestUtil.randomString();
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setCloudAccountId(expectedCloudAccountId)
            .setCloudInstanceId("init-instance-id")
            .setCloudOfferingId(expectedOfferId)
            .setProductIds(List.of(expectedProductId))
            .setCloudProviderShortName(expectedCloudProviderShortName);

        consumer = anonymousCloudConsumerCurator.create(consumer);
        String expectedInstanceId = "updated-instance-id";
        consumer.setCloudInstanceId(expectedInstanceId);

        AnonymousCloudConsumer actual = anonymousCloudConsumerCurator.merge(consumer);

        assertThat(actual)
            .isNotNull()
            .doesNotReturn(null, AnonymousCloudConsumer::getId)
            .returns(consumer.getUuid(), AnonymousCloudConsumer::getUuid)
            .returns(expectedCloudAccountId, AnonymousCloudConsumer::getCloudAccountId)
            .returns(expectedInstanceId, AnonymousCloudConsumer::getCloudInstanceId)
            .returns(expectedOfferId, AnonymousCloudConsumer::getCloudOfferingId)
            .returns(expectedCloudProviderShortName, AnonymousCloudConsumer::getCloudProviderShortName)
            .extracting(AnonymousCloudConsumer::getProductIds, as(collection(String.class)))
            .containsExactly(expectedProductId);
    }

    @Test
    void setCloudOfferingIdWithNull() {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> consumer.setCloudOfferingId(null));
    }

    @Test
    void setCloudOfferingIdWithGreaterThanMaxLength() {
        String offerId = generateString(AnonymousCloudConsumer.CLOUD_OFFERING_ID_MAX_LENGTH + 1);
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> consumer.setCloudOfferingId(offerId));
    }

    @Test
    void updateToCloudOfferingId() {
        String expectedCloudAccountId = "cloud-account-id";
        String expectedProductId = "product-id";
        String expectedInstanceId = "instance-id";
        String expectedCloudProviderShortName = TestUtil.randomString();
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setCloudAccountId(expectedCloudAccountId)
            .setCloudInstanceId(expectedInstanceId)
            .setCloudOfferingId("initial-offer-id")
            .setProductIds(List.of(expectedProductId))
            .setCloudProviderShortName(expectedCloudProviderShortName);

        consumer = anonymousCloudConsumerCurator.create(consumer);
        String expectedOfferId = "updated-offer-id";
        consumer.setCloudOfferingId(expectedOfferId);

        AnonymousCloudConsumer actual = anonymousCloudConsumerCurator.merge(consumer);

        assertThat(actual)
            .isNotNull()
            .doesNotReturn(null, AnonymousCloudConsumer::getId)
            .returns(consumer.getUuid(), AnonymousCloudConsumer::getUuid)
            .returns(expectedCloudAccountId, AnonymousCloudConsumer::getCloudAccountId)
            .returns(expectedInstanceId, AnonymousCloudConsumer::getCloudInstanceId)
            .returns(expectedOfferId, AnonymousCloudConsumer::getCloudOfferingId)
            .returns(expectedCloudProviderShortName, AnonymousCloudConsumer::getCloudProviderShortName)
            .extracting(AnonymousCloudConsumer::getProductIds, as(collection(String.class)))
            .containsExactly(expectedProductId);
    }


    @Test
    void setProductIdsWithNull() {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> consumer.setProductIds(null));
    }

    @Test
    void setProductIdsWithEmptyList() {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> consumer.setProductIds(List.of()));
    }

    @Test
    void setProductIdsWithNullAndBlankValues() {
        String expectedProdId = "prod-id";
        List<String> productIds = new ArrayList<>();
        productIds.add(expectedProdId);
        productIds.add(null);
        productIds.add("");
        productIds.add("  ");

        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setCloudAccountId("account-id")
            .setCloudInstanceId("instance-id")
            .setCloudOfferingId("offer-id")
            .setProductIds(productIds)
            .setCloudProviderShortName(TestUtil.randomString());

        consumer = anonymousCloudConsumerCurator.create(consumer);

        assertThat(consumer)
            .isNotNull()
            .extracting(AnonymousCloudConsumer::getProductIds, as(collection(String.class)))
            .containsExactly(expectedProdId);
    }

    @Test
    void updateToProductIds() {
        String expectedCloudAccountId = "cloud-account-id";
        String expectedInstanceId = "instance-id";
        String expectedOfferId = "offer-id";
        String expectedCloudProviderShortName = TestUtil.randomString();
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setCloudAccountId(expectedCloudAccountId)
            .setCloudInstanceId("instance-id")
            .setCloudOfferingId(expectedOfferId)
            .setProductIds(List.of("init-prod-id"))
            .setCloudProviderShortName(expectedCloudProviderShortName);

        consumer = anonymousCloudConsumerCurator.create(consumer);
        String expectedProductId = "product-id";
        consumer.setProductIds(List.of(expectedProductId));

        AnonymousCloudConsumer actual = anonymousCloudConsumerCurator.merge(consumer);

        assertThat(actual)
            .isNotNull()
            .doesNotReturn(null, AnonymousCloudConsumer::getId)
            .returns(consumer.getUuid(), AnonymousCloudConsumer::getUuid)
            .returns(expectedCloudAccountId, AnonymousCloudConsumer::getCloudAccountId)
            .returns(expectedInstanceId, AnonymousCloudConsumer::getCloudInstanceId)
            .returns(expectedOfferId, AnonymousCloudConsumer::getCloudOfferingId)
            .returns(expectedCloudProviderShortName, AnonymousCloudConsumer::getCloudProviderShortName)
            .extracting(AnonymousCloudConsumer::getProductIds, as(collection(String.class)))
            .containsExactly(expectedProductId);
    }

    @Test
    void setCloudProviderShortNameWithNull() {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> consumer.setCloudProviderShortName(null));
    }

    @Test
    void updateToCloudProviderShortName() {
        String expectedCloudAccountId = "cloud-account-id";
        String expectedInstanceId = "instance-id";
        String expectedOfferId = "offer-id";
        String expectedProductId = "product-id";
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setCloudAccountId(expectedCloudAccountId)
            .setCloudInstanceId(expectedInstanceId)
            .setCloudOfferingId(expectedOfferId)
            .setProductIds(List.of(expectedProductId))
            .setCloudProviderShortName(TestUtil.randomString())
            .setProductIds(List.of(expectedProductId));

        consumer = anonymousCloudConsumerCurator.create(consumer);
        String expectedCloudProviderShortName = TestUtil.randomString();
        consumer.setCloudProviderShortName(expectedCloudProviderShortName);

        AnonymousCloudConsumer actual = anonymousCloudConsumerCurator.merge(consumer);

        assertThat(actual)
            .isNotNull()
            .doesNotReturn(null, AnonymousCloudConsumer::getId)
            .returns(consumer.getUuid(), AnonymousCloudConsumer::getUuid)
            .returns(expectedCloudAccountId, AnonymousCloudConsumer::getCloudAccountId)
            .returns(expectedInstanceId, AnonymousCloudConsumer::getCloudInstanceId)
            .returns(expectedOfferId, AnonymousCloudConsumer::getCloudOfferingId)
            .returns(expectedCloudProviderShortName, AnonymousCloudConsumer::getCloudProviderShortName)
            .extracting(AnonymousCloudConsumer::getProductIds, as(collection(String.class)))
            .containsExactly(expectedProductId);
    }

    @Test
    void updateToAnonymousContentAccessCertificate() {
        CertificateSerial serial = new CertificateSerial();
        this.certSerialCurator.create(serial);
        AnonymousContentAccessCertificate certificate = new AnonymousContentAccessCertificate();
        certificate.setCert("cert-1");
        certificate.setKey("key-1");
        certificate.setSerial(serial);

        certificate = anonymousContentAccessCertCurator.create(certificate);

        String expectedCloudAccountId = "cloud-account-id";
        String expectedInstanceId = "instance-id";
        String expectedOfferId = "offer-id";
        String expectedProductId = "product-id";
        String expectedCloudProviderShortName = TestUtil.randomString();
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setCloudAccountId(expectedCloudAccountId)
            .setCloudInstanceId(expectedInstanceId)
            .setCloudOfferingId(expectedOfferId)
            .setProductIds(List.of(expectedProductId))
            .setCloudProviderShortName(expectedCloudProviderShortName)
            .setContentAccessCert(certificate);

        consumer = anonymousCloudConsumerCurator.create(consumer);

        CertificateSerial expectedSerial = new CertificateSerial();
        this.certSerialCurator.create(expectedSerial);
        AnonymousContentAccessCertificate expectedCert = new AnonymousContentAccessCertificate();
        expectedCert.setCert("cert-2");
        expectedCert.setKey("key-2");
        expectedCert.setSerial(expectedSerial);
        expectedCert = anonymousContentAccessCertCurator.create(expectedCert);
        consumer.setContentAccessCert(expectedCert);

        AnonymousCloudConsumer actual = anonymousCloudConsumerCurator.merge(consumer);

        assertThat(actual)
            .isNotNull()
            .doesNotReturn(null, AnonymousCloudConsumer::getId)
            .returns(consumer.getUuid(), AnonymousCloudConsumer::getUuid)
            .returns(expectedCloudAccountId, AnonymousCloudConsumer::getCloudAccountId)
            .returns(expectedInstanceId, AnonymousCloudConsumer::getCloudInstanceId)
            .returns(expectedOfferId, AnonymousCloudConsumer::getCloudOfferingId)
            .returns(expectedCloudProviderShortName, AnonymousCloudConsumer::getCloudProviderShortName)
            .returns(expectedCert, AnonymousCloudConsumer::getContentAccessCert)
            .extracting(AnonymousCloudConsumer::getProductIds, as(collection(String.class)))
            .containsExactly(expectedProductId);
    }

    @Test
    void getSupportedKeyAlgorithmOidsReturnsNullWhenNotSet() {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer();

        assertThat(consumer.getSupportedKeyAlgorithmOids())
            .isNull();
    }

    @Test
    void getSetSupportedKeyAlgorithmOids() {
        List<String> input = List.of("1.2.3", "3.4.5", "5.6.7");

        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setSupportedKeyAlgorithmOids(input);

        assertThat(consumer.getSupportedKeyAlgorithmOids()).hasSameElementsAs(input);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void setSupportedKeyAlgorithmOidsAllowsClearingExistingValue(Collection<String> input) {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setSupportedKeyAlgorithmOids(List.of("1.2.3", "3.4.5", "5.6.7"));

        // Verify we have a non-null value as our init state
        assertThat(consumer.getSupportedKeyAlgorithmOids())
            .isNotNull();

        // Set the value to null/empty
        consumer.setSupportedKeyAlgorithmOids(input);

        // Verify the value has been cleared
        assertThat(consumer.getSupportedKeyAlgorithmOids())
            .isNull();
    }

    @Test
    void setSupportedKeyAlgorithmOidsRemovesBlankValues() {
        List<String> input = List.of("1.1", "", "1.2", " ", "\t", "1.3");

        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setSupportedKeyAlgorithmOids(input);

        assertThat(consumer.getSupportedKeyAlgorithmOids())
            .containsExactlyInAnyOrder("1.1", "1.2", "1.3");
    }

    @Test
    void setSupportedKeyAlgorithmOidsRejectsSingleValueExceedingSize() {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer();
        String value = "1".repeat(Consumer.ALGORITHM_OIDS_MAX_LENGTH + 1);

        assertThatExceptionOfType(ValueTooLargeException.class).isThrownBy(() -> consumer.setSupportedKeyAlgorithmOids(List.of(value)));
    }

    @Test
    void setSupportedKeyAlgorithmOidsRejectsMultipleValuesExceedingSize() {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer();
        List<String> input = new ArrayList<>();

        do {
            input.add(String.valueOf(input.size()));
        }
        while (String.join(",", input).length() <= Consumer.ALGORITHM_OIDS_MAX_LENGTH);

        assertThatExceptionOfType(ValueTooLargeException.class).isThrownBy(() -> consumer.setSupportedKeyAlgorithmOids(input));
    }

    @Test
    void getSupportedSignatureAlgorithmOidsReturnsNullWhenNotSet() {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer();

        assertThat(consumer.getSupportedSignatureAlgorithmOids())
            .isNull();
    }

    @Test
    void getSetSupportedSignatureAlgorithmOids() {
        List<String> input = List.of("1.2.3", "3.4.5", "5.6.7");

        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setSupportedSignatureAlgorithmOids(input);

        assertThat(consumer.getSupportedSignatureAlgorithmOids()).hasSameElementsAs(input);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void setSupportedSignatureAlgorithmOidsAllowsClearingExistingValue(Collection<String> input) {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setSupportedSignatureAlgorithmOids(List.of("1.2.3", "3.4.5", "5.6.7"));

        // Verify we have a non-null value as our init state
        assertThat(consumer.getSupportedSignatureAlgorithmOids())
            .isNotNull();

        // Set the value to null/empty
        consumer.setSupportedSignatureAlgorithmOids(input);

        // Verify the value has been cleared
        assertThat(consumer.getSupportedSignatureAlgorithmOids())
            .isNull();
    }

    @Test
    void setSupportedSignatureAlgorithmOidsRemovesBlankValues() {
        List<String> input = List.of("1.1", "", "1.2", " ", "\t", "1.3");

        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setSupportedSignatureAlgorithmOids(input);

        assertThat(consumer.getSupportedSignatureAlgorithmOids())
            .containsExactlyInAnyOrder("1.1", "1.2", "1.3");
    }

    @Test
    void setSupportedSignatureAlgorithmOidsRejectsSingleValueExceedingSize() {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer();
        String value = "1".repeat(Consumer.ALGORITHM_OIDS_MAX_LENGTH + 1);

        assertThatExceptionOfType(ValueTooLargeException.class).isThrownBy(() -> consumer.setSupportedSignatureAlgorithmOids(List.of(value)));
    }

    @Test
    void setSupportedSignatureAlgorithmOidsRejectsMultipleValuesExceedingSize() {
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer();
        List<String> input = new ArrayList<>();

        do {
            input.add(String.valueOf(input.size()));
        }
        while (String.join(",", input).length() <= Consumer.ALGORITHM_OIDS_MAX_LENGTH);

        assertThatExceptionOfType(ValueTooLargeException.class).isThrownBy(() -> consumer.setSupportedSignatureAlgorithmOids(input));
    }

    @Test
    void getSupportedKeyAlgorithmOidsCorrectsMalformedPseudoEntryDBState() {
        // This test verifies that in the event the DB is set to some string of delimiters, that it doesn't
        // return an empty list
        Owner owner = this.createOwner();
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setCloudInstanceId("test_cloud_instance")
            .setCloudAccountId("test_account_id")
            .setCloudOfferingId("test_offering_id")
            .setCloudProviderShortName("test_provider")
            .setProductIds(List.of("p1", "p2", "p3"))
            .setOwnerKey(owner.getKey());

        this.anonymousCloudConsumerCurator.create(consumer);

        String jpql = "UPDATE AnonymousCloudConsumer ac SET ac.supportedKeyAlgorithmOids = ', ,, ,' " +
            "WHERE ac.id = :id";

        int rows = this.anonymousCloudConsumerCurator.getEntityManager()
            .createQuery(jpql)
            .setParameter("id", consumer.getId())
            .executeUpdate();

        assertThat(rows).isOne();
        this.anonymousCloudConsumerCurator.flush();
        this.anonymousCloudConsumerCurator.clear();

        consumer = this.anonymousCloudConsumerCurator.get(consumer.getId());
        assertThat(consumer.getSupportedKeyAlgorithmOids()).isNull();
    }

    @Test
    void getSupportedSignatureAlgorithmOidsCorrectsMalformedPseudoEntryDBState() {
        // This test verifies that in the event the DB is set to some string of delimiters, that it doesn't
        // return an empty list
        Owner owner = this.createOwner();
        AnonymousCloudConsumer consumer = new AnonymousCloudConsumer()
            .setCloudInstanceId("test_cloud_instance")
            .setCloudAccountId("test_account_id")
            .setCloudOfferingId("test_offering_id")
            .setCloudProviderShortName("test_provider")
            .setProductIds(List.of("p1", "p2", "p3"))
            .setOwnerKey(owner.getKey());

        this.anonymousCloudConsumerCurator.create(consumer);

        String jpql = "UPDATE AnonymousCloudConsumer ac SET ac.supportedSignatureAlgorithmOids = ', ,, ,' " +
            "WHERE ac.id = :id";

        int rows = this.anonymousCloudConsumerCurator.getEntityManager()
            .createQuery(jpql)
            .setParameter("id", consumer.getId())
            .executeUpdate();

        assertThat(rows).isOne();
        this.anonymousCloudConsumerCurator.flush();
        this.anonymousCloudConsumerCurator.clear();

        consumer = this.anonymousCloudConsumerCurator.get(consumer.getId());
        assertThat(consumer.getSupportedSignatureAlgorithmOids()).isNull();
    }

    private String generateString(int length) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < length; i++) {
            builder.append("i");
        }

        return builder.toString();
    }

}
