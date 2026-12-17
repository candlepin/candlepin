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

import org.candlepin.dto.manifest.v2.CertificateDTO;
import org.candlepin.dto.manifest.v2.CertificateSerialDTO;
import org.candlepin.model.CertificateSerial;
import org.candlepin.model.CertificateSerialCurator;
import org.candlepin.model.ContentAccessCertificateCurator;
import org.candlepin.model.IdentityCertificate;
import org.candlepin.model.IdentityCertificateCurator;
import org.candlepin.model.Owner;
import org.candlepin.model.OwnerCurator;
import org.candlepin.model.SCACertificate;
import org.candlepin.model.UpstreamConsumer;

import org.apache.commons.lang3.StringUtils;
import org.xnap.commons.i18n.I18n;

import java.util.Objects;

import jakarta.inject.Inject;

/**
 * Persists version 2 manifest identity and SCA certificates on the imported upstream consumer while
 * preserving exact upstream certificate serial numbers
 */
public class ManifestV2CertificateInstaller {
    private final IdentityCertificateCurator identityCertificateCurator;
    private final ContentAccessCertificateCurator contentAccessCertificateCurator;
    private final CertificateSerialCurator serialCurator;
    private final OwnerCurator ownerCurator;
    private final I18n i18n;

    /**
     * Initializes the certificate installer with its required curators and translator
     *
     * @param identityCertificateCurator
     *     the curator for persisting upstream identity certificates
     * @param contentAccessCertificateCurator
     *     the curator for persisting upstream SCA certificates
     * @param serialCurator
     *     the curator for looking up and persisting certificate serials
     * @param ownerCurator
     *     the curator for merging the updated owner and upstream consumer
     * @param i18n
     *     the import error message translator
     * @throws NullPointerException
     *     if any dependency is null
     */
    @Inject
    public ManifestV2CertificateInstaller(
        IdentityCertificateCurator identityCertificateCurator,
        ContentAccessCertificateCurator contentAccessCertificateCurator,
        CertificateSerialCurator serialCurator, OwnerCurator ownerCurator, I18n i18n) {
        this.identityCertificateCurator = Objects.requireNonNull(identityCertificateCurator);
        this.contentAccessCertificateCurator = Objects.requireNonNull(contentAccessCertificateCurator);
        this.serialCurator = Objects.requireNonNull(serialCurator);
        this.ownerCurator = Objects.requireNonNull(ownerCurator);
        this.i18n = Objects.requireNonNull(i18n);
    }

    /**
     * Installation of upstream identity and SCA credentials on the imported upstream consumer
     * <p>
     * Runs inside the import transaction after consumer metadata is stored. Preserves exact upstream serial
     * numbers and persists the upstream identity and SCA credentials without associating the upstream SCA
     * certificate with an unrelated local consumer or committing independently of the import.
     *
     * @param owner
     *     the local owner with its newly stored upstream consumer
     * @param identity
     *     identity certificate material from the manifest
     * @param sca
     *     SCA certificate material from the manifest
     * @throws ImporterException
     *     if credentials cannot be stored, causing the complete import to roll back
     */
    public void install(Owner owner, CertificateDTO identity, CertificateDTO sca) throws ImporterException {
        if (owner == null || owner.getUpstreamConsumer() == null) {
            throw new SyncDataFormatException(this.i18n.tr("Upstream consumer is missing"));
        }
        if (identity == null || StringUtils.isBlank(identity.getCertificate()) ||
            StringUtils.isBlank(identity.getKey())) {
            throw new SyncDataFormatException(this.i18n.tr("Missing or incomplete v2 identity certificate material"));
        }
        if (sca == null || StringUtils.isBlank(sca.getCertificate()) ||
            StringUtils.isBlank(sca.getKey())) {
            throw new SyncDataFormatException(this.i18n.tr("Missing or incomplete v2 SCA certificate material"));
        }

        CertificateSerial idSerial = this.resolveOrPersistSerial(identity);
        CertificateSerial scaSerial = this.resolveOrPersistSerial(sca);

        IdentityCertificate idCert = new IdentityCertificate();
        idCert.setKey(identity.getKey());
        idCert.setCert(identity.getCertificate());
        idCert.setSerial(idSerial);
        idCert.setCreated(identity.getCreated());
        idCert.setUpdated(identity.getUpdated());
        idCert = this.identityCertificateCurator.create(idCert);

        SCACertificate scaCert = new SCACertificate();
        scaCert.setKey(sca.getKey());
        scaCert.setCert(sca.getCertificate());
        scaCert.setSerial(scaSerial);
        scaCert.setCreated(sca.getCreated());
        scaCert.setUpdated(sca.getUpdated());
        scaCert = this.contentAccessCertificateCurator.create(scaCert);

        UpstreamConsumer upstream = owner.getUpstreamConsumer();
        upstream.setIdCert(idCert);
        upstream.setContentAccessCert(scaCert);
        this.ownerCurator.merge(owner);
    }

    private long extractSerialId(CertificateSerialDTO serialInfo) throws SyncDataFormatException {
        if (serialInfo == null) {
            throw new SyncDataFormatException(this.i18n.tr("Certificate serial metadata is missing"));
        }

        long serialId;
        if (serialInfo.getSerial() != null) {
            try {
                serialId = serialInfo.getSerial().longValueExact();
            }
            catch (ArithmeticException e) {
                throw new SyncDataFormatException(this.i18n.tr("Certificate serial is out of range"));
            }
        }
        else if (serialInfo.getId() != null) {
            serialId = serialInfo.getId();
        }
        else {
            throw new SyncDataFormatException(this.i18n.tr("Certificate serial metadata is missing"));
        }

        if (serialId <= 0L) {
            throw new SyncDataFormatException(this.i18n.tr("Certificate serial metadata is missing"));
        }

        return serialId;
    }

    private CertificateSerial resolveOrPersistSerial(CertificateDTO info) throws SyncDataFormatException {
        CertificateSerialDTO serialInfo = info.getSerial();
        long serialId = this.extractSerialId(serialInfo);

        CertificateSerial serial = this.serialCurator.get(serialId);
        if (serial == null) {
            serial = new CertificateSerial(serialId, serialInfo.getExpiration());
            serial.setRevoked(serialInfo.isRevoked());
            serial.setCreated(serialInfo.getCreated());
            serial.setUpdated(serialInfo.getUpdated());
            return this.serialCurator.create(serial);
        }

        serial.setExpiration(serialInfo.getExpiration());
        serial.setRevoked(serialInfo.isRevoked());
        if (serialInfo.getCreated() != null) {
            serial.setCreated(serialInfo.getCreated());
        }
        if (serialInfo.getUpdated() != null) {
            serial.setUpdated(serialInfo.getUpdated());
        }
        return this.serialCurator.merge(serial);
    }
}
