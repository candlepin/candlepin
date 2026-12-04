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

import java.nio.file.Path;

/**
 * Signature verification boundary for manifest v2 import
 * <p>
 * The importer must invoke this verifier before reading or extracting manifest metadata or payload data,
 * including certificates. Implementations own the v2 signature layout, trust checks, and mapping of
 * verification failures to import conflicts. No implementation may accept an unsigned manifest or fall back
 * to legacy v1 signature verification.
 */
public interface ManifestV2SignatureVerifier {

    /**
     * Verification of a signed v2 manifest archive before any metadata reading or inner extraction
     * <p>
     * Successful return means v2 signature verification passed or a supported conflict was explicitly
     * overridden.
     *
     * @param archive
     *     the original manifest archive containing {@code consumer_export.zip} and {@code signature}
     * @param overrides
     *     explicitly requested import conflict overrides; never null
     * @throws ImporterException
     *     if verification fails without an applicable override, or v2 signing material is missing or invalid
     */
    void verify(Path archive, ConflictOverrides overrides) throws ImporterException;
}
