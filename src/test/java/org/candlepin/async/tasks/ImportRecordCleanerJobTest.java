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
package org.candlepin.async.tasks;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import org.candlepin.async.JobExecutionContext;
import org.candlepin.async.JobExecutionException;
import org.candlepin.config.ConfigProperties;
import org.candlepin.model.ImportRecord;
import org.candlepin.model.Owner;
import org.candlepin.test.DatabaseTestFixture;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.stream.Stream;


@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ImportRecordCleanerJobTest extends DatabaseTestFixture {

    private ImportRecordCleanerJob createJobInstance() {
        return new ImportRecordCleanerJob(this.importRecordCurator, this.ownerCurator, this.config);
    }

    @Test
    void noRecords() throws Exception {
        Owner owner = new Owner()
            .setKey("owner")
            .setDisplayName("owner");
        Owner another = new Owner()
            .setKey("another_owner")
            .setDisplayName("another_owner");
        ownerCurator.create(owner);
        ownerCurator.create(another);

        // just make sure that running this on owners with no records
        // doesn't blow up
        JobExecutionContext context = mock(JobExecutionContext.class);

        ImportRecordCleanerJob job = createJobInstance();
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);

        job.execute(context);

        verify(context, times(1)).setJobResult(captor.capture());
        Object result = captor.getValue();

        assertThat(result).isEqualTo("No import records were deleted.");
    }

    @Test
    void singleOwner() throws Exception {
        Owner owner = new Owner()
            .setKey("owner")
            .setDisplayName("owner");
        ownerCurator.create(owner);

        for (int i = 0; i < 13; i++) {
            ImportRecord record = new ImportRecord(owner);
            record.recordStatus(ImportRecord.Status.SUCCESS, "great!");

            this.importRecordCurator.create(record);
        }

        JobExecutionContext context = mock(JobExecutionContext.class);
        ImportRecordCleanerJob job = createJobInstance();
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);

        job.execute(context);

        verify(context, times(1)).setJobResult(captor.capture());
        Object result = captor.getValue();

        List<ImportRecord> records = this.importRecordCurator.findRecords(owner);

        assertThat(records).hasSize(10);
        assertThat(result).isEqualTo("Deleted 3 import records.");
    }

    @Test
    void lessThanThreshold() throws Exception {
        Owner owner = new Owner()
            .setKey("owner")
            .setDisplayName("owner");
        ownerCurator.create(owner);

        for (int i = 0; i < 7; i++) {
            ImportRecord record = new ImportRecord(owner);
            record.recordStatus(ImportRecord.Status.SUCCESS, "great!");

            this.importRecordCurator.create(record);
        }

        JobExecutionContext context = mock(JobExecutionContext.class);
        ImportRecordCleanerJob job = createJobInstance();
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);

        job.execute(context);

        verify(context, times(1)).setJobResult(captor.capture());
        Object result = captor.getValue();

        List<ImportRecord> records = this.importRecordCurator.findRecords(owner);

        assertThat(records).hasSize(7);
        assertThat(result).isEqualTo("No import records were deleted.");
    }

    @Test
    void multipleOwners() throws Exception {
        Owner owner1 = new Owner()
            .setKey("owner1")
            .setDisplayName("owner1");
        Owner owner2 = new Owner()
            .setKey("owner2")
            .setDisplayName("owner2");
        ownerCurator.create(owner1);
        ownerCurator.create(owner2);

        for (int i = 0; i < 23; i++) {
            ImportRecord record = new ImportRecord(owner1);
            record.recordStatus(ImportRecord.Status.FAILURE, "Bad bad");

            this.importRecordCurator.create(record);
        }

        for (int i = 0; i < 4; i++) {
            ImportRecord record = new ImportRecord(owner2);
            record.recordStatus(ImportRecord.Status.SUCCESS, "Excellent");

            this.importRecordCurator.create(record);
        }

        JobExecutionContext context = mock(JobExecutionContext.class);
        ImportRecordCleanerJob job = createJobInstance();
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);

        job.execute(context);

        verify(context, times(1)).setJobResult(captor.capture());
        Object result = captor.getValue();

        assertThat(importRecordCurator.findRecords(owner1)).hasSize(10);
        assertThat(importRecordCurator.findRecords(owner2)).hasSize(4);
        assertThat(result).isEqualTo("Deleted 13 import records.");
    }

    private void setNumOfRecordsToKeep(int numOfRecordsToKeep) {
        String cfg = ConfigProperties.jobConfig(ImportRecordCleanerJob.JOB_KEY,
            ImportRecordCleanerJob.CFG_KEEP);

        this.config.setProperty(cfg, String.valueOf(numOfRecordsToKeep));
    }

    private static Stream<Arguments> numOfRecordsToKeepProvider() {
        return Stream.of(
            Arguments.of(Integer.parseInt(ImportRecordCleanerJob.DEFAULT_KEEP)),
            Arguments.of(60),
            Arguments.of(13),
            Arguments.of(1),
            Arguments.of(0));
    }

    @ParameterizedTest
    @ValueSource(ints = { -1, -50 })
    void singleOwnerBadKeepConfig(int keep) {
        this.setNumOfRecordsToKeep(keep);
        Owner owner = new Owner()
            .setKey("owner")
            .setDisplayName("owner");
        ownerCurator.create(owner);

        for (int i = 0; i < 3; i++) {
            ImportRecord record = new ImportRecord(owner);
            record.recordStatus(ImportRecord.Status.SUCCESS, "great!");
            this.importRecordCurator.create(record);
        }

        JobExecutionContext context = mock(JobExecutionContext.class);
        ImportRecordCleanerJob job = createJobInstance();
        assertThatExceptionOfType(JobExecutionException.class).isThrownBy(() -> job.execute(context));
    }

    @ParameterizedTest
    @MethodSource("numOfRecordsToKeepProvider")
    void singleOwnerCustomConfigSettings(int keep) throws Exception {
        this.setNumOfRecordsToKeep(keep);
        Owner owner = new Owner()
            .setKey("owner")
            .setDisplayName("owner");
        ownerCurator.create(owner);

        int existingRecords = 13;
        for (int i = 0; i < existingRecords; i++) {
            ImportRecord record = new ImportRecord(owner);
            record.recordStatus(ImportRecord.Status.SUCCESS, "great!");
            this.importRecordCurator.create(record);
        }

        JobExecutionContext context = mock(JobExecutionContext.class);
        ImportRecordCleanerJob job = createJobInstance();
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);

        job.execute(context);

        verify(context, times(1)).setJobResult(captor.capture());
        Object result = captor.getValue();

        int expectedDeletedRecords = existingRecords - keep;
        int expectedKeptRecords = existingRecords > keep ? keep : existingRecords;

        assertThat(importRecordCurator.findRecords(owner)).hasSize(expectedKeptRecords);
        if (expectedDeletedRecords > 0) {
            assertThat(result).isEqualTo("Deleted " + expectedDeletedRecords + " import records.");
        }
        else {
            assertThat(result).isEqualTo("No import records were deleted.");
        }
    }
}
