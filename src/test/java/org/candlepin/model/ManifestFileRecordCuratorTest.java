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
package org.candlepin.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.candlepin.sync.file.ManifestFileType;
import org.candlepin.test.DatabaseTestFixture;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Calendar;


class ManifestFileRecordCuratorTest extends DatabaseTestFixture {

    private File tempFile;
    private ManifestFileRecord record;

    @BeforeEach
    void setupTest() throws Exception {
        Path temp = Files.createTempFile("test-manifest", ".zip");
        tempFile = temp.toFile();
        record = manifestFileRecordCurator.createFile(ManifestFileType.EXPORT, tempFile,
            "principalId", "ownerId");
    }

    @AfterEach
    void tearDownTest() {
        tempFile.delete();
    }

    @Test
    void deleteById() throws Exception {
        assertThat(record).isNotNull();
        assertThat(manifestFileRecordCurator.deleteById(record.getId())).isTrue();
    }

    @Test
    void findFile() throws Exception {
        assertThat(manifestFileRecordCurator.findFile(record.getId())).isNotNull();
    }

    @Test
    void deleteExpired() throws Exception {
        Calendar cal = Calendar.getInstance();
        manifestFileRecordCurator.createFile(ManifestFileType.EXPORT, tempFile, "principalId", "ownerId");

        cal.add(Calendar.HOUR_OF_DAY, -4);
        assertThat(manifestFileRecordCurator.deleteExpired(cal.getTime())).isZero();
        cal.add(Calendar.HOUR_OF_DAY, 8);
        assertThat(manifestFileRecordCurator.deleteExpired(cal.getTime())).isEqualTo(2);
    }
}
