/*
 * Copyright (c) 2009 - 2024 Red Hat, Inc.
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

import static java.util.List.of;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.candlepin.test.TestUtil;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.Collection;


@Execution(ExecutionMode.CONCURRENT)
class ConsumerCloudDataTest {

    @Test
    void setCloudProviderShortName() {
        ConsumerCloudData consumerCloudData = new ConsumerCloudData();
        String validName = "aws";
        consumerCloudData.setCloudProviderShortName(validName);
        assertThat(consumerCloudData.getCloudProviderShortName()).isEqualTo(validName);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { " ", "   ", "\t" })
    void setCloudProviderShortNameWithNullAndEmptyInputs(String value) {
        ConsumerCloudData ccdata = new ConsumerCloudData();

        Exception exception = assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() ->
            ccdata.setCloudProviderShortName(value)).actual();

        assertThat(exception.getMessage()).isEqualTo("cloudProviderShortName is null or empty");
    }

    @Test
    void setCloudProviderShortNameWithLongValue() {
        ConsumerCloudData ccdata = new ConsumerCloudData();

        String value = "a".repeat(ConsumerCloudData.CLOUD_PROVIDER_MAX_LENGTH + 1);

        Exception exception = assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() ->
            ccdata.setCloudProviderShortName(value)).actual();

        assertThat(exception.getMessage()).isEqualTo("cloudProviderShortName exceeds the max length");
    }

    @Test
    void setCloudAccountId() {
        ConsumerCloudData consumerCloudData = new ConsumerCloudData();
        String validId = "account123";
        consumerCloudData.setCloudAccountId(validId);
        assertThat(consumerCloudData.getCloudAccountId()).isEqualTo(validId);

        Exception exception = assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() ->
            consumerCloudData.setCloudAccountId(new String(new char[256]).replace('\0', 'a'))).actual();
        assertThat(exception.getMessage()).isEqualTo("cloudAccountId exceeds the max length");
    }

    @Test
    void setCloudInstanceId() {
        ConsumerCloudData consumerCloudData = new ConsumerCloudData();
        String validId = "instance123";
        consumerCloudData.setCloudInstanceId(validId);
        assertThat(consumerCloudData.getCloudInstanceId()).isEqualTo(validId);

        Exception exception = assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() ->
            consumerCloudData.setCloudInstanceId(
                new String(new char[171]).replace('\0', 'a'))).actual();
        assertThat(exception.getMessage()).isEqualTo("cloudInstanceId exceeds the max length");
    }

    @Test
    void addCloudOfferingIdsSingleIdArrayInput() {
        ConsumerCloudData consumerCloudData = new ConsumerCloudData();
        String validId = TestUtil.randomString("offering");
        consumerCloudData.addCloudOfferingIds(validId);

        assertThat(consumerCloudData.getCloudOfferingIds()).containsExactlyElementsOf(of(validId));
    }

    @Test
    void addCloudOfferingIdsMultipleIdsArrayInput() {
        ConsumerCloudData consumerCloudData = new ConsumerCloudData();
        String validId1 = TestUtil.randomString("offering");
        String validId2 = TestUtil.randomString("offering");
        consumerCloudData.addCloudOfferingIds(validId1, validId2);

        assertThat(consumerCloudData.getCloudOfferingIds()).containsExactlyElementsOf(of(validId1, validId2));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { " ", "   ", "\t" })
    void addCloudOfferingIdsArrayWithNullAndBlankElements(String value) {
        ConsumerCloudData ccdata = new ConsumerCloudData();

        ConsumerCloudData output1 = ccdata.addCloudOfferingIds(value, value, value);
        assertThat(output1).isSameAs(ccdata);

        ConsumerCloudData output2 = ccdata.addCloudOfferingIds(value, value, value);
        assertThat(output2).isSameAs(ccdata);

        assertThat(ccdata.getCloudOfferingIds()).containsExactlyElementsOf(of());
    }

    @Test
    void addCloudOfferingIdsArrayWithNullAndBlankMixedElements() {
        ConsumerCloudData ccdata = new ConsumerCloudData();

        ConsumerCloudData output1 = ccdata.addCloudOfferingIds("", null, " ", "   ", "\t");
        assertThat(output1).isSameAs(ccdata);

        ConsumerCloudData output2 = ccdata.addCloudOfferingIds("", null, " ", "   ", "\t");
        assertThat(output2).isSameAs(ccdata);

        assertThat(ccdata.getCloudOfferingIds()).containsExactlyElementsOf(of());
    }

    @Test
    void addCloudOfferingIdsArrayWithNullAndBlankAndValidMixedElements() {
        ConsumerCloudData ccdata = new ConsumerCloudData();
        String offeringId1 = "test_offering-1";
        String offeringId2 = "test_offering-2";

        ConsumerCloudData output1 = ccdata.addCloudOfferingIds("", null, offeringId1, " ", "   ", "\t");
        assertThat(output1).isSameAs(ccdata);

        ConsumerCloudData output2 = ccdata.addCloudOfferingIds("", null, offeringId2, " ", "   ", "\t");
        assertThat(output2).isSameAs(ccdata);

        assertThat(ccdata.getCloudOfferingIds()).containsExactlyElementsOf(of(offeringId1, offeringId2));
    }

    @Test
    void addCloudOfferingIdsArrayWithNullElement() {
        ConsumerCloudData consumerCloudData = new ConsumerCloudData();
        String validId = TestUtil.randomString("offering");

        consumerCloudData.addCloudOfferingIds(validId, null);

        assertThat(consumerCloudData.getCloudOfferingIds()).containsExactlyElementsOf(of(validId));
    }

    @Test
    void addCloudOfferingIdsExceedMaxLengthArrayInput() {
        ConsumerCloudData consumerCloudData = new ConsumerCloudData();
        String validId = TestUtil.randomString("offering");
        consumerCloudData.addCloudOfferingIds(validId);

        // Generate a string that exceeds the maximum allowed length
        String longId = TestUtil.randomString(256, "a");

        Exception exception = assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() ->
            consumerCloudData.addCloudOfferingIds(longId)).actual();
        assertThat(exception.getMessage()).isEqualTo("Combined cloudOfferingIds exceed the max length of 255 characters");
    }

    @Test
    void addCloudOfferingIdsSingleIdCollectionInput() {
        ConsumerCloudData consumerCloudData = new ConsumerCloudData();
        String validId = TestUtil.randomString("offering");
        consumerCloudData.addCloudOfferingIds(of(validId));

        assertThat(consumerCloudData.getCloudOfferingIds()).containsExactlyElementsOf(of(validId));
    }

    @Test
    void addCloudOfferingIdsMultipleIdsCollectionInput() {
        ConsumerCloudData consumerCloudData = new ConsumerCloudData();
        String validId1 = TestUtil.randomString("offering");
        String validId2 = TestUtil.randomString("offering");
        consumerCloudData.addCloudOfferingIds(Arrays.asList(validId1, validId2));

        assertThat(consumerCloudData.getCloudOfferingIds()).containsExactlyElementsOf(of(validId1, validId2));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { " ", "   ", "\t" })
    void addCloudOfferingIdsCollectionWithNullAndBlankElements(String value) {
        ConsumerCloudData ccdata = new ConsumerCloudData();

        ConsumerCloudData output1 = ccdata.addCloudOfferingIds(Arrays.asList(value, value, value));
        assertThat(output1).isSameAs(ccdata);

        ConsumerCloudData output2 = ccdata.addCloudOfferingIds(Arrays.asList(value, value, value));
        assertThat(output2).isSameAs(ccdata);

        assertThat(ccdata.getCloudOfferingIds()).containsExactlyElementsOf(of());
    }

    @Test
    void addCloudOfferingIdsCollectionWithNullAndBlankMixedElements() {
        ConsumerCloudData ccdata = new ConsumerCloudData();

        ConsumerCloudData output1 = ccdata.addCloudOfferingIds(Arrays.asList("", null, " ", "   ", "\t"));
        assertThat(output1).isSameAs(ccdata);

        ConsumerCloudData output2 = ccdata.addCloudOfferingIds(Arrays.asList("", null, " ", "   ", "\t"));
        assertThat(output2).isSameAs(ccdata);

        assertThat(ccdata.getCloudOfferingIds()).containsExactlyElementsOf(of());
    }

    @Test
    void addCloudOfferingIdsCollectionWithNullAndBlankAndValidMixedElements() {
        ConsumerCloudData ccdata = new ConsumerCloudData();
        String offeringId1 = "test_offering-1";
        String offeringId2 = "test_offering-2";

        ConsumerCloudData output1 = ccdata.addCloudOfferingIds(
            Arrays.asList("", null, offeringId1, " ", "   ", "\t"));
        assertThat(output1).isSameAs(ccdata);

        ConsumerCloudData output2 = ccdata.addCloudOfferingIds(
            Arrays.asList("", null, offeringId2, " ", "   ", "\t"));
        assertThat(output2).isSameAs(ccdata);

        assertThat(ccdata.getCloudOfferingIds()).containsExactlyElementsOf(of(offeringId1, offeringId2));
    }

    @Test
    void addCloudOfferingIdsEmptyCollectionInput() {
        ConsumerCloudData consumerCloudData = new ConsumerCloudData();
        String validId1 = TestUtil.randomString("offering");

        consumerCloudData.addCloudOfferingIds(validId1);
        consumerCloudData.addCloudOfferingIds(of());

        assertThat(consumerCloudData.getCloudOfferingIds())
            .containsExactly(validId1);
    }

    @Test
    void addCloudOfferingIdsCollectionWithNullElement() {
        ConsumerCloudData consumerCloudData = new ConsumerCloudData();
        String validId = TestUtil.randomString("offering");

        consumerCloudData.addCloudOfferingIds(Arrays.asList(validId, null));

        assertThat(consumerCloudData.getCloudOfferingIds()).containsExactlyElementsOf(of(validId));
    }

    @Test
    void addCloudOfferingIdsExceedMaxLengthCollectionInput() {
        ConsumerCloudData consumerCloudData = new ConsumerCloudData();
        String validId = TestUtil.randomString("offering");
        consumerCloudData.addCloudOfferingIds(validId);

        // Generate a string that exceeds the maximum allowed length
        String longId = TestUtil.randomString(256, "a");

        Exception exception = assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() ->
            consumerCloudData.addCloudOfferingIds(Arrays.asList(longId))).actual();
        assertThat(exception.getMessage()).isEqualTo("Combined cloudOfferingIds exceed the max length of 255 characters");
    }

    @Test
    void setCloudOfferingIdsSingleIdArrayInput() {
        ConsumerCloudData consumerCloudData = new ConsumerCloudData();
        String validId = TestUtil.randomString("offering");
        consumerCloudData.setCloudOfferingIds(validId);

        assertThat(consumerCloudData.getCloudOfferingIds()).containsExactlyElementsOf(of(validId));
    }

    @Test
    void setCloudOfferingIdsMultipleIdsArrayInput() {
        ConsumerCloudData consumerCloudData = new ConsumerCloudData();
        String validId1 = TestUtil.randomString("offering");
        String validId2 = TestUtil.randomString("offering");
        consumerCloudData.setCloudOfferingIds(validId1, validId2);

        assertThat(consumerCloudData.getCloudOfferingIds()).containsExactlyElementsOf(of(validId1, validId2));
    }

    @Test
    void setCloudOfferingIdsNullArrayInput() {
        ConsumerCloudData consumerCloudData = new ConsumerCloudData();

        consumerCloudData.setCloudOfferingIds((String[]) null);

        assertThat(consumerCloudData.getCloudOfferingIds())
            .isEmpty();
    }

    @Test
    void setCloudOfferingIdsEmptyArrayInput() {
        ConsumerCloudData consumerCloudData = new ConsumerCloudData();

        consumerCloudData.setCloudOfferingIds(new String[] {});

        assertThat(consumerCloudData.getCloudOfferingIds())
            .isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { " ", "   ", "\t" })
    void setCloudOfferingIdsArrayWithNullAndBlankElements(String value) {
        ConsumerCloudData ccdata = new ConsumerCloudData();

        ConsumerCloudData output = ccdata.setCloudOfferingIds(value, value, value);
        assertThat(output).isSameAs(ccdata);

        assertThat(ccdata.getCloudOfferingIds()).containsExactlyElementsOf(of());
    }

    @Test
    void setCloudOfferingIdsArrayWithNullAndBlankMixedElements() {
        ConsumerCloudData ccdata = new ConsumerCloudData();

        ConsumerCloudData output = ccdata.setCloudOfferingIds("", null, " ", "   ", "\t");
        assertThat(output).isSameAs(ccdata);

        assertThat(ccdata.getCloudOfferingIds()).containsExactlyElementsOf(of());
    }

    @Test
    void setCloudOfferingIdsArrayWithNullAndBlankAndValidMixedElements() {
        ConsumerCloudData ccdata = new ConsumerCloudData();
        String offeringId = "test_offering";

        ConsumerCloudData output = ccdata.setCloudOfferingIds("", null, offeringId, " ", "   ", "\t");
        assertThat(output).isSameAs(ccdata);

        assertThat(ccdata.getCloudOfferingIds()).containsExactlyElementsOf(of(offeringId));
    }

    @Test
    void setCloudOfferingIdsExceedMaxLengthArrayInput() {
        ConsumerCloudData consumerCloudData = new ConsumerCloudData();

        // Generate a string that exceeds the maximum allowed length
        String longId = TestUtil.randomString(256, "a");

        Exception exception = assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() ->
            consumerCloudData.setCloudOfferingIds(longId)).actual();
        assertThat(exception.getMessage()).isEqualTo("Combined cloudOfferingIds exceed the max length of 255 characters");
    }

    @Test
    void setCloudOfferingIdsSingleIdCollectionInput() {
        ConsumerCloudData consumerCloudData = new ConsumerCloudData();
        String validId = TestUtil.randomString("offering");
        consumerCloudData.setCloudOfferingIds(of(validId));

        assertThat(consumerCloudData.getCloudOfferingIds()).containsExactlyElementsOf(of(validId));
    }

    @Test
    void setCloudOfferingIdsMultipleIdsCollectionInput() {
        ConsumerCloudData consumerCloudData = new ConsumerCloudData();
        String validId1 = TestUtil.randomString("offering");
        String validId2 = TestUtil.randomString("offering");
        consumerCloudData.setCloudOfferingIds(Arrays.asList(validId1, validId2));

        assertThat(consumerCloudData.getCloudOfferingIds()).containsExactlyElementsOf(of(validId1, validId2));
    }

    @Test
    void setCloudOfferingIdsNullCollectionInput() {
        ConsumerCloudData consumerCloudData = new ConsumerCloudData();

        consumerCloudData.setCloudOfferingIds((Collection<String>) null);

        assertThat(consumerCloudData.getCloudOfferingIds())
            .isEmpty();
    }

    @Test
    void setCloudOfferingIdsEmptyCollectionInput() {
        ConsumerCloudData consumerCloudData = new ConsumerCloudData();

        consumerCloudData.setCloudOfferingIds(of());

        assertThat(consumerCloudData.getCloudOfferingIds())
            .isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { " ", "   ", "\t" })
    void setCloudOfferingIdsCollectionWithNullAndBlankElements(String value) {
        ConsumerCloudData ccdata = new ConsumerCloudData();

        ConsumerCloudData output = ccdata.setCloudOfferingIds(Arrays.asList(value, value, value));
        assertThat(output).isSameAs(ccdata);

        assertThat(ccdata.getCloudOfferingIds()).containsExactlyElementsOf(of());
    }

    @Test
    void setCloudOfferingIdsCollectionWithNullAndBlankMixedElements() {
        ConsumerCloudData ccdata = new ConsumerCloudData();

        ConsumerCloudData output = ccdata.setCloudOfferingIds(Arrays.asList("", null, " ", "   ", "\t"));
        assertThat(output).isSameAs(ccdata);

        assertThat(ccdata.getCloudOfferingIds()).containsExactlyElementsOf(of());
    }

    @Test
    void setCloudOfferingIdsCollectionWithNullAndBlankAndValidMixedElements() {
        ConsumerCloudData ccdata = new ConsumerCloudData();
        String offeringId = "test_offering";

        ConsumerCloudData output = ccdata.setCloudOfferingIds(
            Arrays.asList("", null, offeringId, " ", "   ", "\t"));
        assertThat(output).isSameAs(ccdata);

        assertThat(ccdata.getCloudOfferingIds()).containsExactlyElementsOf(of(offeringId));
    }

    @Test
    void setCloudOfferingIdsExceedMaxLengthCollectionInput() {
        ConsumerCloudData consumerCloudData = new ConsumerCloudData();

        // Generate a string that exceeds the maximum allowed length
        String longId = TestUtil.randomString(256, "a");

        Exception exception = assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() ->
            consumerCloudData.setCloudOfferingIds(of(longId))).actual();
        assertThat(exception.getMessage()).isEqualTo("Combined cloudOfferingIds exceed the max length of 255 characters");
    }

    @Test
    void setConsumer() {
        ConsumerCloudData consumerCloudData = new ConsumerCloudData();
        Consumer consumer = new Consumer();
        consumerCloudData.setConsumer(consumer);
        assertThat(consumerCloudData.getConsumer()).isEqualTo(consumer);
    }

    @Test
    void testToString() {
        ConsumerCloudData consumerCloudData = new ConsumerCloudData()
            .setCloudAccountId("account123")
            .setCloudProviderShortName("aws")
            .setCloudOfferingIds(of("offering1", "offering2"))
            .setConsumer(new Consumer().setUuid("consumer123"));

        String expected = String.format("ConsumerCloudData [consumerUuid: %s, cloudProviderShortName: %s," +
            " cloudAccountId: %s, cloudInstanceId: %s, cloudOfferingIds: %s]",
            consumerCloudData.getConsumer().getUuid(), consumerCloudData.getCloudProviderShortName(),
            consumerCloudData.getCloudAccountId(), consumerCloudData.getCloudInstanceId(),
            consumerCloudData.getCloudOfferingIds());

        assertThat(consumerCloudData).hasToString(expected);
    }

}
