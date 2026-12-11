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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.candlepin.audit.EventSink;
import org.candlepin.config.TestConfig;
import org.candlepin.controller.RefresherFactory;
import org.candlepin.dto.ModelTranslator;
import org.candlepin.dto.manifest.v1.ConsumerDTO;
import org.candlepin.model.CdnCurator;
import org.candlepin.model.ConsumerTypeCurator;
import org.candlepin.model.ExporterMetadataCurator;
import org.candlepin.model.ImportRecordCurator;
import org.candlepin.model.Owner;
import org.candlepin.model.OwnerCurator;
import org.candlepin.sync.file.ManifestFile;
import org.candlepin.util.ObjectMapperFactory;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.xnap.commons.i18n.I18n;
import org.xnap.commons.i18n.I18nFactory;

import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

class ImporterV2DispatchTest {
    @TempDir
    private Path directory;
    private SyncUtils syncUtils;
    private EventSink sink;
    private OwnerCurator ownerCurator;
    private ImportRecordCurator records;
    private Owner owner;
    private Path staging;

    @BeforeEach
    void setup() throws Exception {
        this.syncUtils = mock(SyncUtils.class);
        this.sink = mock(EventSink.class);
        this.ownerCurator = mock(OwnerCurator.class);
        this.records = mock(ImportRecordCurator.class);
        this.owner = new Owner().setId("owner").setKey("owner-key");
        this.staging = this.directory.resolve("stage");
        when(this.syncUtils.makeTempDir("import")).thenAnswer(call -> Files.createDirectory(this.staging).toFile());
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "3", "\"3.0.0\"", "\"\""})
    void rejectsUnsupportedExplicitVersionsAfterSignatureCheck(String version) throws Exception {
        byte[] inner = this.zip(Map.of("meta.json", this.bytes("{\"manifestVersion\":" + version + "}")));
        ManifestFile stored = this.storedArchive(Map.of("consumer_export.zip", inner, "signature", this.bytes("sig")));
        ManifestV2SignatureVerifier verifier = mock(ManifestV2SignatureVerifier.class);
        ManifestV2DataReader dataReader = this.createDataReader();
        Importer pipeline = this.createPipeline(verifier, dataReader);
        ImportController importer = this.build(pipeline);

        assertThrows(SyncDataFormatException.class,
            () -> importer.loadStoredExport(stored, this.owner, new ConflictOverrides(), "manifest.zip"));
        assertFalse(this.staging.toFile().exists());
        verify(verifier).verify(any(Path.class), any());
        verify(dataReader, never()).read(any(), any());
        verifyNoInteractions(this.sink, this.ownerCurator, this.records);
    }

    @Test
    void rejectsV1NestedManifestAfterSignatureCheck() throws Exception {
        byte[] inner = this.zip(Map.of("meta.json", this.bytes("{\"version\":\"4.0.0\"}")));
        ManifestFile stored = this.storedArchive(Map.of("consumer_export.zip", inner, "signature", this.bytes("sig")));
        ManifestV2SignatureVerifier verifier = mock(ManifestV2SignatureVerifier.class);
        ManifestV2DataReader dataReader = this.createDataReader();
        Importer pipeline = this.createPipeline(verifier, dataReader);
        ImportController importer = this.build(pipeline);

        assertThrows(SyncDataFormatException.class,
            () -> importer.loadStoredExport(stored, this.owner, new ConflictOverrides(), "manifest.zip"));
        assertFalse(this.staging.toFile().exists());
        verify(verifier).verify(any(Path.class), any());
        verify(dataReader, never()).read(any(), any());
        verifyNoInteractions(this.sink, this.ownerCurator, this.records);
    }

    @Test
    void rejectsUnsignedFlatManifestAtSignatureVerificationBeforeReadingMeta() throws Exception {
        ManifestFile stored = this.storedArchive(Map.of("meta.json", this.bytes("{\"manifestVersion\":\"3.0.0\"}")));
        ManifestV2SignatureVerifier verifier = mock(ManifestV2SignatureVerifier.class);
        doThrow(new SyncDataFormatException("Missing or empty v2 signing material"))
            .when(verifier).verify(any(), any());
        ManifestV2DataReader dataReader = this.createDataReader();
        Importer pipeline = this.createPipeline(verifier, dataReader);
        ImportController importer = this.build(pipeline);

        assertThrows(SyncDataFormatException.class,
            () -> importer.loadStoredExport(stored, this.owner, new ConflictOverrides(), "manifest.zip"));
        assertFalse(this.staging.toFile().exists());
        verify(verifier).verify(any(Path.class), any());
        verifyNoInteractions(dataReader, this.sink, this.ownerCurator, this.records);
    }

    @Test
    void storedImportsStageArchivePassOriginalBytesAndCleanUpStagingDirectory() throws Exception {
        byte[] inner = this.zip(Map.of("meta.json", this.bytes("{\"manifestVersion\":\"2.0.0\"}")));
        byte[] sig = this.bytes("sig");
        byte[] zip = this.zip(Map.of("consumer_export.zip", inner, "signature", sig));
        ManifestFile stored = mock(ManifestFile.class);
        when(stored.getInputStream()).thenReturn(new ByteArrayInputStream(zip));
        when(stored.getId()).thenReturn("stored-id");
        Importer pipeline = this.createPipeline(mock(ManifestV2SignatureVerifier.class), this.createDataReader());
        doAnswer(call -> {
            Path stagedArchiveRoot = call.getArgument(1);
            assertArrayEquals(inner, Files.readAllBytes(stagedArchiveRoot.resolve("consumer_export.zip")));
            assertArrayEquals(sig, Files.readAllBytes(stagedArchiveRoot.resolve("signature")));
            return new ManifestV2Data(new Meta(), new ConsumerDTO(), List.of());
        }).when(pipeline).importObjects(any(), any(), any());

        ImportController importer = this.build(pipeline);
        importer.loadStoredExport(stored, this.owner, new ConflictOverrides(), "manifest.zip");

        verify(pipeline).importObjects(eq(this.owner), any(Path.class), any());
        verify(this.sink).emitImportCreated(this.owner);
        verify(this.records).create(any());
        assertFalse(this.staging.toFile().exists());
    }

    @Test
    void readsDirectlyFromInnerFileSystemAndIgnoresUnsignedOuterEntries() throws Exception {
        byte[] metadata = this.bytes("{\"manifestVersion\":\"2.0.0\"}");
        ManifestFile stored = this.storedArchive(Map.of(
            "consumer_export.zip", this.zip(Map.of("meta.json", metadata)),
            "signature", this.bytes("signature"),
            "products/unsigned.json", this.bytes("unsigned")));
        ManifestV2SignatureVerifier verifier = mock(ManifestV2SignatureVerifier.class);
        ManifestV2DataReader dataReader = this.createDataReader();
        doAnswer(call -> {
            Path root = call.getArgument(0);
            assertArrayEquals(metadata, Files.readAllBytes(root.resolve("meta.json")));
            assertFalse(Files.exists(root.resolve("products/unsigned.json")));
            assertFalse(Files.exists(root.resolve("signature")));
            throw new SyncDataFormatException("stop after inspecting inner filesystem");
        }).when(dataReader).read(any(), eq(this.owner));
        Importer pipeline = this.createPipeline(verifier, dataReader);

        assertThrows(SyncDataFormatException.class,
            () -> this.build(pipeline).loadStoredExport(stored, this.owner,
                new ConflictOverrides(), "manifest.zip"));

        verify(verifier).verify(any(Path.class), any());
        verify(dataReader).read(any(), eq(this.owner));
        assertFalse(this.staging.toFile().exists());
    }

    @Test
    void rejectsInnerArchivePathTraversalWithoutWritingFiles() throws Exception {
        byte[] inner = this.zip(Map.of(
            "meta.json", this.bytes("{\"manifestVersion\":\"2.0.0\"}"),
            "../payload-escape/file", this.bytes("bad")));
        ManifestFile stored = this.storedArchive(Map.of("consumer_export.zip", inner, "signature", this.bytes("sig")));
        Importer pipeline = this.createPipeline(mock(ManifestV2SignatureVerifier.class), this.createDataReader());

        assertThrows(ImportExtractionException.class,
            () -> this.build(pipeline).loadStoredExport(stored, this.owner,
                new ConflictOverrides(), "manifest.zip"));

        assertFalse(this.staging.toFile().exists());
        assertFalse(this.directory.resolve("payload-escape").toFile().exists());
    }

    @Test
    void pipelineFailurePreventsSuccessRecordsAndEvents() throws Exception {
        ManifestFile stored = this.storedArchive(Map.of("meta.json", this.bytes("{\"manifestVersion\":\"2.0.0\"}")));
        Importer pipeline = this.createPipeline(mock(ManifestV2SignatureVerifier.class), this.createDataReader());
        doThrow(new ImporterException("invalid signature"))
            .when(pipeline).importObjects(any(), any(), any());

        ImporterException failure = assertThrows(ImporterException.class,
            () -> this.build(pipeline).loadStoredExport(stored, this.owner,
                new ConflictOverrides(), "manifest.zip"));

        assertEquals("invalid signature", failure.getMessage());
        assertFalse(this.staging.toFile().exists());
        verifyNoInteractions(this.sink, this.records);
    }

    private ManifestV2DataReader createDataReader() {
        I18n i18n = I18nFactory.getI18n(this.getClass(), Locale.US, I18nFactory.FALLBACK);
        ObjectMapper mapper = ObjectMapperFactory.getSyncObjectMapper(TestConfig.defaults());
        return spy(new ManifestV2DataReader(mapper, i18n));
    }

    private Importer createPipeline(ManifestV2SignatureVerifier verifier, ManifestV2DataReader dataReader) {
        I18n i18n = I18nFactory.getI18n(this.getClass(), Locale.US, I18nFactory.FALLBACK);
        return spy(new Importer(verifier,
            mock(ManifestV2IdentityCertificateReader.class), mock(ManifestV2ScaCertificateReader.class),
            mock(ManifestV2CertificateInstaller.class), dataReader, this.ownerCurator,
            mock(ConsumerImporter.class), mock(ConsumerTypeCurator.class),
            mock(ManifestMetadataValidator.class), mock(ExporterMetadataCurator.class),
            mock(SubscriptionReconcilerV2.class), mock(RefresherFactory.class),
            mock(CdnCurator.class), mock(ModelTranslator.class), i18n));
    }

    private ImportController build(Importer pipeline) {
        return new ImportController(this.ownerCurator, this.sink,
            I18nFactory.getI18n(this.getClass(), Locale.US, I18nFactory.FALLBACK),
            this.syncUtils, this.records, pipeline);
    }

    private ManifestFile storedArchive(Map<String, byte[]> entries) throws Exception {
        byte[] content = this.zip(entries);
        ManifestFile stored = mock(ManifestFile.class);
        when(stored.getId()).thenReturn("stored-id");
        when(stored.getInputStream()).thenAnswer(call -> new ByteArrayInputStream(content));
        return stored;
    }

    private byte[] zip(Map<String, byte[]> entries) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
                zip.putNextEntry(new ZipEntry(entry.getKey()));
                zip.write(entry.getValue());
                zip.closeEntry();
            }
        }
        return bytes.toByteArray();
    }

    private byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
