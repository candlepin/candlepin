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

import org.candlepin.config.ConfigProperties;
import org.candlepin.config.Configuration;
import org.candlepin.exceptions.IseException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xnap.commons.i18n.I18n;

import java.io.File;
import java.io.IOException;

import jakarta.inject.Inject;
import jakarta.inject.Provider;



/**
 * SyncUtils
 */
public class SyncUtils {
    private static final Logger log = LoggerFactory.getLogger(SyncUtils.class);

    private final Configuration config;
    private final Provider<I18n> i18nProvider;

    File makeTempDir(String baseName) throws IOException {
        File baseDir = new File(config.getString(ConfigProperties.SYNC_WORK_DIR));
        if (!baseDir.exists() && !baseDir.mkdirs()) {
            log.error("Unable to create base dir for sync: {}", baseDir);
            throw new IseException(this.i18nProvider.get().tr(
                "Unable to create the working directory for import or export."));
        }

        File tmp = File.createTempFile(baseName, Long.toString(System.nanoTime()), baseDir);

        if (!tmp.delete()) {
            log.error("Could not delete temp file: {}", tmp.getAbsolutePath());
            throw new IOException("Could not delete temp file");
        }

        if (!tmp.mkdirs()) {
            log.error("Could not create temp directory: {}", tmp.getAbsolutePath());
            throw new IOException("Could not create temp directory");
        }

        return (tmp);
    }

    @Inject
    public SyncUtils(Configuration config, Provider<I18n> i18nProvider) {
        this.config = config;
        this.i18nProvider = i18nProvider;
    }
}
