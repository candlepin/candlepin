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

import org.candlepin.audit.EventSink;
import org.candlepin.dto.manifest.v1.SubscriptionDTO;
import org.candlepin.model.ImportRecord;
import org.candlepin.model.ImportRecordCurator;
import org.candlepin.model.ImportUpstreamConsumer;
import org.candlepin.model.Owner;
import org.candlepin.model.OwnerCurator;
import org.candlepin.model.UpstreamConsumer;
import org.candlepin.sync.file.ManifestFile;
import org.candlepin.sync.file.ManifestFileService;
import org.candlepin.sync.file.ManifestFileServiceException;

import com.google.inject.persist.Transactional;

import org.apache.commons.io.FileUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xnap.commons.i18n.I18n;

import tools.jackson.core.JacksonException;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.ProviderNotFoundException;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import jakarta.inject.Inject;
import jakarta.persistence.PersistenceException;


/**
 * Orchestrates manifest archive staging, transactional import execution, event emission, and import
 * record persistence
 */
public class ImportController {
    private static final Logger log = LoggerFactory.getLogger(ImportController.class);

    /**
     * Keys representing the various errors that can occur during a manifest
     * import, but be overridden with forces.
     */
    public enum Conflict {
        MANIFEST_OLD,
        MANIFEST_SAME,
        DISTRIBUTOR_CONFLICT,
        SIGNATURE_CONFLICT,
        UNTRUSTED_SIGNING_CERTIFICATE
    }

    private final OwnerCurator ownerCurator;
    private final EventSink sink;
    private final I18n i18n;
    private final SyncUtils syncUtils;
    private final ImportRecordCurator importRecordCurator;
    private final Importer importerV2;

    /**
     * Initializes the import controller with its required dependencies
     *
     * @param ownerCurator
     *     the owner curator used to reload owners when recording import failures
     * @param sink
     *     the event sink for import and expired subscription events
     * @param i18n
     *     the import error and status message translator
     * @param syncUtils
     *     staging directory utilities
     * @param importRecordCurator
     *     the curator for persisting import history records
     * @param importerV2
     *     the transactional version 2 manifest importer
     * @throws NullPointerException
     *     if any dependency is null
     */
    @Inject
    public ImportController(
        OwnerCurator ownerCurator,
        EventSink sink,
        I18n i18n,
        SyncUtils syncUtils,
        ImportRecordCurator importRecordCurator,
        Importer importerV2) {

        this.ownerCurator = Objects.requireNonNull(ownerCurator);
        this.sink = Objects.requireNonNull(sink);
        this.i18n = Objects.requireNonNull(i18n);
        this.syncUtils = Objects.requireNonNull(syncUtils);
        this.importRecordCurator = Objects.requireNonNull(importRecordCurator);
        this.importerV2 = Objects.requireNonNull(importerV2);
    }

    /**
     * Loads a version 2 manifest from the {@link ManifestFileService}'s stored location.
     *
     * @param export
     *     the exported manifest file to load
     * @param owner
     *     the {@link Owner} to import data into
     * @param overrides
     *     the conflicts that are to be overridden
     * @param uploadedFileName
     *     the name of the file that was initially uploaded
     * @throws SyncDataFormatException
     *     if the manifest data is missing or malformed
     * @throws ImporterException
     *     if the export could not be loaded
     * @return
     *     the resulting {@link ImportRecord}
     */
    public ImportRecord loadStoredExport(ManifestFile export, Owner owner, ConflictOverrides overrides,
        String uploadedFileName) throws ImporterException {
        try {
            File stagingDir = this.stageExportArchive(export.getId(), export.getInputStream());
            return this.loadFromArchive(owner, stagingDir, overrides, uploadedFileName);
        }
        catch (ManifestFileServiceException e) {
            throw new ImporterException("Could not load stored manifest file for async import", e);
        }
    }

    /**
     * Records a successful import of a manifest.
     *
     * @param owner
     *     the owner that the manifest was imported into
     * @param data
     *     the data to store in this record
     * @param forcedConflicts
     *     the conflicts that were forced
     * @param filename
     *     the name of the originally uploaded file
     * @return
     *     the newly created {@link ImportRecord}
     */
    @SuppressWarnings("unchecked")
    public ImportRecord recordImportSuccess(Owner owner, Map<String, Object> data,
        ConflictOverrides forcedConflicts, String filename) {

        ImportRecord record = new ImportRecord(owner);
        Meta meta = (Meta) data.get("meta");
        if (meta != null) {
            record.setGeneratedBy(meta.getPrincipalName());
            record.setGeneratedDate(meta.getCreated());
        }
        record.setUpstreamConsumer(this.createImportUpstreamConsumer(owner, null));
        record.setFileName(filename);

        List<SubscriptionDTO> subscriptions = (List<SubscriptionDTO>) data.get("subscriptions");
        boolean activeSubscriptionFound = false;
        boolean expiredSubscriptionFound = false;
        Date currentDate = new Date();
        for (SubscriptionDTO subscription : subscriptions) {
            if (subscription.getEndDate() == null || subscription.getEndDate().after(currentDate)) {
                activeSubscriptionFound = true;
            }
            else {
                expiredSubscriptionFound = true;
                this.sink.emitSubscriptionExpired(subscription);
            }
        }

        String msg = this.i18n.tr("{0} file imported successfully.", owner.getKey());
        if (!forcedConflicts.isEmpty()) {
            msg = this.i18n.tr("{0} file imported forcibly.", owner.getKey());
        }

        if (!activeSubscriptionFound) {
            msg += " ";
            msg += this.i18n.tr("No active subscriptions found in the file.");
            record.recordStatus(ImportRecord.Status.SUCCESS_WITH_WARNING, msg);
        }
        else if (expiredSubscriptionFound) {
            msg += " ";
            msg += this.i18n.tr("One or more inactive subscriptions found in the file.");
            record.recordStatus(ImportRecord.Status.SUCCESS_WITH_WARNING, msg);
        }
        else {
            record.recordStatus(ImportRecord.Status.SUCCESS, msg);
        }

        this.importRecordCurator.create(record);
        return record;
    }

    /**
     * Records a failed manifest import attempt in a new transaction
     * <p>
     * Reloads the owner if non-null so lazy upstream consumer state detached by a rolled-back import can
     * be copied safely into the failure record.
     *
     * @param owner
     *     the owner targeted by the failed import, or null if unavailable
     * @param error
     *     the error that caused the import to fail
     * @param filename
     *     the name of the originally uploaded manifest file
     */
    @Transactional
    public void recordImportFailure(Owner owner, Throwable error, String filename) {
        // A failed import may have rolled back and detached the owner's lazy upstream consumer.
        // Reload the owner in this transaction before copying its upstream consumer into the record.
        if (owner != null) {
            owner = this.ownerCurator.get(owner.getId());
        }

        ImportRecord record = new ImportRecord(owner);
        log.error("Recording import failure", error);

        if (error instanceof ImporterException) {
            Meta meta = (Meta) ((ImporterException) error).getCollectedData().get("meta");
            if (meta != null) {
                record.setGeneratedBy(meta.getPrincipalName());
                record.setGeneratedDate(meta.getCreated());
            }
        }
        record.setUpstreamConsumer(this.createImportUpstreamConsumer(owner, null));
        record.setFileName(filename);

        record.recordStatus(ImportRecord.Status.FAILURE, error.getMessage());

        this.importRecordCurator.create(record);
    }

    private ImportRecord loadFromArchive(Owner owner, File stagingDir, ConflictOverrides overrides,
        String uploadedFileName) throws ImporterException {

        Map<String, Object> result = new HashMap<>();
        Path archive = stagingDir.toPath().resolve("archive.zip");
        try (FileSystem outer = FileSystems.newFileSystem(archive)) {
            ManifestV2Data data = this.importerV2.importObjects(owner, outer.getPath("/"), overrides);

            result.put("subscriptions", data.subscriptions());
            result.put("meta", data.meta());

            this.sink.emitImportCreated(owner);
            return this.recordImportSuccess(owner, result, overrides, uploadedFileName);
        }
        catch (JacksonException e) {
            throw new SyncDataFormatException(this.i18n.tr("Malformed manifest metadata or payload"));
        }
        catch (PersistenceException pe) {
            log.error("Failed to import archive", pe);
            throw new ImporterException(this.i18n.tr("Failed to import archive"), pe, result);
        }
        catch (ProviderNotFoundException | IOException e) {
            log.error("Exception caught importing archive", e);
            throw new ImportExtractionException(this.i18n.tr("Unable to extract export archive"), e, result);
        }
        finally {
            try {
                FileUtils.deleteDirectory(stagingDir);
            }
            catch (IOException e) {
                log.error("Failed to delete staged export", e);
            }
        }
    }

    private ImportUpstreamConsumer createImportUpstreamConsumer(Owner owner, UpstreamConsumer uc) {
        ImportUpstreamConsumer iup = null;
        if (uc == null && owner != null) {
            uc = owner.getUpstreamConsumer();
        }

        // The owner may not have the upstream consumer set so we need
        // to check.
        if (uc != null) {
            iup = new ImportUpstreamConsumer(uc);
        }

        return iup;
    }

    private File stageExportArchive(String fileName, InputStream exportInputStream)
        throws ImportExtractionException {
        File tmpDir = null;
        try (InputStream input = exportInputStream) {
            tmpDir = this.syncUtils.makeTempDir("import");
            File archive = new File(tmpDir, "archive.zip");
            Files.copy(input, archive.toPath());
            return tmpDir;
        }
        catch (IOException e) {
            if (tmpDir != null) {
                try {
                    FileUtils.deleteDirectory(tmpDir);
                }
                catch (IOException cleanupError) {
                    e.addSuppressed(cleanupError);
                }
            }
            log.error("Unable to stage export archive: {}", fileName, e);
            throw new ImportExtractionException(this.i18n.tr("Unable to extract export archive"), e);
        }
    }

}
