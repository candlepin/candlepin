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

import org.candlepin.audit.EventSink;
import org.candlepin.model.CertificateSerial;
import org.candlepin.model.Consumer;
import org.candlepin.model.SCACertificate;
import org.candlepin.sync.file.ManifestFile;
import org.candlepin.sync.file.ManifestFileService;
import org.candlepin.sync.file.ManifestFileType;
import org.candlepin.test.DatabaseTestFixture;
import org.candlepin.util.Util;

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

    @Override
    protected Module getGuiceOverrideModule() {
        return binder -> binder.bind(EventSink.class).toInstance(this.events);
    }

    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    void testPublicationFailureRollsBackStoredZipAndRevocation(boolean rejectEvent, @TempDir Path directory) throws Exception {
        this.setupAdminPrincipal("admin");
        Consumer consumer = this.createConsumer(this.createOwner());
        this.commitTransaction();

        ManifestManager manager = this.injector.getInstance(ManifestManager.class);
        File archive = Files.createFile(directory.resolve("export.zip")).toFile();
        SCACertificate first = new SCACertificate()
            .setCert("first certificate")
            .setKey("private key")
            .setSerial(new CertificateSerial(Util.generateUniqueLong(), new Date()));
        String firstFile = manager.storeExport(archive, consumer, first).getId();

        SCACertificate replacement = new SCACertificate()
            .setCert("replacement certificate")
            .setSerial(new CertificateSerial(Util.generateUniqueLong(), new Date()));
        if (rejectEvent) {
            replacement.setKey("private key");
            doThrow(new IllegalStateException("suspended")).when(this.events).queueEvent(any());
            assertThatThrownBy(() -> manager.storeExport(archive, consumer, replacement)).hasMessage("suspended");
        }
        else {
            assertThatThrownBy(() -> manager.storeExport(archive, consumer, replacement))
                .isInstanceOfAny(PersistenceException.class, ConstraintViolationException.class);
        }

        this.beginTransaction();
        this.getEntityManager().clear();
        assertThat(this.getEntityManager()
            .createQuery("SELECT f.id FROM ManifestFileRecord f WHERE f.targetId = :uuid", String.class)
            .setParameter("uuid", consumer.getUuid())
            .getResultList()).containsExactly(firstFile);
        assertThat(this.caCertCurator.get(first.getId())).isNotNull();
        assertThat(this.certSerialCurator.get(first.getSerial().getId()).isRevoked()).isFalse();
        assertThat(this.certSerialCurator.get(replacement.getSerial().getId())).isNull();
    }

    @Test
    void testSuccessfulV2ExportReplacesStoredV1Archive(@TempDir Path directory) throws Exception {
        this.setupAdminPrincipal("admin");
        Consumer consumer = this.createConsumer(this.createOwner());
        this.commitTransaction();

        ManifestManager manager = this.injector.getInstance(ManifestManager.class);
        File v1 = Files.writeString(directory.resolve("v1.zip"), "V1 archive").toFile();
        String oldId = manager.storeExport(v1, consumer, null).getId();

        SCACertificate certificate = new SCACertificate()
            .setCert("SCA certificate")
            .setKey("private key")
            .setSerial(new CertificateSerial(Util.generateUniqueLong(), new Date()));
        File v2 = Files.writeString(directory.resolve("v2.zip"), "V2 archive").toFile();
        String newId = manager.storeExport(v2, consumer, certificate).getId();

        this.beginTransaction();
        // A download runs in a separate request with a fresh persistence context.
        this.getEntityManager().clear();
        ManifestFileService files = this.injector.getInstance(ManifestFileService.class);
        assertThat(files.get(oldId)).isNull();
        ManifestFile stored = files.get(newId);
        assertThat(stored.getType()).isEqualTo(ManifestFileType.EXPORT);
        try (InputStream input = stored.getInputStream()) {
            assertThat(input).hasBinaryContent(Files.readAllBytes(v2.toPath()));
        }
    }
}
