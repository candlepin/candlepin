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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.candlepin.audit.EventSink;
import org.candlepin.model.CertificateSerial;
import org.candlepin.model.Consumer;
import org.candlepin.model.SCACertificate;
import org.candlepin.sync.ExportCreationException;
import org.candlepin.sync.ExportData;
import org.candlepin.sync.ExportDataAggregator;
import org.candlepin.sync.ExporterV2;
import org.candlepin.sync.file.ManifestFile;
import org.candlepin.sync.file.ManifestFileService;
import org.candlepin.sync.file.ManifestFileType;
import org.candlepin.test.DatabaseTestFixture;

import com.google.inject.Module;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Date;

import jakarta.persistence.PersistenceException;
import jakarta.validation.ConstraintViolationException;

class ManifestPublicationTest extends DatabaseTestFixture {

    private final EventSink events = mock(EventSink.class);
    private final ExportDataAggregator aggregator = mock(ExportDataAggregator.class);
    private final ExporterV2 exporter = mock(ExporterV2.class);

    @Override
    protected Module getGuiceOverrideModule() {
        return binder -> {
            binder.bind(EventSink.class).toInstance(this.events);
            binder.bind(ExportDataAggregator.class).toInstance(this.aggregator);
            binder.bind(ExporterV2.class).toInstance(this.exporter);
        };
    }

    private void mockExport(Consumer consumer, Path archive, SCACertificate certificate) throws ExportCreationException {
        ExportData data = mock(ExportData.class);
        when(this.aggregator.aggregate(consumer)).thenReturn(data);
        when(data.getScaCertificate()).thenReturn(certificate);
        when(this.exporter.getFullExport(data)).thenReturn(archive);
    }

    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    void testPublicationFailureRollsBackStoredZipAndRevocation(boolean rejectEvent, @TempDir Path directory) throws Exception {
        this.setupAdminPrincipal("admin");
        Consumer consumer = this.createDistributor(this.createOwner());
        this.commitTransaction();

        ManifestManager manager = this.injector.getInstance(ManifestManager.class);
        Path archive = Files.createFile(directory.resolve("export.zip"));
        SCACertificate first = new SCACertificate()
            .setCert("first certificate")
            .setKey("private key")
            .setSerial(this.certSerialCurator.create(new CertificateSerial(new Date())));
        this.mockExport(consumer, archive, first);
        String firstFile = manager.generateAndStoreManifestV2(consumer.getUuid()).getExportId();

        SCACertificate replacement = new SCACertificate()
            .setCert("replacement certificate")
            .setSerial(this.certSerialCurator.create(new CertificateSerial(new Date())));
        this.mockExport(consumer, archive, replacement);
        if (rejectEvent) {
            replacement.setKey("private key");
            doThrow(new IllegalStateException("suspended")).when(this.events).queueEvent(any());
            assertThatThrownBy(() -> manager.generateAndStoreManifestV2(consumer.getUuid())).hasMessage("suspended");
        }
        else {
            assertThatThrownBy(() -> manager.generateAndStoreManifestV2(consumer.getUuid()))
                .isInstanceOfAny(PersistenceException.class, ConstraintViolationException.class);
        }

        this.beginTransaction();
        this.getEntityManager().clear();
        assertThat(this.getEntityManager()
            .createQuery("SELECT f.id FROM ManifestFileRecord f WHERE f.targetId = :uuid", String.class)
            .setParameter("uuid", consumer.getUuid())
            .getResultList()).containsExactly(firstFile);
        assertThat(this.caCertCurator.getForConsumer(consumer).getId()).isEqualTo(first.getId());
        assertThat(this.certSerialCurator.get(first.getSerial().getId()).isRevoked()).isFalse();
        assertThat(this.caCertCurator.get(replacement.getId())).isNull();
    }

    @Test
    void testSuccessfulV2ExportReplacesStoredV1Archive(@TempDir Path directory) throws Exception {
        this.setupAdminPrincipal("admin");
        Consumer consumer = this.createDistributor(this.createOwner());
        this.commitTransaction();

        ManifestManager manager = this.injector.getInstance(ManifestManager.class);
        File v1 = Files.writeString(directory.resolve("v1.zip"), "V1 archive").toFile();
        String oldId = manager.storeExport(v1, consumer).getId();

        SCACertificate certificate = new SCACertificate()
            .setCert("SCA certificate")
            .setKey("private key")
            .setSerial(this.certSerialCurator.create(new CertificateSerial(new Date())));
        Path v2 = Files.writeString(directory.resolve("v2.zip"), "V2 archive");
        this.mockExport(consumer, v2, certificate);
        String newId = manager.generateAndStoreManifestV2(consumer.getUuid()).getExportId();

        this.beginTransaction();
        // A download runs in a separate request with a fresh persistence context.
        this.getEntityManager().clear();
        SCACertificate published = this.consumerCurator.get(consumer.getId()).getContentAccessCert();
        assertThat(published.getCert()).isEqualTo(certificate.getCert());
        assertThat(published.getSerial().getId()).isEqualTo(certificate.getSerial().getId());
        ManifestFileService files = this.injector.getInstance(ManifestFileService.class);
        assertThat(files.get(oldId)).isNull();
        ManifestFile stored = files.get(newId);
        assertThat(stored.getType()).isEqualTo(ManifestFileType.EXPORT);
        try (InputStream input = stored.getInputStream()) {
            assertThat(input).hasBinaryContent(Files.readAllBytes(v2));
        }
    }

    @Test
    void testMissingV2ArchivePreservesPreviousExport(@TempDir Path directory) throws Exception {
        this.setupAdminPrincipal("admin");
        Consumer consumer = this.createDistributor(this.createOwner());
        this.commitTransaction();

        ManifestManager manager = this.injector.getInstance(ManifestManager.class);
        File previous = Files.createFile(directory.resolve("previous.zip")).toFile();
        String previousId = manager.storeExport(previous, consumer).getId();
        this.mockExport(consumer, directory.resolve("missing.zip"), new SCACertificate());

        assertThatThrownBy(() -> manager.generateAndStoreManifestV2(consumer.getUuid()))
            .isInstanceOf(ExportCreationException.class);

        this.beginTransaction();
        this.getEntityManager().clear();
        assertThat(this.manifestFileRecordCurator.findFile(previousId)).isNotNull();
    }
}
