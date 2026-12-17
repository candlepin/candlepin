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

import org.candlepin.controller.ContentAccessMode;
import org.candlepin.controller.RefresherFactory;
import org.candlepin.dto.ModelTranslator;
import org.candlepin.dto.manifest.v1.CdnDTO;
import org.candlepin.dto.manifest.v1.ConsumerTypeDTO;
import org.candlepin.dto.manifest.v1.SubscriptionDTO;
import org.candlepin.dto.manifest.v2.CertificateDTO;
import org.candlepin.model.Cdn;
import org.candlepin.model.CdnCurator;
import org.candlepin.model.ConsumerType;
import org.candlepin.model.ConsumerTypeCurator;
import org.candlepin.model.ExporterMetadata;
import org.candlepin.model.ExporterMetadataCurator;
import org.candlepin.model.Owner;
import org.candlepin.model.OwnerCurator;
import org.candlepin.service.impl.ImportSubscriptionServiceAdapter;

import com.google.inject.persist.Transactional;

import org.apache.commons.lang3.StringUtils;
import org.xnap.commons.i18n.I18n;

import java.io.IOException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import jakarta.inject.Inject;

/**
 * Transactional v2 manifest import using mandatory signature and certificate integrations
 * <p>
 * Enforces the strict import order: verify the v2 signature, read {@code meta.json} from the inner archive
 * and require format version 2, read the remaining manifest objects directly from the inner archive
 * {@link FileSystem}, validate data and conflicts, and then persist the import.
 */
public class Importer {
    private final ManifestV2SignatureVerifier verifier;
    private final ManifestV2IdentityCertificateReader identityReader;
    private final ManifestV2ScaCertificateReader scaReader;
    private final ManifestV2CertificateInstaller certificateInstaller;
    private final ManifestV2DataReader dataReader;
    private final OwnerCurator ownerCurator;
    private final ConsumerImporter consumerImporter;
    private final ConsumerTypeCurator consumerTypeCurator;
    private final ManifestMetadataValidator metadataValidator;
    private final ExporterMetadataCurator metadataCurator;
    private final SubscriptionReconcilerV2 reconciler;
    private final RefresherFactory refresherFactory;
    private final CdnCurator cdnCurator;
    private final ModelTranslator translator;
    private final I18n i18n;

    /**
     * Initializes the complete v2 pipeline with required integrations
     *
     * @param verifier
     *     the manifest signature and trust verifier
     * @param identityReader
     *     the upstream identity certificate reader
     * @param scaReader
     *     the upstream SCA certificate reader
     * @param certificateInstaller
     *     upstream identity and SCA certificate persistence
     * @param dataReader
     *     the detached manifest payload reader
     * @param ownerCurator
     *     the owner locking and persistence dependency
     * @param consumerImporter
     *     the shared consumer conflict and metadata importer
     * @param consumerTypeCurator
     *     local consumer type resolution
     * @param metadataValidator
     *     shared export timestamp conflict checks
     * @param metadataCurator
     *     export timestamp persistence
     * @param reconciler
     *     upstream pool identity reconciliation
     * @param refresherFactory
     *     pool refresh using imported subscriptions
     * @param cdnCurator
     *     local CDN label resolution
     * @param translator
     *     local model-to-import DTO translation
     * @param i18n
     *     the import error message translator
     * @throws NullPointerException
     *     if any dependency is null
     */
    @Inject
    public Importer(ManifestV2SignatureVerifier verifier, ManifestV2IdentityCertificateReader identityReader,
        ManifestV2ScaCertificateReader scaReader, ManifestV2CertificateInstaller certificateInstaller,
        ManifestV2DataReader dataReader, OwnerCurator ownerCurator, ConsumerImporter consumerImporter,
        ConsumerTypeCurator consumerTypeCurator, ManifestMetadataValidator metadataValidator,
        ExporterMetadataCurator metadataCurator, SubscriptionReconcilerV2 reconciler,
        RefresherFactory refresherFactory, CdnCurator cdnCurator, ModelTranslator translator, I18n i18n) {
        this.verifier = Objects.requireNonNull(verifier);
        this.identityReader = Objects.requireNonNull(identityReader);
        this.scaReader = Objects.requireNonNull(scaReader);
        this.certificateInstaller = Objects.requireNonNull(certificateInstaller);
        this.dataReader = Objects.requireNonNull(dataReader);
        this.ownerCurator = Objects.requireNonNull(ownerCurator);
        this.consumerImporter = Objects.requireNonNull(consumerImporter);
        this.consumerTypeCurator = Objects.requireNonNull(consumerTypeCurator);
        this.metadataValidator = Objects.requireNonNull(metadataValidator);
        this.metadataCurator = Objects.requireNonNull(metadataCurator);
        this.reconciler = Objects.requireNonNull(reconciler);
        this.refresherFactory = Objects.requireNonNull(refresherFactory);
        this.cdnCurator = Objects.requireNonNull(cdnCurator);
        this.translator = Objects.requireNonNull(translator);
        this.i18n = Objects.requireNonNull(i18n);
    }

    /**
     * Verified SCA-only import with rollback on payload, certificate, conflict, or refresh failures
     * <p>
     * Reads all manifest content directly from the inner archive {@link FileSystem} without extracting entries
     * to disk. The caller owns archive cleanup, import records, and events. All database writes performed here,
     * including the certificate installer and pool refresh, participate in the same transaction.
     *
     * @param owner
     *     the local receiving owner
     * @param archiveRoot
     *     the root directory of the outer manifest archive containing {@code consumer_export.zip} and {@code signature}
     * @param overrides
     *     explicit import conflict overrides
     * @throws IOException
     *     if manifest archive files cannot be read
     * @throws SyncDataFormatException
     *     if required archive entries, version 2 metadata, certificate material, or consumer type are missing or invalid
     * @throws ImportConflictException
     *     if unresolved signature, timestamp, or upstream consumer conflicts occur
     * @throws ImporterException
     *     if signature verification or another import step fails
     * @throws NullPointerException
     *     if owner, archiveRoot, or overrides is null
     * @return
     *     imported data for the shared import record and event workflow
     */
    @Transactional(rollbackOn = { IOException.class, ImporterException.class, RuntimeException.class })
    public ManifestV2Data importObjects(Owner owner, Path archiveRoot, ConflictOverrides overrides)
        throws IOException, ImporterException {
        Objects.requireNonNull(owner);
        Objects.requireNonNull(archiveRoot);
        Objects.requireNonNull(overrides);

        // 1. Check the signature (only new v2 signature is accepted)
        this.verifier.verify(archiveRoot, overrides);

        // 2. Read meta.json from inner archive, require v2, and read rest of the objects from FileSystem
        Path consumerExport = archiveRoot.resolve(ManifestConstants.CONSUMER_EXPORT_ZIP);
        if (!Files.isRegularFile(consumerExport)) {
            throw new SyncDataFormatException(this.i18n.tr("Missing or empty v2 signing material"));
        }

        ManifestV2Data data;
        CertificateDTO identity;
        CertificateDTO sca;
        try (FileSystem inner = FileSystems.newFileSystem(consumerExport)) {
            Path root = inner.getPath("/");
            Path metadata = root.resolve(ManifestConstants.META_JSON);
            if (!Files.isRegularFile(metadata)) {
                throw new SyncDataFormatException(
                    this.i18n.tr("The archive does not contain the required meta.json file"));
            }
            if (!this.dataReader.isManifestV2(metadata)) {
                throw new SyncDataFormatException(this.i18n.tr("Expected a version 2 manifest"));
            }

            data = this.dataReader.read(root, owner);
            identity = this.identityReader.read(root);
            sca = this.scaReader.read(root);
        }

        if (identity == null || sca == null) {
            throw new SyncDataFormatException(this.i18n.tr("Required v2 certificate material is missing"));
        }

        // 3. Validate data
        // we can not rely on the actual ConsumerType in the ConsumerDto
        // because it could have an id not in our database. We need to
        // stick with the label. Hence we need to lookup the ACTUAL type
        // by label here before attempting to store the UpstreamConsumer
        ConsumerType type = this.consumerTypeCurator.getByLabel(data.consumer().getType().getLabel());
        if (type == null || !type.isManifest()) {
            throw new SyncDataFormatException(this.i18n.tr("Unknown or invalid upstream consumer type"));
        }
        data.consumer().setType(this.translator.translate(type, ConsumerTypeDTO.class));

        this.ownerCurator.lock(owner);
        List<ImportConflictException> conflicts = new ArrayList<>();
        ExporterMetadata metadata = null;
        try {
            metadata = this.metadataValidator.validate(ExporterMetadata.TYPE_PER_USER, owner, data.meta(), overrides);
        }
        catch (ImportConflictException e) {
            conflicts.add(e);
        }
        try {
            this.consumerImporter.store(owner, data.consumer(), overrides, null);
        }
        catch (ImportConflictException e) {
            conflicts.add(e);
        }
        if (!conflicts.isEmpty()) {
            throw new ImportConflictException(conflicts);
        }

        // 4. Proceed with import
        owner.setContentAccessMode(ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue());
        this.certificateInstaller.install(owner, identity, sca);
        this.metadataCurator.saveOrUpdateAll(List.of(metadata), true, false);
        List<SubscriptionDTO> subscriptions = data.subscriptions();
        if (StringUtils.isNotBlank(data.meta().getCdnLabel())) {
            Cdn cdn = this.cdnCurator.getByLabel(data.meta().getCdnLabel());
            if (cdn != null) {
                CdnDTO dto = this.translator.translate(cdn, CdnDTO.class);
                subscriptions.forEach(subscription -> subscription.setCdn(dto));
            }
        }
        this.reconciler.reconcile(owner, subscriptions);
        this.refresherFactory.getRefresher(new ImportSubscriptionServiceAdapter(subscriptions))
            .add(owner)
            .run();
        return data;
    }
}
