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
package org.candlepin.sync;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.candlepin.audit.EventSink;
import org.candlepin.config.ConfigProperties;
import org.candlepin.config.DevConfig;
import org.candlepin.config.TestConfig;
import org.candlepin.dto.manifest.v1.SubscriptionDTO;
import org.candlepin.model.ConsumerType;
import org.candlepin.model.ImportRecord;
import org.candlepin.model.ImportRecord.Status;
import org.candlepin.model.ImportRecordCurator;
import org.candlepin.model.ImportUpstreamConsumer;
import org.candlepin.model.Owner;
import org.candlepin.model.OwnerCurator;
import org.candlepin.model.UpstreamConsumer;
import org.candlepin.model.dto.Subscription;
import org.candlepin.sync.file.ManifestFile;
import org.candlepin.sync.file.ManifestFileServiceException;
import org.candlepin.test.DatabaseTestFixture;
import org.candlepin.test.TestUtil;

import org.hamcrest.core.StringContains;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.xnap.commons.i18n.I18n;
import org.xnap.commons.i18n.I18nFactory;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;


@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class ImporterTest extends DatabaseTestFixture {
    @TempDir
    private File tmpFolder;

    @Mock
    private OwnerCurator mockOwnerCurator;
    @Mock
    private EventSink mockEventSink;
    @Mock
    private ImportRecordCurator mockImportRecordCurator;
    @Mock
    private ImporterV2 mockImporterV2;

    private SyncUtils syncUtils;
    private I18n i18n;

    @BeforeEach
    public void setup() {
        DevConfig config = TestConfig.defaults();
        config.setProperty(ConfigProperties.SYNC_WORK_DIR, this.tmpFolder.getAbsolutePath());

        this.syncUtils = new SyncUtils(config);
        this.i18n = I18nFactory.getI18n(this.getClass(), Locale.US, I18nFactory.FALLBACK);
    }

    private Importer buildImporter() {
        return new Importer(this.mockOwnerCurator, this.mockEventSink, this.i18n, this.syncUtils,
            this.mockImportRecordCurator, this.mockImporterV2);
    }

    @Test
    public void mergeConflicts() {
        ImportConflictException e2 = new ImportConflictException("testing",
            Importer.Conflict.DISTRIBUTOR_CONFLICT);
        ImportConflictException e3 = new ImportConflictException("testing2",
            Importer.Conflict.MANIFEST_OLD);

        List<ImportConflictException> exceptions = new LinkedList<>();
        exceptions.add(e2);
        exceptions.add(e3);

        ImportConflictException e1 = new ImportConflictException(exceptions);
        assertEquals("testing\ntesting2", e1.message().getDisplayMessage());
        assertEquals(2, e1.message().getConflicts().size());
        assertTrue(e1.message().getConflicts().contains(Importer.Conflict.DISTRIBUTOR_CONFLICT));
        assertTrue(e1.message().getConflicts().contains(Importer.Conflict.MANIFEST_OLD));
    }

    @Test
    public void testImportWithNonExistentArchive() {
        Owner owner = mock(Owner.class);
        ConflictOverrides co = new ConflictOverrides();
        File missingArchive = new File(this.tmpFolder, "does_not_exist.zip");

        Importer importer = this.buildImporter();
        ImporterException exception = assertThrows(ImporterException.class,
            () -> importer.loadExport(owner, missingArchive, co, "does_not_exist.zip"));

        assertThat(exception.getMessage(),
            StringContains.containsString("Uploaded manifest file does not exist."));
    }

    @Test
    public void testImportWithNonZipArchiveFailsSignatureVerification() throws IOException {
        Owner owner = this.createOwner();
        ConflictOverrides co = new ConflictOverrides();
        File archive = new File(this.tmpFolder, "non_zip_file.zip");
        try (FileWriter fw = new FileWriter(archive)) {
            fw.write("Just a flat file");
        }

        Importer importer = this.injector.getInstance(Importer.class);

        Throwable throwable = assertThrows(ImporterException.class,
            () -> importer.loadExport(owner, archive, co, "original_file.zip"));

        assertThat(throwable.getMessage(),
            StringContains.containsString("Unable to read or verify v2 manifest signature"));
    }

    @Test
    public void testImportZipArchiveWithoutV2SigningMaterial() throws Exception {
        Owner owner = this.createOwner();
        ConflictOverrides co = new ConflictOverrides();

        File archive = new File(this.tmpFolder, "file.zip");
        try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(archive))) {
            out.putNextEntry(new ZipEntry("no_content"));
            out.closeEntry();
        }

        Importer importer = this.injector.getInstance(Importer.class);
        Throwable throwable = assertThrows(SyncDataFormatException.class,
            () -> importer.loadExport(owner, archive, co, "original_file.zip"));

        assertThat(throwable.getMessage(),
            StringContains.containsString("Missing or empty v2 signing material"));
    }

    @Test
    public void testLoadStoredExportRejectsUnsignedManifest() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream out = new ZipOutputStream(bytes)) {
            out.putNextEntry(new ZipEntry("meta.json"));
            out.write("{\"version\":\"4.0.0\"}".getBytes(StandardCharsets.UTF_8));
            out.closeEntry();
        }

        ManifestFile manifestFile = mock(ManifestFile.class);
        when(manifestFile.getId()).thenReturn("stored-v1");
        when(manifestFile.getInputStream()).thenReturn(new ByteArrayInputStream(bytes.toByteArray()));

        Importer importer = this.injector.getInstance(Importer.class);
        assertThrows(SyncDataFormatException.class,
            () -> importer.loadStoredExport(manifestFile, this.createOwner(), new ConflictOverrides(), "v1.zip"));
    }

    @Test
    public void testLoadStoredExportWrapsManifestFileServiceException() throws Exception {
        ManifestFile manifestFile = mock(ManifestFile.class);
        when(manifestFile.getId()).thenReturn("broken-id");
        when(manifestFile.getInputStream()).thenThrow(new ManifestFileServiceException("storage error"));

        Importer importer = this.buildImporter();
        ImporterException exception = assertThrows(ImporterException.class,
            () -> importer.loadStoredExport(manifestFile, mock(Owner.class), new ConflictOverrides(), "v2.zip"));
        assertThat(exception.getMessage(),
            StringContains.containsString("Could not load stored manifest file for async import"));
    }

    @Test
    public void testRecordImportSuccess() {
        String expectedOwnerKey = "TEST_OWNER";
        Owner owner = new Owner()
            .setKey(expectedOwnerKey)
            .setDisplayName(expectedOwnerKey);
        Meta meta = new Meta("1.0", new Date(), "test-user", "candlepin", "testcdn");

        List<SubscriptionDTO> subscriptions = new ArrayList<>();
        SubscriptionDTO subscription = new SubscriptionDTO();
        subscriptions.add(subscription);

        Map<String, Object> data = new HashMap<>();
        data.put("meta", meta);
        data.put("subscriptions", subscriptions);

        Importer importer = this.buildImporter();
        ImportRecord record = importer.recordImportSuccess(owner, data, new ConflictOverrides(), "test.zip");

        assertEquals(record.getGeneratedBy(), meta.getPrincipalName());
        assertEquals(record.getGeneratedDate(), meta.getCreated());
        assertEquals(ImportRecord.Status.SUCCESS, record.getStatus());
        assertEquals(record.getStatusMessage(), owner.getKey() + " file imported successfully.");
        assertEquals("test.zip", record.getFileName());

        verify(this.mockImportRecordCurator).create(record);
        verify(this.mockEventSink, never()).emitSubscriptionExpired(subscription);
    }

    @Test
    public void testRecordImportSuccessWithForcedConflicts() {
        String expectedOwnerKey = "TEST_OWNER";
        Owner owner = new Owner()
            .setKey(expectedOwnerKey)
            .setDisplayName(expectedOwnerKey);

        List<SubscriptionDTO> subscriptions = List.of(new SubscriptionDTO());
        Map<String, Object> data = new HashMap<>();
        data.put("subscriptions", subscriptions);

        Importer importer = this.buildImporter();
        ImportRecord record = importer.recordImportSuccess(owner, data,
            new ConflictOverrides(Importer.Conflict.MANIFEST_SAME), "test.zip");

        assertEquals(ImportRecord.Status.SUCCESS, record.getStatus());
        assertEquals(owner.getKey() + " file imported forcibly.", record.getStatusMessage());
        verify(this.mockImportRecordCurator).create(record);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "test.zip")
    public void testRecordImportFailureAfterRollback(String filename) {
        Owner owner = this.createOwner();
        ConsumerType type = this.createConsumerType(true);
        String upstreamUuid = TestUtil.randomString();
        owner.setUpstreamConsumer(new UpstreamConsumer("upstream", owner, type, upstreamUuid));
        this.ownerCurator.merge(owner);
        this.commitTransaction();
        this.getEntityManager().clear();

        this.beginTransaction();
        Owner detachedOwner = this.ownerCurator.get(owner.getId());
        assertFalse(Hibernate.isInitialized(detachedOwner.getUpstreamConsumer()));
        this.rollbackTransaction();
        this.getEntityManager().clear();

        Importer importer = this.injector.getInstance(Importer.class);
        ImporterException error = new ImporterException("Original import failure");
        importer.recordImportFailure(detachedOwner, error, filename);

        assertFalse(this.getEntityManager().getTransaction().isActive());
        this.beginTransaction();
        List<ImportRecord> records = this.importRecordCurator.findRecords(owner);
        // EmptyStringInterceptor normalizes empty strings to null when the record is persisted.
        String expectedFilename = "".equals(filename) ? null : filename;
        org.assertj.core.api.Assertions.assertThat(records)
            .singleElement()
            .returns(Status.FAILURE, ImportRecord::getStatus)
            .returns(error.getMessage(), ImportRecord::getStatusMessage)
            .returns(expectedFilename, ImportRecord::getFileName)
            .extracting(ImportRecord::getUpstreamConsumer)
            .returns(upstreamUuid, ImportUpstreamConsumer::getUuid);
    }

    @Test
    public void testRecordImportFailureWithoutOwner() {
        ImporterException error = new ImporterException("Owner was not found");
        this.buildImporter().recordImportFailure(null, error, "test.zip");

        ArgumentCaptor<ImportRecord> captor = ArgumentCaptor.forClass(ImportRecord.class);
        verify(this.mockImportRecordCurator).create(captor.capture());
        ImportRecord importRecord = captor.getValue();
        assertNull(importRecord.getOwner());
        assertNull(importRecord.getUpstreamConsumer());
        assertEquals(Status.FAILURE, importRecord.getStatus());
        assertEquals(error.getMessage(), importRecord.getStatusMessage());
    }

    @Test
    public void testRecordImportSetsUpstreamConsumerFromOwner() {
        String expectedOwnerKey = "TEST_OWNER";
        Owner owner = new Owner()
            .setKey(expectedOwnerKey)
            .setDisplayName(expectedOwnerKey);

        UpstreamConsumer uc = new UpstreamConsumer("uc", owner,
            new ConsumerType(ConsumerType.ConsumerTypeEnum.CANDLEPIN), "uuid");
        uc.setContentAccessMode("mode");
        owner.setUpstreamConsumer(uc);

        Meta meta = new Meta("1.0", new Date(), "test-user", "candlepin", "testcdn");

        Map<String, Object> data = new HashMap<>();
        data.put("meta", meta);
        data.put("subscriptions", new ArrayList<Subscription>());

        Importer importer = this.buildImporter();
        ImportRecord record = importer.recordImportSuccess(owner, data, new ConflictOverrides(), "test.zip");

        ImportUpstreamConsumer iuc = record.getUpstreamConsumer();
        assertNotNull(iuc);
        assertEquals(iuc.getOwnerId(), uc.getOwnerId());
        assertEquals(iuc.getName(), uc.getName());
        assertEquals(iuc.getUuid(), uc.getUuid());
        assertEquals(iuc.getType(), uc.getType());
        assertEquals(iuc.getWebUrl(), uc.getWebUrl());
        assertEquals(iuc.getApiUrl(), uc.getApiUrl());
        assertEquals(iuc.getContentAccessMode(), uc.getContentAccessMode());

        verify(this.mockImportRecordCurator).create(record);
    }

    @Test
    public void testRecordImportIgnoresUpstreamConsumerIfNotSetOnOwner() {
        String expectedOwnerKey = "TEST_OWNER";
        Owner owner = new Owner()
            .setKey(expectedOwnerKey)
            .setDisplayName(expectedOwnerKey);

        Meta meta = new Meta("1.0", new Date(), "test-user", "candlepin", "testcdn");

        Map<String, Object> data = new HashMap<>();
        data.put("meta", meta);
        data.put("subscriptions", new ArrayList<Subscription>());

        Importer importer = this.buildImporter();
        ImportRecord record = importer.recordImportSuccess(owner, data, new ConflictOverrides(), "test.zip");

        assertNull(record.getUpstreamConsumer());

        verify(this.mockImportRecordCurator).create(record);
    }

    @Test
    public void testRecordImportExpiredSubsFound() {
        String expectedOwnerKey = "TEST_OWNER";
        Owner owner = new Owner()
            .setKey(expectedOwnerKey)
            .setDisplayName(expectedOwnerKey);

        Map<String, Object> data = new HashMap<>();
        List<SubscriptionDTO> subscriptions = new ArrayList<>();

        // expires tomorrow
        SubscriptionDTO subscription1 = new SubscriptionDTO();
        subscription1.setEndDate(new Date((new Date()).getTime() + (1000 * 60 * 60 * 24)));
        subscriptions.add(subscription1);

        // expires yesterday
        SubscriptionDTO subscription2 = new SubscriptionDTO();
        subscription2.setEndDate(new Date((new Date()).getTime() - (1000 * 60 * 60 * 24)));
        subscriptions.add(subscription2);
        data.put("subscriptions", subscriptions);

        Importer importer = this.buildImporter();
        ImportRecord record = importer.recordImportSuccess(owner, data, new ConflictOverrides(), "test.zip");

        assertEquals(ImportRecord.Status.SUCCESS_WITH_WARNING, record.getStatus());
        assertEquals(record.getStatusMessage(), owner.getKey() + " file imported successfully." +
            " One or more inactive subscriptions found in the file.");

        verify(this.mockEventSink, never()).emitSubscriptionExpired(subscription1);
        verify(this.mockEventSink).emitSubscriptionExpired(subscription2);
        verify(this.mockImportRecordCurator).create(record);
    }

    @Test
    public void testRecordImportNoActiveSubsFound() {
        String expectedOwnerKey = "TEST_OWNER";
        Owner owner = new Owner()
            .setKey(expectedOwnerKey)
            .setDisplayName(expectedOwnerKey);

        Map<String, Object> data = new HashMap<>();
        data.put("subscriptions", new ArrayList<SubscriptionDTO>());

        Importer importer = this.buildImporter();
        ImportRecord record = importer.recordImportSuccess(owner, data, new ConflictOverrides(), "test.zip");

        assertEquals(ImportRecord.Status.SUCCESS_WITH_WARNING, record.getStatus());
        assertEquals(owner.getKey() + " file imported successfully." +
            " No active subscriptions found in the file.", record.getStatusMessage());

        verify(this.mockEventSink, never()).emitSubscriptionExpired(any(SubscriptionDTO.class));
        verify(this.mockImportRecordCurator).create(record);
    }
}
