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

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import org.candlepin.config.ConfigProperties;
import org.candlepin.config.DevConfig;
import org.candlepin.test.TestLogCapture;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;

import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import org.xnap.commons.i18n.I18n;

import java.io.File;
import java.io.IOException;



public class SyncUtilsTest {

    @ParameterizedTest
    @CsvSource({
        "false, Could not delete temp file",
        "true, Could not create temp directory"
    })
    public void testMakeTempDirLogPathAndOmitItFromException(boolean deleteSucceeds, String expectedMessage,
        @TempDir File baseDir) {

        DevConfig config = new DevConfig().setProperty(ConfigProperties.SYNC_WORK_DIR, baseDir.getAbsolutePath());
        SyncUtils syncUtils = new SyncUtils(config, () -> mock(I18n.class));
        String tempPath = new File(baseDir, "export123").getAbsolutePath();
        File tempFile = mock(File.class);
        when(tempFile.getAbsolutePath()).thenReturn(tempPath);
        when(tempFile.delete()).thenReturn(deleteSucceeds);
        when(tempFile.mkdirs()).thenReturn(false);

        try (TestLogCapture logs = new TestLogCapture(SyncUtils.class);
            MockedStatic<File> files = mockStatic(File.class)) {
            files.when(() -> File.createTempFile(eq("export"), anyString(), eq(baseDir))).thenReturn(tempFile);

            IOException error = assertThrows(IOException.class, () -> syncUtils.makeTempDir("export"));

            assertThat(error).hasMessage(expectedMessage);
            assertThat(logs.getEvents(Level.ERROR))
                .extracting(ILoggingEvent::getFormattedMessage)
                .contains(expectedMessage + ": " + tempPath);
        }
    }
}
