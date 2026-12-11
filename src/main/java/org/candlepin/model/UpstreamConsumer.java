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
package org.candlepin.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;



/**
 * UpstreamConsumer
 */
@Entity
@Table(name = UpstreamConsumer.DB_TABLE)
public class UpstreamConsumer extends AbstractHibernateObject<UpstreamConsumer> {

    /** Name of the table backing this object in the database */
    public static final String DB_TABLE = "cp_upstream_consumer";

    @Id
    @GeneratedDbUuid
    @Column(length = 32)
    @NotNull
    private String id;

    @Column(nullable = false, unique = true)
    @Size(max = 255)
    @NotNull
    private String uuid;

    @Column(nullable = false)
    @Size(max = 255)
    @NotNull
    private String name;

    @OneToOne
    @JoinColumn(name = "consumer_idcert_id")
    private IdentityCertificate idCert;

    @OneToOne
    @JoinColumn(name = "cont_acc_cert_id")
    private SCACertificate contentAccessCert;

    @ManyToOne
    @JoinColumn(nullable = false)
    @NotNull
    private ConsumerType type;

    @Column(name = "owner_id", length = 32, nullable = false)
    @NotNull
    private String ownerId;

    @Column(name = "prefix_url_web")
    @Size(max = 255)
    private String prefixUrlWeb;

    @Column(name = "prefix_url_api")
    @Size(max = 255)
    private String prefixUrlApi;

    @Column(name = "cdn_url")
    @Size(max = 255)
    private String cdnUrl;

    @Column(name = "content_access_mode")
    @Size(max = 255)
    private String contentAccessMode;

    public UpstreamConsumer(String name, Owner owner, ConsumerType type, String uuid) {
        if (uuid == null) {
            throw new IllegalArgumentException("uuid is null");
        }

        this.name = name;
        if (owner != null) {
            this.ownerId = owner.getId();
        }
        this.type = type;
        this.uuid = uuid;
    }

    public UpstreamConsumer(String uuid) {
        this(null, null, null, uuid);
    }

    public UpstreamConsumer() {
        // needed for Hibernate
        this("");
    }

    /**
     * @return the Consumer's UUID
     */
    public String getUuid() {
        return uuid;
    }

    /**
     * @param uuid the UUID of this consumer.
     */
    public void setUuid(String uuid) {
        this.uuid = uuid;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getId() {
        return id;
    }

    /**
     * @param id the db id.
     */
    public void setId(String id) {
        this.id = id;
    }

    public IdentityCertificate getIdCert() {
        return idCert;
    }

    public void setIdCert(IdentityCertificate idCert) {
        this.idCert = idCert;
    }

    /**
     * Fetches the simple content access (SCA) certificate associated with this upstream consumer
     *
     * @return
     *     the upstream SCA certificate, or null if not set
     */
    public SCACertificate getContentAccessCert() {
        return this.contentAccessCert;
    }

    /**
     * Sets the simple content access (SCA) certificate for this upstream consumer
     *
     * @param contentAccessCert
     *     the upstream SCA certificate to associate with this consumer, or null to clear it
     * @return
     *     a reference to this upstream consumer
     */
    public UpstreamConsumer setContentAccessCert(SCACertificate contentAccessCert) {
        this.contentAccessCert = contentAccessCert;
        return this;
    }

    /**
     * @return the name of this consumer.
     */
    public String getName() {
        return name;
    }

    /**
     * @param name the name of this consumer.
     */
    public void setName(String name) {
        this.name = name;
    }

    /**
     * @return this consumers type.
     */
    public ConsumerType getType() {
        return type;
    }

    /**
     * @param typeIn consumer type
     */
    public void setType(ConsumerType typeIn) {
        type = typeIn;
    }

    /**
     * @return the owner of this Consumer.
     */
    public String getOwnerId() {
        return ownerId;
    }

    /**
     * Associates an owner to this Consumer.
     * @param oid owner to associate to this Consumer.
     */
    public void setOwnerId(String oid) {
        this.ownerId = oid;
    }

    /**
     * @return Prefix for web URL
     */
    public String getWebUrl() {
        return prefixUrlWeb;
    }

    /**
     * @param url
     */
    public void setWebUrl(String url) {
        prefixUrlWeb = url;
    }

    /**
     *
     * @return the API URL
     */
    public String getApiUrl() {
        return prefixUrlApi;
    }

    /**
     *
     * @param url
     */
    public void setApiUrl(String url) {
        prefixUrlApi = url;
    }

    /**
     * @return the CDN URL for this upstream consumer
     */
    public String getCdnUrl() {
        return this.cdnUrl;
    }


    /**
     * Sets the CDN URL for this upstream consumer;
     *
     * @param cdnUrl
     *  the CDN URL to set
     *
     * @return this instance
     */
    public UpstreamConsumer setCdnUrl(String cdnUrl) {
        this.cdnUrl = cdnUrl;
        return this;
    }

    /**
     *
     * @return the Content Access Mode
     */
    public String getContentAccessMode() {
        return this.contentAccessMode;
    }

    /**
     *
     * @param contentAccessMode
     */
    public void setContentAccessMode(String contentAccessMode) {
        this.contentAccessMode = contentAccessMode;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        return String.format("UpstreamConsumer [uuid: %s, name: %s, owner id: %s]",
            this.getUuid(), this.getName(), this.getOwnerId());
    }
}
