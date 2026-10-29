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
package org.candlepin.resource;

import org.candlepin.async.JobConfig;
import org.candlepin.async.JobException;
import org.candlepin.async.JobManager;
import org.candlepin.async.tasks.EntitleByProductsJob;
import org.candlepin.async.tasks.EntitlerJob;
import org.candlepin.async.tasks.ExportJobV2;
import org.candlepin.async.tasks.RefreshPoolsJob;
import org.candlepin.audit.Event;
import org.candlepin.audit.Event.Target;
import org.candlepin.audit.Event.Type;
import org.candlepin.audit.EventBuilder;
import org.candlepin.audit.EventFactory;
import org.candlepin.audit.EventSink;
import org.candlepin.auth.Access;
import org.candlepin.auth.AnonymousCloudConsumerPrincipal;
import org.candlepin.auth.CloudConsumerPrincipal;
import org.candlepin.auth.Principal;
import org.candlepin.auth.SecurityHole;
import org.candlepin.auth.SubResource;
import org.candlepin.auth.TrustedUserPrincipal;
import org.candlepin.auth.UpdateConsumerCheckIn;
import org.candlepin.auth.UserPrincipal;
import org.candlepin.auth.Verify;
import org.candlepin.config.ConfigProperties;
import org.candlepin.config.Configuration;
import org.candlepin.controller.AutobindDisabledForOwnerException;
import org.candlepin.controller.AutobindHypervisorDisabledException;
import org.candlepin.controller.ContentAccessManager;
import org.candlepin.controller.ContentAccessMode;
import org.candlepin.controller.EntitlementCertificateService;
import org.candlepin.controller.Entitler;
import org.candlepin.controller.ManifestManager;
import org.candlepin.controller.PoolManager;
import org.candlepin.controller.PoolService;
import org.candlepin.controller.RefresherFactory;
import org.candlepin.controller.util.ExpectedExceptionRetryWrapper;
import org.candlepin.dto.ModelTranslator;
import org.candlepin.dto.api.server.v1.AsyncJobStatusDTO;
import org.candlepin.dto.api.server.v1.CertificateDTO;
import org.candlepin.dto.api.server.v1.CertificateSerialDTO;
import org.candlepin.dto.api.server.v1.ComplianceStatusDTO;
import org.candlepin.dto.api.server.v1.ConsumerDTO;
import org.candlepin.dto.api.server.v1.ConsumerDTOArrayElement;
import org.candlepin.dto.api.server.v1.ConsumerInstalledProductDTO;
import org.candlepin.dto.api.server.v1.ContentAccessDTO;
import org.candlepin.dto.api.server.v1.ContentOverrideDTO;
import org.candlepin.dto.api.server.v1.CryptographicCapabilitiesDTO;
import org.candlepin.dto.api.server.v1.DeleteResult;
import org.candlepin.dto.api.server.v1.EntitlementDTO;
import org.candlepin.dto.api.server.v1.EnvironmentDTO;
import org.candlepin.dto.api.server.v1.GuestIdDTO;
import org.candlepin.dto.api.server.v1.HypervisorIdDTO;
import org.candlepin.dto.api.server.v1.OwnerDTO;
import org.candlepin.dto.api.server.v1.PoolQuantityDTO;
import org.candlepin.dto.api.server.v1.ReleaseVerDTO;
import org.candlepin.dto.api.server.v1.SystemPurposeComplianceStatusDTO;
import org.candlepin.exceptions.BadRequestException;
import org.candlepin.exceptions.CandlepinException;
import org.candlepin.exceptions.ConflictException;
import org.candlepin.exceptions.ExceptionMessage;
import org.candlepin.exceptions.ForbiddenException;
import org.candlepin.exceptions.GoneException;
import org.candlepin.exceptions.IseException;
import org.candlepin.exceptions.NotFoundException;
import org.candlepin.exceptions.NotImplementedException;
import org.candlepin.exceptions.TooManyRequestsException;
import org.candlepin.guice.PrincipalProvider;
import org.candlepin.model.AnonymousCloudConsumer;
import org.candlepin.model.AnonymousCloudConsumerCurator;
import org.candlepin.model.AnonymousContentAccessCertificate;
import org.candlepin.model.AnonymousContentAccessCertificateCurator;
import org.candlepin.model.AsyncJobStatus;
import org.candlepin.model.Certificate;
import org.candlepin.model.Consumer;
import org.candlepin.model.ConsumerActivationKey;
import org.candlepin.model.ConsumerCapability;
import org.candlepin.model.ConsumerCloudData;
import org.candlepin.model.ConsumerContentOverride;
import org.candlepin.model.ConsumerContentOverrideCurator;
import org.candlepin.model.ConsumerCurator;
import org.candlepin.model.ConsumerCurator.ConsumerQueryArguments;
import org.candlepin.model.ConsumerInstalledProduct;
import org.candlepin.model.ConsumerType;
import org.candlepin.model.ConsumerType.ConsumerTypeEnum;
import org.candlepin.model.ConsumerTypeCurator;
import org.candlepin.model.ContentAccessPayload;
import org.candlepin.model.ContentOverride;
import org.candlepin.model.DeletedConsumer;
import org.candlepin.model.DeletedConsumerCurator;
import org.candlepin.model.DistributorVersion;
import org.candlepin.model.DistributorVersionCapability;
import org.candlepin.model.DistributorVersionCurator;
import org.candlepin.model.Entitlement;
import org.candlepin.model.EntitlementCurator;
import org.candlepin.model.EntitlementFilterBuilder;
import org.candlepin.model.EnvironmentContentCurator;
import org.candlepin.model.EnvironmentCurator;
import org.candlepin.model.GuestId;
import org.candlepin.model.HypervisorId;
import org.candlepin.model.IdentityCertificate;
import org.candlepin.model.Owner;
import org.candlepin.model.OwnerCurator;
import org.candlepin.model.Pool;
import org.candlepin.model.PoolQuantity;
import org.candlepin.model.Release;
import org.candlepin.model.SCACertificate;
import org.candlepin.model.activationkeys.ActivationKey;
import org.candlepin.model.activationkeys.ActivationKeyCurator;
import org.candlepin.model.exceptions.InvalidOrderKeyException;
import org.candlepin.model.exceptions.ValueTooLargeException;
import org.candlepin.paging.Page;
import org.candlepin.paging.PageRequest;
import org.candlepin.pki.CryptoCapabilitiesException;
import org.candlepin.pki.certs.AnonymousCertificateGenerator;
import org.candlepin.pki.certs.CertificateCreationException;
import org.candlepin.pki.certs.ConcurrentContentPayloadCreationException;
import org.candlepin.pki.certs.IdentityCertificateGenerator;
import org.candlepin.pki.certs.SCACertificateGenerator;
import org.candlepin.pki.certs.SCACertificateGenerator.SCACertificateComponents;
import org.candlepin.policy.SystemPurposeComplianceRules;
import org.candlepin.policy.SystemPurposeComplianceStatus;
import org.candlepin.policy.js.compliance.ComplianceRules;
import org.candlepin.policy.js.compliance.ComplianceStatus;
import org.candlepin.policy.js.compliance.hash.ComplianceFacts;
import org.candlepin.policy.js.consumer.ConsumerRules;
import org.candlepin.resource.dto.AutobindData;
import org.candlepin.resource.dto.ContentAccessListing;
import org.candlepin.resource.server.v1.ConsumerApi;
import org.candlepin.resource.util.CalculatedAttributesUtil;
import org.candlepin.resource.util.ConsumerBindUtil;
import org.candlepin.resource.util.ConsumerCloudDataBuilder;
import org.candlepin.resource.util.ConsumerEnricher;
import org.candlepin.resource.util.ConsumerTypeValidator;
import org.candlepin.resource.util.EntitlementEnvironmentFilter;
import org.candlepin.resource.util.EnvironmentUpdates;
import org.candlepin.resource.util.GuestMigration;
import org.candlepin.resource.util.KeyValueStringParser;
import org.candlepin.resource.util.SubscriptionServiceExceptionTranslator;
import org.candlepin.resource.util.UserServiceExceptionTranslator;
import org.candlepin.resource.validation.DTOValidator;
import org.candlepin.service.EntitlementCertServiceAdapter;
import org.candlepin.service.OwnerServiceAdapter;
import org.candlepin.service.SubscriptionServiceAdapter;
import org.candlepin.service.UserServiceAdapter;
import org.candlepin.service.exception.subscription.SubscriptionServiceException;
import org.candlepin.service.exception.user.UserServiceException;
import org.candlepin.service.model.OwnerInfo;
import org.candlepin.service.model.UserInfo;
import org.candlepin.sync.ExportCreationException;
import org.candlepin.util.ContentOverrideValidator;
import org.candlepin.util.FactValidator;
import org.candlepin.util.PropertyValidationException;
import org.candlepin.util.Util;
import org.candlepin.util.function.CheckedSupplier;

import com.google.inject.persist.Transactional;

import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.jboss.resteasy.annotations.providers.jaxb.Wrapped;
import org.jboss.resteasy.core.ResteasyContext;
import org.jboss.resteasy.spi.HttpRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xnap.commons.i18n.I18n;

import java.io.File;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.persistence.OptimisticLockException;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;



/**
 * API Gateway for Consumers
 */
public class ConsumerResource implements ConsumerApi {

    private static final Logger log = LoggerFactory.getLogger(ConsumerResource.class);

    /** Retry-after header value for when a ConcurrentContentPayloadCreationException occurs*/
    private static final int CONTENT_PAYLOAD_CREATION_EXCEPTION_RETRY_AFTER_TIME = 2;
    private static final DateTimeFormatter SINCE_DATE_FORMATER = DateTimeFormatter
        .ofPattern("EEE, dd MMM yyyy HH:mm:ss z", Locale.US);

    private static final Pattern APPLICATION_JSON_ACCEPT_HEADER_REGEX =
        Pattern.compile("(?:,|^)\\s*application/json\\s*(?:,|$)", Pattern.CASE_INSENSITIVE);


    private final ConsumerCurator consumerCurator;
    private final ConsumerTypeCurator consumerTypeCurator;
    private final ConsumerCloudDataBuilder consumerCloudDataBuilder;
    private final SubscriptionServiceAdapter subAdapter;
    private final EntitlementCurator entitlementCurator;
    private final IdentityCertificateGenerator identityCertificateGenerator;
    private final SCACertificateGenerator scaCertificateGenerator;
    private final AnonymousCertificateGenerator anonymousCertGenerator;
    private final EntitlementCertServiceAdapter entCertAdapter;
    private final ContentAccessManager contentAccessManager;
    private final UserServiceAdapter userService;
    private final I18n i18n;
    private final EventSink sink;
    private final EventFactory eventFactory;
    private final PoolManager poolManager;
    private final PoolService poolService;
    private final RefresherFactory refresherFactory;
    private final ConsumerRules consumerRules;
    private final OwnerCurator ownerCurator;
    private final ActivationKeyCurator activationKeyCurator;
    private final Entitler entitler;
    private final ComplianceRules complianceRules;
    private final SystemPurposeComplianceRules systemPurposeComplianceRules;
    private final DeletedConsumerCurator deletedConsumerCurator;
    private final EnvironmentCurator environmentCurator;
    private final DistributorVersionCurator distributorVersionCurator;
    private final Configuration config;
    private final CalculatedAttributesUtil calculatedAttributesUtil;
    private final ConsumerBindUtil consumerBindUtil;
    private final ManifestManager manifestManager;
    private final FactValidator factValidator;
    private final ConsumerTypeValidator consumerTypeValidator;
    private final ConsumerEnricher consumerEnricher;
    private final Provider<GuestMigration> migrationProvider;
    private final ModelTranslator translator;
    private final JobManager jobManager;
    private final DTOValidator validator;
    private final PrincipalProvider principalProvider;
    private final ContentOverrideValidator coValidator;
    private final ConsumerContentOverrideCurator ccoCurator;
    private final EntitlementCertificateService entCertService;
    private final AnonymousCloudConsumerCurator anonymousConsumerCurator;
    private final AnonymousContentAccessCertificateCurator anonymousCertCurator;
    private final OwnerServiceAdapter ownerService;

    private final EntitlementEnvironmentFilter entitlementEnvironmentFilter;
    private final Pattern consumerSystemNamePattern;
    private final Pattern consumerPersonNamePattern;

    @Inject
    @SuppressWarnings({ "checkstyle:parameternumber" })
    public ConsumerResource(ConsumerCurator consumerCurator,
        ConsumerTypeCurator consumerTypeCurator,
        SubscriptionServiceAdapter subAdapter,
        EntitlementCurator entitlementCurator,
        IdentityCertificateGenerator identityCertificateGenerator,
        EntitlementCertServiceAdapter entCertServiceAdapter,
        I18n i18n,
        EventSink sink,
        EventFactory eventFactory,
        UserServiceAdapter userService,
        PoolManager poolManager,
        RefresherFactory refresherFactory,
        ConsumerRules consumerRules,
        OwnerCurator ownerCurator,
        ActivationKeyCurator activationKeyCurator,
        Entitler entitler,
        ComplianceRules complianceRules,
        SystemPurposeComplianceRules systemPurposeComplianceRules,
        DeletedConsumerCurator deletedConsumerCurator,
        EnvironmentCurator environmentCurator,
        DistributorVersionCurator distributorVersionCurator,
        Configuration config,
        CalculatedAttributesUtil calculatedAttributesUtil,
        ConsumerBindUtil consumerBindUtil,
        ManifestManager manifestManager,
        ContentAccessManager contentAccessManager,
        FactValidator factValidator,
        ConsumerTypeValidator consumerTypeValidator,
        ConsumerEnricher consumerEnricher,
        Provider<GuestMigration> migrationProvider,
        ModelTranslator translator,
        JobManager jobManager,
        DTOValidator validator,
        PrincipalProvider principalProvider,
        ContentOverrideValidator coValidator,
        ConsumerContentOverrideCurator ccoCurator,
        EntitlementCertificateService entCertService,
        PoolService poolService,
        EnvironmentContentCurator environmentContentCurator,
        AnonymousCloudConsumerCurator anonymousConsumerCurator,
        AnonymousContentAccessCertificateCurator anonymousCertCurator,
        OwnerServiceAdapter ownerService,
        SCACertificateGenerator scaCertificateGenerator,
        AnonymousCertificateGenerator anonymousCertGenerator,
        ConsumerCloudDataBuilder consumerCloudDataBuilder) {

        this.consumerCurator = Objects.requireNonNull(consumerCurator);
        this.consumerTypeCurator = Objects.requireNonNull(consumerTypeCurator);
        this.subAdapter = Objects.requireNonNull(subAdapter);
        this.entitlementCurator = Objects.requireNonNull(entitlementCurator);
        this.identityCertificateGenerator = Objects.requireNonNull(identityCertificateGenerator);
        this.entCertAdapter = Objects.requireNonNull(entCertServiceAdapter);
        this.i18n = Objects.requireNonNull(i18n);
        this.sink = Objects.requireNonNull(sink);
        this.eventFactory = Objects.requireNonNull(eventFactory);
        this.userService = Objects.requireNonNull(userService);
        this.poolManager = Objects.requireNonNull(poolManager);
        this.refresherFactory = Objects.requireNonNull(refresherFactory);
        this.consumerRules = Objects.requireNonNull(consumerRules);
        this.ownerCurator = Objects.requireNonNull(ownerCurator);
        this.activationKeyCurator = Objects.requireNonNull(activationKeyCurator);
        this.entitler = Objects.requireNonNull(entitler);
        this.complianceRules = Objects.requireNonNull(complianceRules);
        this.systemPurposeComplianceRules = Objects.requireNonNull(systemPurposeComplianceRules);
        this.deletedConsumerCurator = Objects.requireNonNull(deletedConsumerCurator);
        this.environmentCurator = Objects.requireNonNull(environmentCurator);
        this.distributorVersionCurator = Objects.requireNonNull(distributorVersionCurator);
        this.config = Objects.requireNonNull(config);
        this.calculatedAttributesUtil = Objects.requireNonNull(calculatedAttributesUtil);
        this.consumerBindUtil = Objects.requireNonNull(consumerBindUtil);
        this.manifestManager = Objects.requireNonNull(manifestManager);
        this.contentAccessManager = Objects.requireNonNull(contentAccessManager);
        this.factValidator = Objects.requireNonNull(factValidator);
        this.consumerTypeValidator = Objects.requireNonNull(consumerTypeValidator);
        this.consumerEnricher = Objects.requireNonNull(consumerEnricher);
        this.migrationProvider = Objects.requireNonNull(migrationProvider);
        this.translator = Objects.requireNonNull(translator);
        this.jobManager = Objects.requireNonNull(jobManager);
        this.validator = Objects.requireNonNull(validator);
        this.principalProvider = Objects.requireNonNull(principalProvider);
        this.coValidator = Objects.requireNonNull(coValidator);
        this.ccoCurator = Objects.requireNonNull(ccoCurator);
        this.entCertService = Objects.requireNonNull(entCertService);
        this.poolService = Objects.requireNonNull(poolService);
        this.anonymousConsumerCurator = Objects.requireNonNull(anonymousConsumerCurator);
        this.anonymousCertCurator = Objects.requireNonNull(anonymousCertCurator);
        this.ownerService = Objects.requireNonNull(ownerService);
        this.scaCertificateGenerator = Objects.requireNonNull(scaCertificateGenerator);
        this.anonymousCertGenerator = Objects.requireNonNull(anonymousCertGenerator);
        this.consumerCloudDataBuilder = Objects.requireNonNull(consumerCloudDataBuilder);

        this.entitlementEnvironmentFilter = new EntitlementEnvironmentFilter(
            entitlementCurator, environmentContentCurator);
        this.consumerPersonNamePattern = Pattern.compile(config.getString(
            ConfigProperties.CONSUMER_PERSON_NAME_PATTERN));
        this.consumerSystemNamePattern = Pattern.compile(config.getString(
            ConfigProperties.CONSUMER_SYSTEM_NAME_PATTERN));
    }

    /**
     * Validates the specified owner key and resolves it to an Owner object. If the key is not valid
     * or cannot be resolved to an organization, this method throws a NotFoundException
     *
     * @param ownerKey
     *  the key of the owner to validate and resolve
     *
     * @throws NotFoundException
     *  if the provided key cannot be resolved to an Owner
     *
     * @return
     *  the resolved owner object
     */
    private Owner validateOwnerKey(String ownerKey) {
        Owner owner = this.ownerCurator.getByKey(ownerKey);
        if (owner == null) {
            throw new NotFoundException(i18n.tr("Organization {0} does not exist", ownerKey));
        }

        return owner;
    }

    @Override
    @Transactional
    @RootResource.LinkedResource
    public Stream<ContentOverrideDTO> listConsumerContentOverrides(@Verify(Consumer.class) String consumerUuid) {
        Consumer consumer = this.consumerCurator.verifyAndLookupConsumer(consumerUuid);

        return this.ccoCurator.getLayeredContentOverrides(consumer.getId())
            .stream()
            .map(this.translator.getStreamMapper(ContentOverride.class, ContentOverrideDTO.class));
    }

    /**
     * Placeholder endpoint to expose packages link on the root resource.
     *
     * @param consumerUuid the UUID of the consumer
     *
     * @throws NotImplementedException always, as this feature is not implemented
     */
    @Override
    @Transactional
    @RootResource.LinkedResource
    public org.candlepin.dto.api.server.v1.ExceptionMessage getConsumerPackages(String consumerUuid) {
        throw new NotImplementedException(
            this.i18n.tr("Consumer package profile uploads are not implemented"));
    }

    @Override
    @Transactional
    public Stream<ContentOverrideDTO> addConsumerContentOverrides(@Verify(Consumer.class) String consumerUuid,
        List<ContentOverrideDTO> entries) {
        // Validate our input
        Consumer consumer = this.consumerCurator.verifyAndLookupConsumer(consumerUuid);
        this.coValidator.validate(entries);

        List<ConsumerContentOverride> overrides = entries.stream()
            .map(dto -> new ConsumerContentOverride()
                .setConsumer(consumer)
                .setContentLabel(dto.getContentLabel())
                .setName(dto.getName())
                .setValue(dto.getValue()))
            .toList();

        Map<String, Map<String, ConsumerContentOverride>> overrideMap = this.ccoCurator
            .retrieveAll(consumer, overrides);

        try {
            for (ConsumerContentOverride inbound : overrides) {
                ConsumerContentOverride existing = overrideMap
                    .getOrDefault(inbound.getContentLabel(), Map.of())
                    .get(inbound.getName());

                if (existing != null) {
                    existing.setValue(inbound.getValue());
                    this.ccoCurator.merge(existing);
                }
                else {
                    this.ccoCurator.create(inbound);
                }
            }
        }
        catch (RuntimeException e) {
            // Make sure we clear all pending changes, since we don't want to risk storing only a
            // portion of the changes.
            this.ccoCurator.clear();

            // Re-throw the exception
            throw e;
        }

        consumer.setUpdated(new Date());
        this.ccoCurator.flush();

        // Hibernate typically persists automatically before executing a query against a table with
        // pending changes, but if it doesn't, we can add a flush here to make sure this outputs the
        // correct values
        return this.ccoCurator.getList(consumer)
            .stream()
            .map(this.translator.getStreamMapper(ConsumerContentOverride.class, ContentOverrideDTO.class));
    }

    @Override
    @Transactional
    public Stream<ContentOverrideDTO> deleteConsumerContentOverrides(@Verify(Consumer.class) String consumerUuid,
        List<ContentOverrideDTO> entries) {
        Consumer consumer = this.consumerCurator.verifyAndLookupConsumer(consumerUuid);

        if (entries.size() == 0) {
            this.ccoCurator.removeByParent(consumer);
        }
        else {
            for (ContentOverrideDTO dto : entries) {
                String label = dto.getContentLabel();
                if (StringUtils.isBlank(label)) {
                    this.ccoCurator.removeByParent(consumer);
                }
                else {
                    String name = dto.getName();
                    if (StringUtils.isBlank(name)) {
                        this.ccoCurator.removeByContentLabel(consumer, dto.getContentLabel());
                    }
                    else {
                        this.ccoCurator.removeByName(consumer, dto.getContentLabel(), name);
                    }
                }
            }
        }

        consumer.setUpdated(new Date());
        this.ccoCurator.flush();

        return this.ccoCurator.getList(consumer)
            .stream()
            .map(this.translator.getStreamMapper(ConsumerContentOverride.class, ContentOverrideDTO.class));
    }

    /**
     * Sanitizes inbound consumer facts, truncating long facts and dropping invalid or untracked
     * facts. The consumer DTO will be updated in-place.
     *
     * @param consumerDTO
     *  The consumer DTO to populate with sanitized facts
     */
    private void sanitizeConsumerFacts(ConsumerDTO consumerDTO) {
        if (consumerDTO != null) {
            Map<String, String> facts = consumerDTO.getFacts();

            if (facts != null && facts.size() > 0) {
                log.debug("Sanitizing facts for consumer {}", consumerDTO.getName());
                Map<String, String> sanitized = sanitizeConsumerFacts(facts);
                consumerDTO.setFacts(sanitized);
            }
        }
    }

    /**
     * Sanitizes inbound consumer facts, truncating long facts and dropping invalid or untracked
     * facts. The consumer will be updated in-place.
     *
     * @param consumer
     *  The entity to populate with sanitized facts
     */
    // TODO: FIXME: This should not be public, nor should this logic be shared with other resources. If
    // we have common functionality needed by several resources, that is a very clear sign we need to
    // move the logic to a shared controller rather than coupling our resources together in a clunky way.
    public void sanitizeConsumerFacts(Consumer consumer) {
        if (consumer != null) {
            Map<String, String> facts = consumer.getFacts();

            if (facts != null && facts.size() > 0) {
                log.debug("Sanitizing facts for consumer {}", consumer.getName());
                Map<String, String> sanitized = sanitizeConsumerFacts(facts);
                consumer.setFacts(sanitized);
            }
        }
    }

    /**
     * Sanitizes inbound consumer facts, truncating long facts and dropping invalid or untracked facts.
     *
     * @param facts the facts that are to be sanitized
     *
     * @return the sanitized facts
     */
    private Map<String, String> sanitizeConsumerFacts(Map<String, String> facts) {
        Map<String, String> sanitized = new HashMap<>();
        Set<String> lowerCaseKeys = new HashSet<>();

        String factPattern = config.getString(ConfigProperties.CONSUMER_FACTS_MATCHER);
        Pattern pattern = Pattern.compile(factPattern);

        for (Map.Entry<String, String> fact : facts.entrySet()) {
            String key = fact.getKey();
            String value = fact.getValue();

            // Check for null fact keys (discard and continue)
            if (key == null) {
                log.warn("  Consumer contains a fact using a null key. Discarding fact...");
                continue;
            }

            // facts are case insensitive
            String lowerCaseKey = key.toLowerCase();
            if (lowerCaseKeys.contains(lowerCaseKey)) {
                log.warn("  Consumer contains duplicate fact. Discarding fact \"{}\"" +
                    " with value \"{}\"", key, value);
                continue;
            }

            // Check for fact match (discard and continue)
            if (!pattern.matcher(key).matches()) {
                log.debug("  Consumer fact \"{}\" does not match pattern \"{}\"", key, factPattern);
                log.debug("  Discarding fact \"{}\"...", key);
                continue;
            }

            // Check for long keys or values, truncating as necessary
            if (key.length() > FactValidator.FACT_MAX_LENGTH) {
                key = key.substring(0, FactValidator.FACT_MAX_LENGTH - 3) + "...";
            }

            if (value != null && value.length() > FactValidator.FACT_MAX_LENGTH) {
                value = value.substring(0, FactValidator.FACT_MAX_LENGTH - 3) + "...";
            }

            // Validate fact (discarding malformed facts) (discard and continue)
            try {
                this.factValidator.validate(key, value);
            }
            catch (PropertyValidationException e) {
                log.warn("  {}", e.getMessage(), e);
                log.warn("  Discarding fact \"{}\"...", key);
                continue;
            }

            sanitized.put(key, value);
            lowerCaseKeys.add(lowerCaseKey);
        }

        return sanitized;
    }

    @Override
    @Transactional
    @Wrapped(element = "consumers")
    @SuppressWarnings("checkstyle:indentation")
    public Stream<ConsumerDTOArrayElement> searchConsumers(
        String username,
        Set<String> typeLabels,
        String ownerKey,
        List<String> uuids,
        List<String> hypervisorIds,
        OffsetDateTime checkedInSince,
        String registrationAuthenticationMethod,
        List<String> facts,
        String environmentId,
        Integer page,
        Integer perPage,
        String order,
        String sortBy) {

        if (!(environmentId == null || environmentId.isEmpty()) && (ownerKey == null || ownerKey.isEmpty())) {
            throw new BadRequestException(i18n.tr("The 'environmentId' query parameter cannot be " +
                "used without also specifying the 'owner' query parameter."));
        }

        if ((username == null || username.isEmpty()) &&
            (typeLabels == null || typeLabels.isEmpty()) &&
            (ownerKey == null || ownerKey.isEmpty()) &&
            (uuids == null || uuids.isEmpty()) &&
            (hypervisorIds == null || hypervisorIds.isEmpty()) &&
            (facts == null || facts.isEmpty()) &&
            (checkedInSince == null) &&
            (environmentId == null || environmentId.isEmpty())) {

            throw new BadRequestException(i18n.tr("Must specify at least one search criteria."));
        }

        Owner owner = ownerKey != null ? this.validateOwnerKey(ownerKey) : null;
        List<ConsumerType> types = this.consumerTypeValidator.findAndValidateTypeLabels(typeLabels);

        ConsumerQueryArguments queryArgs = new ConsumerQueryArguments()
            .setOwner(owner)
            .setUsername(username)
            .setUuids(uuids)
            .setTypes(types)
            .setHypervisorIds(hypervisorIds)
            .setCheckedInSince(Util.toDate(checkedInSince))
            .setEnvironmentId(environmentId);

        new KeyValueStringParser(this.i18n).parseKeyValuePairs(facts)
            .forEach(kvpair -> queryArgs.addFact(kvpair.getKey(), kvpair.getValue()));

        long count = this.consumerCurator.getConsumerCount(queryArgs);
        log.debug("Consumer query will fetch {} consumers", count);

        // Do paging bits, if necessary
        PageRequest pageRequest = ResteasyContext.getContextData(PageRequest.class);
        if (pageRequest != null) {
            Page<Stream<ConsumerDTOArrayElement>> pageResponse = new Page<>();
            pageResponse.setPageRequest(pageRequest);

            if (pageRequest.isPaging()) {
                queryArgs.setOffset((pageRequest.getPage() - 1) * pageRequest.getPerPage())
                    .setLimit(pageRequest.getPerPage());
            }

            if (pageRequest.getSortBy() != null) {
                boolean reverse = pageRequest.getOrder() == PageRequest.Order.DESCENDING;
                queryArgs.addOrder(pageRequest.getSortBy(), reverse);
            }

            pageResponse.setMaxRecords((int) count);

            // Store the page for the LinkHeaderResponseFilter
            ResteasyContext.pushContext(Page.class, pageResponse);
        }
        // If no paging was specified, force a limit on amount of results
        else {
            int maxSize = config.getInt(ConfigProperties.PAGING_MAX_PAGE_SIZE);
            if (count > maxSize) {
                String errmsg = this.i18n.tr("This endpoint does not support returning more than {0} " +
                    "results at a time, please use paging.", maxSize);
                throw new BadRequestException(errmsg);
            }
        }

        try {
            return this.consumerCurator.findConsumers(queryArgs).stream()
                .map(this.translator.getStreamMapper(Consumer.class, ConsumerDTOArrayElement.class));
        }
        catch (InvalidOrderKeyException e) {
            throw new BadRequestException(e.getMessage(), e);
        }
    }

    @Override
    @Transactional
    public void consumerExists(@Verify(Consumer.class) String uuid) {
        if (!consumerCurator.doesConsumerExist(uuid)) {
            throw new NotFoundException(i18n.tr("Consumer with id {0} could not be found.", uuid));
        }
    }

    @Override
    @Transactional
    public Response consumerExistsBulk(Set<String> consumerUuids) {
        if (consumerUuids != null && !consumerUuids.isEmpty()) {
            Set<String> existingUuids = consumerCurator.getExistingConsumerUuids(consumerUuids);
            consumerUuids.removeAll(existingUuids);

            if (consumerUuids.isEmpty()) {
                return Response.status(Response.Status.NO_CONTENT).build();
            }
            else {
                return Response.status(Response.Status.NOT_FOUND)
                    .entity(consumerUuids).build();
            }
        }
        else {
            throw new BadRequestException(i18n.tr("No UUIDs provided."));
        }
    }

    @Override
    @Transactional
    public ConsumerDTO getConsumer(@Verify(Consumer.class) String uuid) {
        Consumer consumer = consumerCurator.verifyAndLookupConsumer(uuid);

        if (consumer != null) {
            IdentityCertificate idcert = consumer.getIdCert();

            if (idcert != null) {
                Date expire = idcert.getSerial().getExpiration();
                int days = config.getInt(ConfigProperties.IDENTITY_CERT_EXPIRY_THRESHOLD);
                Date futureExpire = Util.addDaysToDt(days);
                // if expiration is within 90 days, regenerate it
                log.debug("Threshold [{}] expires on [{}] futureExpire [{}]", days, expire, futureExpire);

                if (expire.before(futureExpire)) {
                    log.info("Regenerating identity certificate for consumer: {}, expiry: {}", uuid, expire);
                    consumer = this.regenerateIdentityCertificate(consumer);
                }
            }
            else {
                // When anonymous orgs get claimed, identity certs are revoked, so we need to regenerate
                // them for cloud VM consumers that check in right after the claiming happened.
                //
                // Also, because there is a case where a hypervisor may not be (yet, or at all) a registered
                // system it may not have an identity certificate, we don't want to generate one for it.
                // Here we're making the (reasonably safe) assumption that a hypervisor being run as a
                // cloud VM is not a realistic setup.
                if (!this.consumerTypeCurator.getConsumerType(consumer).isType(ConsumerTypeEnum.HYPERVISOR)) {
                    log.info("Regenerating identity certificate for consumer with null identity cert: {}",
                        uuid);
                    consumer = this.regenerateIdentityCertificate(consumer);
                }
            }

            // enrich with installed product data
            this.consumerEnricher.enrich(consumer);
        }

        return this.translator.translate(consumer, ConsumerDTO.class);
    }

    @Override
    @Transactional
    public ContentAccessDTO getContentAccessForConsumer(@Verify(Consumer.class) String uuid) {
        Consumer consumer = consumerCurator.verifyAndLookupConsumer(uuid);

        Predicate<String> predicate = (str) -> str != null && !str.isEmpty();

        String caMode = Util.firstOf(predicate,
            consumer.getContentAccessMode(),
            consumer.getOwner().getContentAccessMode(),
            ContentAccessMode.getDefault().toDatabaseValue());

        String caList = Util.firstOf(predicate,
            consumer.getOwner().getContentAccessModeList(),
            ContentAccessManager.defaultContentAccessModeList());

        return new ContentAccessDTO()
            .contentAccessMode(caMode)
            .contentAccessModeList(Util.toList(caList));
    }

    /**
     * Populates the specified entity with data from the provided DTO, during consumer creation (not update).
     * This method will not set the ID, entitlementStatus, complianceStatusHash, idCert, entitlements and
     * keyPair, because clients are not allowed to create or update those properties.
     *
     * while autoheal is populated, it is overridden in create method.
     *
     * owner is not populated because create populates it differently.
     *
     * @param entity
     *  The entity instance to populate
     *
     * @param dto
     *  The DTO containing the data with which to populate the entity
     *
     * @throws IllegalArgumentException
     *  if either entity or dto are null
     */
    @SuppressWarnings("checkstyle:methodlength")
    private void populateEntity(Consumer entity, ConsumerDTO dto) {
        if (entity == null) {
            throw new IllegalArgumentException("the consumer model entity is null");
        }

        if (dto == null) {
            throw new IllegalArgumentException("the consumer dto is null");
        }

        if (dto.getCreated() != null) {
            entity.setCreated(Util.toDate(dto.getCreated()));
        }

        if (dto.getName() != null) {
            entity.setName(dto.getName());
        }

        if (dto.getUuid() != null) {
            entity.setUuid(dto.getUuid());
        }

        if (dto.getFacts() != null) {
            entity.setFacts(dto.getFacts());
        }

        if (dto.getUsername() != null) {
            entity.setUsername(dto.getUsername());
        }

        if (dto.getServiceLevel() != null) {
            entity.setServiceLevel(dto.getServiceLevel());
        }

        if (dto.getRole() != null) {
            entity.setRole(dto.getRole());
        }

        if (dto.getUsage() != null) {
            entity.setUsage(dto.getUsage());
        }

        if (dto.getServiceType() != null) {
            entity.setServiceType(dto.getServiceType());
        }

        if (dto.getAddOns() != null) {
            entity.setAddOns(dto.getAddOns());
        }

        if (dto.getReleaseVer() != null) {
            entity.setReleaseVer(new Release(dto.getReleaseVer().getReleaseVer()));
        }

        if (dto.getLastCheckin() != null) {
            entity.setLastCheckin(Util.toDate(dto.getLastCheckin()));
        }

        if (dto.getCapabilities() != null) {
            Set<ConsumerCapability> capabilities = populateCapabilities(entity, dto);
            entity.setCapabilities(capabilities);
        }

        if (dto.getGuestIds() != null) {
            List<GuestId> guestIds = new ArrayList<>();
            for (GuestIdDTO guestIdDTO : dto.getGuestIds()) {
                if (guestIdDTO != null) {
                    guestIds.add(new GuestId(guestIdDTO.getGuestId(),
                        entity,
                        guestIdDTO.getAttributes()));
                }
            }
            entity.setGuestIds(guestIds);
        }

        if (dto.getHypervisorId() != null && entity.getOwnerId() != null) {
            HypervisorId hid = new HypervisorId()
                .setOwner(this.ownerCurator.findOwnerById(entity.getOwnerId()))
                .setConsumer(entity)
                .setHypervisorId(dto.getHypervisorId().getHypervisorId())
                .setReporterId(dto.getHypervisorId().getReporterId());

            entity.setHypervisorId(hid);
        }

        if (dto.getHypervisorId() == null &&
            getFactValue(dto.getFacts(), Consumer.Facts.DMI_SYSTEM_UUID) != null &&
            !"true".equals(getFactValue(dto.getFacts(), Consumer.Facts.VIRT_IS_GUEST)) &&
            entity.getOwnerId() != null) {

            HypervisorId hid = new HypervisorId()
                .setOwner(this.ownerCurator.findOwnerById(entity.getOwnerId()))
                .setConsumer(entity)
                .setHypervisorId(this.getFactValue(dto.getFacts(), Consumer.Facts.DMI_SYSTEM_UUID));

            entity.setHypervisorId(hid);
        }

        if (dto.getContentTags() != null) {
            entity.setContentTags(dto.getContentTags());
        }

        if (dto.getAutoheal() != null) {
            entity.setAutoheal(dto.getAutoheal());
        }

        if (dto.getAnnotations() != null) {
            entity.setAnnotations(dto.getAnnotations());
        }

        if (dto.getInstalledProducts() != null) {
            Set<ConsumerInstalledProduct> installedProducts = populateInstalledProducts(entity, dto);
            entity.setInstalledProducts(installedProducts);
        }
    }

    /**
     * Utility method that translates a ConsumerDTO's capabilities to Consumer model entity capabilities.
     *
     * @param entity the Consumer model entity which the capabilities are to reference
     *
     * @param dto the ConsumerDTO whose capabilities we want to translate
     *
     * @return the model entity ConsumerCapabilities set that was created
     */
    private Set<ConsumerCapability> populateCapabilities(Consumer entity, ConsumerDTO dto) {
        return dto.getCapabilities().stream()
            .filter(Objects::nonNull)
            .map(cdto -> new ConsumerCapability(cdto.getName()))
            .collect(Collectors.toSet());
    }

    /**
     * Utility method that translates a ConsumerDTO's installed products to
     * Consumer model entity installed products.
     *
     * @param entity the Consumer model entity which the installed products are to reference
     *
     * @param dto the ConsumerDTO whose installed products we want to translate
     *
     * @return the model entity ConsumerInstalledProduct set that was created
     */
    private Set<ConsumerInstalledProduct> populateInstalledProducts(Consumer entity, ConsumerDTO dto) {
        Set<ConsumerInstalledProduct> installedProducts = new HashSet<>();

        for (ConsumerInstalledProductDTO installedProductDTO : dto.getInstalledProducts()) {
            if (installedProductDTO != null) {
                ConsumerInstalledProduct installedProduct = new ConsumerInstalledProduct()
                    .setProductId(installedProductDTO.getProductId())
                    .setProductName(installedProductDTO.getProductName())
                    .setVersion(installedProductDTO.getVersion())
                    .setArch(installedProductDTO.getArch())
                    .setStatus(installedProductDTO.getStatus())
                    .setStartDate(Util.toDate(installedProductDTO.getStartDate()))
                    .setEndDate(Util.toDate(installedProductDTO.getEndDate()));

                installedProducts.add(installedProduct);
            }
        }

        return installedProducts;
    }

    @Override
    @Transactional
    @SecurityHole(activationKey = true, autoregToken = true)
    public ConsumerDTO createConsumer(ConsumerDTO dto, String userName, String ownerKey,
        String activationKeys, Boolean identityCertCreation) {

        this.validator.validateCollectionElementsNotNull(dto::getInstalledProducts,
            dto::getGuestIds, dto::getCapabilities);

        // The UUID validation is placed before hypervisor matching, so an invalid UUID is always rejected
        if (dto.getUuid() != null && !Util.isUuid(dto.getUuid())) {
            throw new BadRequestException(this.i18n.tr("Consumer UUID must be in UUID format."));
        }

        Principal principal = this.principalProvider.get();

        // Resolve or create owner if needed
        Owner owner = setupOwner(principal, ownerKey);

        // fix for duplicate hypervisor/consumer problem
        Consumer consumer = null;
        if (config.getBoolean(ConfigProperties.USE_SYSTEM_UUID_FOR_MATCHING) &&
            getFactValue(dto.getFacts(), Consumer.Facts.DMI_SYSTEM_UUID) != null &&
            !"true".equalsIgnoreCase(getFactValue(dto.getFacts(), Consumer.Facts.VIRT_IS_GUEST))) {

            consumer = consumerCurator.getHypervisor(
                getFactValue(dto.getFacts(), Consumer.Facts.DMI_SYSTEM_UUID), owner.getId());
            if (consumer != null) {
                consumer.setIdCert(generateIdCert(consumer, false));
                this.updateConsumer(consumer.getUuid(), dto);
                return translator.translate(consumer, ConsumerDTO.class);
            }
        }

        if (dto.getType() == null) {
            throw new BadRequestException(i18n.tr("Unit type must be specified."));
        }

        ConsumerType ctype = this.consumerTypeCurator.getByLabel(dto.getType().getLabel());
        if (ctype == null) {
            throw new BadRequestException(i18n.tr("Invalid unit type: {0}", dto.getType().getLabel()));
        }

        Consumer created = createConsumerFromDTO(dto, ctype, principal, userName, owner, activationKeys,
            identityCertCreation);
        created.setConsumerCloudData(consumerCloudDataBuilder.build(created).orElse(null));

        if (principal instanceof AnonymousCloudConsumerPrincipal anonymPrincipal) {
            AnonymousCloudConsumer anonCloudConsumer = anonymPrincipal.getAnonymousCloudConsumer();
            anonymousCertCurator.delete(anonCloudConsumer.getContentAccessCert());
            anonymousConsumerCurator.delete(anonCloudConsumer);
        }

        return this.translator.translate(created, ConsumerDTO.class);
    }

    // TODO: FIXME: This method is only public due to it being called directly by tests. Refactor the
    // tests to not be invoking individual methods like this and stick to the testing the public interface
    // directly. Implementation details leaking into tests makes for very brittle and unreliable tests.
    public Consumer createConsumerFromDTO(ConsumerDTO consumer, ConsumerType type, Principal principal,
        String userName, Owner owner, String activationKeys, boolean identityCertCreation) {

        validateOnKeyStrings(activationKeys, owner.getKey(), userName);
        List<ActivationKey> keys = findActivationKeysInOrder(owner, activationKeys);

        userName = setUserName(consumer, principal, userName);
        validateConsumerName(consumer, type);

        validateViaConsumerType(consumer, type, keys, owner, userName, principal);

        if (consumer.getAutoheal() != null) {
            consumer.setAutoheal(consumer.getAutoheal());
        }
        else {
            consumer.setAutoheal(true); // this is the default
        }

        // Sanitize the inbound facts
        this.sanitizeConsumerFacts(consumer);

        Consumer consumerToCreate = new Consumer();

        consumerToCreate.setOwner(owner);
        consumerToCreate.setRegistrationAuthenticationMethod(
            principal.getAuthenticationMethod() == null ?
                null :
                principal.getAuthenticationMethod().getDescription());

        this.populateEntity(consumerToCreate, consumer);
        consumerToCreate.setType(type);

        HypervisorId hvsrId = consumerToCreate.getHypervisorId();
        if (hvsrId != null && hvsrId.getHypervisorId() != null && !hvsrId.getHypervisorId().isEmpty()) {
            // If a hypervisorId is supplied, make sure the consumer and owner are correct
            hvsrId.setConsumer(consumerToCreate);
            hvsrId.setOwner(owner);
        }

        updateCapabilities(consumerToCreate, null);
        logNewConsumerDebugInfo(consumerToCreate, keys, type);

        this.setContentAccessMode(consumer, type, owner, consumerToCreate);

        Set<ConsumerActivationKey> consumerAks = keys.stream()
            .map(key -> new ConsumerActivationKey(key.getId(), key.getName()))
            .collect(Collectors.toSet());

        consumerToCreate.setActivationKeys(consumerAks);

        try {
            CryptographicCapabilitiesDTO cryptoCapabilities = consumer.getCryptographicCapabilities();
            if (cryptoCapabilities != null) {
                consumerToCreate.setSupportedKeyAlgorithmOids(cryptoCapabilities.getKeyAlgorithms());
                consumerToCreate.setSupportedSignatureAlgorithmOids(
                    cryptoCapabilities.getSignatureAlgorithms());
            }
        }
        catch (ValueTooLargeException e) {
            throw new BadRequestException(i18n.tr("Unable to persist consumer: cryptographic capabilities " +
                "exceed data storage capabilities"));
        }

        try {
            Date createdDate = consumerToCreate.getCreated();
            Date lastCheckIn = consumerToCreate.getLastCheckin();

            this.updateEnvironments(consumer, consumerToCreate, false);

            // create sets created to current time.
            consumerToCreate = consumerCurator.create(consumerToCreate);

            //  If we sent in a created date, we want it persisted at the update below
            if (createdDate != null) {
                consumerToCreate.setCreated(createdDate);
            }

            if (lastCheckIn != null) {
                log.info("Creating with specific last check-in time: {}", lastCheckIn);
                consumerToCreate.setLastCheckin(lastCheckIn);
            }

            if (identityCertCreation) {
                IdentityCertificate idCert = generateIdCert(consumerToCreate, false);
                consumerToCreate.setIdCert(idCert);
            }

            sink.emitConsumerCreated(consumerToCreate);

            // Update syspurpose data
            // Note: this must come before activation key handling, as syspurpose details on the
            // activation keys have higher priority than those on consumer
            this.updateSystemPurposeData(consumer, consumerToCreate);

            // If no service level was specified, and the owner has a default set, use it:
            String csl = consumerToCreate.getServiceLevel();
            if ((csl == null || csl.isEmpty())) {
                consumerToCreate.setServiceLevel(owner.getDefaultServiceLevel() != null ?
                    owner.getDefaultServiceLevel() :
                    "");
            }

            if (keys.size() > 0) {
                consumerBindUtil.handleActivationKeys(consumerToCreate, keys, owner.isAutobindDisabled());
            }

            // This should update compliance on consumerToCreate, but not call the curator
            complianceRules.getStatus(consumerToCreate, null, false, false);
            systemPurposeComplianceRules.getStatus(consumerToCreate, consumerToCreate.getEntitlements(),
                null, false);
            consumerToCreate = consumerCurator.update(consumerToCreate);

            log.info("Consumer {} created in org {}",
                consumerToCreate.getUuid(), consumerToCreate.getOwnerId());

            return consumerToCreate;
        }
        catch (CandlepinException ce) {
            // If it is one of ours, rethrow it.
            throw ce;
        }
        catch (Exception e) {
            log.error("Problem creating unit:", e);
            throw new BadRequestException(i18n.tr("Problem creating unit {0}", consumer), e);
        }
    }

    /**
     * We need to make sure the requested keys are available. In addition, the order in
     *  which they are specified in the call should be maintained for their later application.
     *
     * @param owner Owner to filter on
     * @param keyStrings Comma-delimited list of activation key names
     * @return List of found activation keys in the same order as the keystring
     */
    private List<ActivationKey> findActivationKeysInOrder(Owner owner, String keyStrings) {
        if (keyStrings == null || keyStrings.isEmpty()) {
            return Collections.emptyList();
        }

        LinkedHashMap<String, ActivationKey> keys = new LinkedHashMap<>();
        for (String keyname : keyStrings.split("\\s*,\\s*")) {
            keys.put(keyname, null);
        }

        this.activationKeyCurator.findByKeyNames(owner.getKey(), keys.keySet())
            .forEach(key -> keys.put(key.getName(), key));

        Predicate<Map.Entry<String, ActivationKey>> keyFilter = entry -> {
            if (entry.getValue() == null) {
                log.warn("Activation key \"{}\" not found for organization \"{}\".",
                    entry.getKey(), owner.getKey());
                return false;
            }
            return true;
        };

        return keys.entrySet().stream()
            .filter(keyFilter)
            .map(Map.Entry::getValue)
            .collect(Collectors.toList());
    }

    /**
     * Validates the incoming content access mode value and sets it on the destination consumer if
     * necessary.
     *
     * @param srcConsumer
     *  the consumer DTO containing the requested content access mode
     *
     * @param ctype
     *  the consumer's type
     *
     * @param owner
     *  the owner of the consumer being updated
     *
     * @param dstConsumer
     *  the destination consumer entity to update
     *
     * @throws BadRequestException
     *  if the requested content access mode is invalid or otherwise cannot be set on the consumer
     */
    private void setContentAccessMode(ConsumerDTO srcConsumer, ConsumerType ctype, Owner owner,
        Consumer dstConsumer) throws BadRequestException {

        String caMode = srcConsumer.getContentAccessMode();

        if (ctype.isManifest()) {
            if (caMode == null) {
                // ENT-3755: Use the "best available" if nothing was provided
                ContentAccessMode best = owner.isAllowedContentAccessMode(ContentAccessMode.ORG_ENVIRONMENT) ?
                    ContentAccessMode.ORG_ENVIRONMENT :
                    ContentAccessMode.ENTITLEMENT;

                caMode = best.toDatabaseValue();
            }
            else if (caMode.isEmpty()) {
                // Clear consumer's content access mode and defer to the org's instead
                caMode = null;
            }
            else {
                // Validate user's choice and use it if possible
                if (!owner.isAllowedContentAccessMode(caMode)) {
                    throw new BadRequestException(
                        i18n.tr("The consumer cannot use the supplied content access mode."));
                }
            }

            dstConsumer.setContentAccessMode(caMode);
        }
        else {
            if (caMode != null && !caMode.isEmpty()) {
                throw new BadRequestException(
                    i18n.tr("The consumer cannot be assigned a content access mode."));
            }
        }
    }

    private void validateOnKeyStrings(String keyString, String ownerKey, String userName) {
        if (keyString != null && !keyString.isEmpty()) {
            if (ownerKey == null) {
                throw new BadRequestException(i18n.tr("Org required to register with activation keys."));
            }

            if (userName != null) {
                throw new BadRequestException(i18n.tr("Cannot specify username with activation keys."));
            }
        }
    }

    private void validateViaConsumerType(ConsumerDTO consumer, ConsumerType type, List<ActivationKey> keys,
        Owner owner, String userName, Principal principal) {
        if (type.isType(ConsumerTypeEnum.PERSON)) {
            if (keys.size() > 0) {
                throw new BadRequestException(
                    i18n.tr("A unit type of \"person\" cannot be used with activation keys"));
            }

            verifyPersonConsumer(consumer, type, owner, userName, principal);
        }

        HttpRequest httpRequest = ResteasyContext.getContextData(HttpRequest.class);
        if (httpRequest != null) {
            List<String> userAgent = httpRequest.getHttpHeaders().getRequestHeader("user-agent");
            if (type.isManifest() && userAgent != null &&
                userAgent.size() > 0 && userAgent.get(0).startsWith("RHSM/")) {
                throw new BadRequestException(
                    i18n.tr("You may not create a manifest consumer via Subscription Manager."));
            }
        }
    }

    private String setUserName(ConsumerDTO consumer, Principal principal, String userName) {
        if (userName == null) {
            userName = principal.getUsername();
        }

        if (userName != null) {
            consumer.setUsername(userName);
        }

        return userName;
    }

    private void populateCapabilities(Consumer consumer, Collection<DistributorVersionCapability> dvcs) {
        Stream<DistributorVersionCapability> cstream = dvcs != null ? dvcs.stream() : Stream.of();
        Set<ConsumerCapability> ccaps = cstream.filter(Objects::nonNull)
            .map(dvc -> new ConsumerCapability(dvc.getName()))
            .collect(Collectors.toSet());

        consumer.setCapabilities(ccaps);
    }

    private boolean updateCapabilities(Consumer existing, ConsumerDTO update) {
        boolean change = false;
        if (update == null) {
            // create
            if ((existing.getCapabilities() == null || existing.getCapabilities().isEmpty()) &&
                existing.getFact(Consumer.Facts.DISTRIBUTOR_VERSION) != null) {

                DistributorVersion distributorVersion = distributorVersionCurator
                    .findByName(existing.getFact(Consumer.Facts.DISTRIBUTOR_VERSION));

                Set<DistributorVersionCapability> capabilities = null;
                if (distributorVersion != null) {
                    capabilities = distributorVersion.getCapabilities();
                }

                this.populateCapabilities(existing, capabilities);
                change = true;
            }
        }
        else {
            // update

            // TODO: FIXME:
            // This update process seems weird, and potentially broken. We only populate distributor-
            // version-based capabilities when the capabilities are null (i.e. not sent up in the
            // update) AND the update includes facts AND those facts include the distributor version
            // -- even in cases where the DV fact is not net-new (i.e. adding, removing, or changing
            // a different fact). Additionally, we don't just populate DV facts in this case, we
            // entirely overwrite any existing capabilities that may have been set in the past.
            //
            // It seems like a better option here would be to always check the DV fact, and ensure
            // the DV-based capabilities are present in the capabilities list, adding them if they
            // don't exist, but not removing any existing capabilities.
            // This does get a bit fuzzy in cases where the DV capabilities define capabilities that
            // might be explicitly set already, but in those cases, the existing one should probably
            // win.

            if (update.getCapabilities() != null) {
                Set<ConsumerCapability> entityCapabilities = populateCapabilities(existing, update);

                if (!entityCapabilities.equals(existing.getCapabilities())) {
                    existing.setCapabilities(entityCapabilities);
                    change = true;
                }
            }
            else if (getFactValue(update.getFacts(), Consumer.Facts.DISTRIBUTOR_VERSION) != null) {
                DistributorVersion dv = distributorVersionCurator.findByName(
                    getFactValue(update.getFacts(), Consumer.Facts.DISTRIBUTOR_VERSION));

                if (dv != null) {
                    this.populateCapabilities(existing, dv.getCapabilities());
                }

                // TODO: FIXME: Shouldn't the change flag only be set if we actually change the consumer?
                // Probably move this up to the populate capabilities call above, or make the above call
                // clear capabilities when the distributor version is null.
                change = true;
            }
        }

        if (change) {
            log.debug("Capabilities changed.");
        }
        else {
            log.debug("Capability list either null or does not contain changes.");
        }

        return change;
    }

    private void validateConsumerName(ConsumerDTO consumer, ConsumerType type) {
        // for now this applies to both types consumer
        if (consumer.getName() != null) {
            if (consumer.getName().indexOf('#') == 0) {
                // this is a bouncycastle restriction
                throw new BadRequestException(i18n.tr("System name cannot begin with # character"));
            }

            int maxLength = Consumer.CONSUMER_NAME_MAX_LENGTH;
            if (consumer.getName().length() > maxLength) {
                String msg = I18n.marktr("Name of the consumer should be shorter than {0} characters.");
                throw new BadRequestException(i18n.tr(msg, maxLength + 1));
            }

        }

        if (type.isType(ConsumerTypeEnum.PERSON) && !isConsumerPersonNameValid(consumer.getName())) {
            throw new BadRequestException(i18n.tr("System name cannot contain most special characters."));
        }

        if (type.isType(ConsumerTypeEnum.SYSTEM) && !isConsumerSystemNameValid(consumer.getName())) {
            throw new BadRequestException(i18n.tr("System name cannot contain most special characters."));
        }
    }

    private void logNewConsumerDebugInfo(Consumer consumer,
        List<ActivationKey> keys, ConsumerType type) {
        if (log.isDebugEnabled()) {
            log.debug("Got consumerTypeLabel of: {}", type.getLabel());
            if (consumer.getFacts() != null) {
                log.debug("incoming facts:");
                for (String key : consumer.getFacts().keySet()) {
                    log.debug("   {} = {}", key, consumer.getFact(key));
                }
            }

            log.debug("Activation keys:");
            for (ActivationKey activationKey : keys) {
                log.debug("   {}", activationKey.getName());
            }
        }
    }

    private void verifyPersonConsumer(ConsumerDTO consumer, ConsumerType type, Owner owner, String username,
        Principal principal) {

        UserInfo user = null;
        try {
            user = userService.findByLogin(username);
        }
        catch (UserServiceException e) {
            throw UserServiceExceptionTranslator.translate(e, this.i18n, log);
        }
        catch (UnsupportedOperationException e) {
            log.warn("User service does not allow user lookups, cannot verify person consumer.", e);
        }

        if (user == null) {
            throw new NotFoundException(this.i18n.tr("User not found: {0}", username));
        }

        // When registering person consumers we need to be sure the username
        // has some association with the owner the consumer is destined for:
        if (!principal.canAccess(owner, SubResource.NONE, Access.ALL) && !principal.hasFullAccess()) {
            throw new ForbiddenException(i18n.tr("User \"{0}\" has no roles for organization \"{1}\"",
                user.getUsername(), owner.getKey()));
        }

        // TODO: Refactor out type specific checks?
        if (type.isType(ConsumerTypeEnum.PERSON)) {
            Consumer existing = consumerCurator.findByUsername(user.getUsername());

            if (existing != null &&
                this.consumerTypeCurator.getConsumerType(existing).isType(ConsumerTypeEnum.PERSON)) {

                // TODO: This is not the correct error code for this situation!
                throw new BadRequestException(
                    i18n.tr("User \"{0}\" has already registered a personal consumer", user.getUsername()));
            }

            consumer.setName(user.getUsername());
        }
    }

    /*
     * Resolves the owner based on the key, creating one if needed.
     * If no owner key was specified, try to resolve the owner based on the user/principal.
     *
     * Throws exception if the owner does not exist, or the user has more or less than 1 owner, or
     * if the user does not have permission to register on this owner.
     */
    // TODO: FIXME: This method is only public due to it being called directly by tests. Refactor the
    // tests to not be invoking individual methods like this and stick to the testing the public interface
    // directly. Implementation details leaking into tests makes for very brittle and unreliable tests.
    public Owner setupOwner(Principal principal, String ownerKey) {
        // If no owner was specified, for UserPrincipals, try to assume based on which owners it has admin
        // rights for. If more than one, we have to error out. In case of autoregistration principals, they
        // have the owner key set from the token itself.
        if (ownerKey == null) {
            if (principal instanceof UserPrincipal) {
                // check for this cast?
                List<String> ownerKeys = ((UserPrincipal) principal).getOwnerKeys();

                if (ownerKeys.size() != 1) {
                    OwnerInfo primary = ((UserPrincipal) principal).getPrimaryOwner();
                    if (primary == null) {
                        throw new BadRequestException(
                            i18n.tr("You must specify an organization for new units."));
                    }
                    ownerKey = primary.getKey();
                }
                else {
                    ownerKey = ownerKeys.get(0);
                }
            }
            else if (principal instanceof AnonymousCloudConsumerPrincipal anonymPrincipal) {
                ownerKey = anonymPrincipal.getAnonymousCloudConsumer().getOwnerKey();
            }
            else if (principal instanceof CloudConsumerPrincipal cloudConsumerPrincipal) {
                ownerKey = cloudConsumerPrincipal.getOwnerKey();
            }
            else {
                // There's no resolution we can perform here.
                log.warn("Cannot determine organization with which to register client: {}", principal);
                String errmsg = i18n.tr("Client is not authorized to register with any organization");
                throw new BadRequestException(errmsg);
            }
        }

        createOwnerIfNeeded(principal, ownerKey);

        Owner origOwner = ownerCurator.getByKey(ownerKey);
        if (origOwner == null) {
            throw new BadRequestException(i18n.tr("Organization {0} does not exist.", ownerKey));
        }
        Owner owner;
        if (Boolean.TRUE.equals(origOwner.getClaimed()) && origOwner.getClaimantOwner() != null) {
            owner = ownerCurator.getByKey(origOwner.getClaimantOwner());
        }
        else {
            owner = origOwner;
        }

        // Forbid cloud/anoncloud principals to register to an owner different from the one they are scoped
        // at. The comparison is made against the requested (original) owner rather than the resolved owner,
        // so that a principal scoped at an owner that has since been claimed is still allowed to migrate to
        // its claimant, while a principal cannot register under an unrelated owner by targeting a claimed one.
        // A principal without a scoped owner key is never allowed to register with an arbitrary owner.
        if (principal instanceof CloudConsumerPrincipal cloudConsumerPrincipal &&
            !cloudConsumerPrincipal.getOwnerKey().equals(origOwner.getKey())) {

            throw new ForbiddenException(i18n.tr("{0} is not authorized to register with " +
                "organization {1}", principal.getName(), origOwner.getKey()));
        }
        if (principal instanceof AnonymousCloudConsumerPrincipal anonymPrincipal &&
            !origOwner.getKey().equals(anonymPrincipal.getAnonymousCloudConsumer().getOwnerKey())) {

            throw new ForbiddenException(i18n.tr("{0} is not authorized to register with " +
                "organization {1}", principal.getName(), origOwner.getKey()));
        }

        // Check permissions for current principal on the owner:
        if ((principal instanceof UserPrincipal) &&
            !principal.canAccess(owner, SubResource.CONSUMERS, Access.CREATE)) {

            log.warn("User {} does not have access to create consumers in org {}",
                principal.getPrincipalName(), owner.getKey());

            List<Owner> owners = ((UserPrincipal) principal).getOwners();
            boolean isOwnerContained = owners != null && owners.stream()
                .anyMatch(t -> t != null && t.getOwnerId().equals(owner.getOwnerId()));
            if (isOwnerContained) {
                throw new ForbiddenException(i18n.tr("{0} is not authorized to register with " +
                    "organization {1}", principal.getName(), owner.getKey()));
            }

            throw new NotFoundException(i18n.tr("owner with key: {0} was not found.", owner.getKey()));
        }

        return owner;
    }

    /*
     * verify that the consumer name is approriate for system
     * consumers
     */
    private boolean isConsumerSystemNameValid(String name) {
        if (name == null) {
            return false;
        }

        return consumerSystemNamePattern.matcher(name).matches();
    }

    /*
     * verify the consumer name is approariate for person consumers
     */
    private boolean isConsumerPersonNameValid(String name) {
        if (name == null) {
            return false;
        }

        return consumerPersonNamePattern.matcher(name).matches();
    }

    /*
     * During registration of new consumers we support an edge case where the
     * user service may have authenticated a username/password for an owner
     * which we have not yet created in the Candlepin database. If we detect
     * this during registration we need to create the new owner, and adjust the
     * principal that was created during authentication to carry it.
     */
    // TODO: Re-evaluate if this is still an issue with the new membership
    // scheme!
    private void createOwnerIfNeeded(Principal principal, String ownerKey) {
        if (principal instanceof TrustedUserPrincipal &&
            !this.ownerCurator.existsByKey(ownerKey) &&
            this.ownerService.isOwnerKeyValidForCreation(ownerKey)) {

            log.info("Creating new owner {} for trusted user principal", ownerKey);

            Owner ownerToCreate = new Owner()
                .setKey(ownerKey)
                .setDisplayName(ownerKey)
                .setContentAccessModeList(ContentAccessManager.defaultContentAccessModeList())
                .setContentAccessMode(ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue());
            Owner createdOwner = this.ownerCurator.create(ownerToCreate);

            refreshPools(createdOwner);
        }
        else if (principal instanceof UserPrincipal userPrincipal) {
            for (Owner owner : userPrincipal.getOwners()) {
                Owner existingOwner = ownerCurator.getByKey(owner.getKey());

                if (existingOwner == null) {
                    log.info("Principal carries permission for owner that does not exist.");
                    log.info("Creating new owner: {}", owner.getKey());

                    existingOwner = ownerCurator.create(owner);

                    this.refresherFactory.getRefresher(this.subAdapter)
                        .add(existingOwner)
                        .run();
                }
            }
        }
    }

    private void refreshPools(Owner createdOwner) {
        RefreshPoolsJob.RefreshPoolsJobConfig refreshPoolsJob = RefreshPoolsJob.createJobConfig()
            .setOwner(createdOwner)
            .setLazyRegeneration(true);
        try {
            this.jobManager.queueJob(refreshPoolsJob);
        }
        catch (JobException e) {
            throw new IseException(this.i18n.tr(
                "Error occurred while queueing job: {0}", refreshPoolsJob.getJobKey()), e);
        }
    }

    // While this is a PUT, we are treating it as a PATCH until this operation
    // becomes more prevalent. We only update the portions of the consumer that appear
    // to be set.
    @Override
    @Transactional
    @UpdateConsumerCheckIn
    public void updateConsumer(@Verify(Consumer.class) String uuid, ConsumerDTO dto) {
        this.validator.validateCollectionElementsNotNull(dto::getInstalledProducts,
            dto::getGuestIds, dto::getCapabilities);

        Consumer toUpdate = consumerCurator.verifyAndLookupConsumer(uuid);
        dto.setUuid(uuid);

        // Sanitize the inbound facts before applying the update
        this.sanitizeConsumerFacts(dto);

        GuestMigration guestMigration = migrationProvider.get();
        guestMigration.buildMigrationManifest(dto, toUpdate);

        if (performConsumerUpdates(dto, toUpdate, guestMigration)) {
            try {
                if (guestMigration.isMigrationPending()) {
                    guestMigration.migrate();
                }
                else {
                    consumerCurator.update(toUpdate);
                }
            }
            catch (CandlepinException ce) {
                // If it is one of ours, rethrow it.
                throw ce;
            }
            catch (Exception e) {
                log.error("Problem updating unit:", e);
                throw new BadRequestException(i18n.tr("Problem updating unit {0}", dto), e);
            }
        }
    }

    // TODO: FIXME: This should not be public, nor should this logic be shared with other resources. If
    // we have common functionality needed by several resources, that is a very clear sign we need to
    // move the logic to a shared controller rather than coupling our resources together in a clunky way.
    public boolean performConsumerUpdates(ConsumerDTO updated, Consumer toUpdate,
        GuestMigration guestMigration) {

        return performConsumerUpdates(updated, toUpdate, guestMigration, true);
    }

    private boolean performConsumerUpdates(ConsumerDTO updated, Consumer toUpdate,
        GuestMigration guestMigration, boolean isIdCert) {

        log.debug("Updating consumer: {}", toUpdate.getUuid());

        // We need a representation of the consumer before making any modifications.
        // If nothing changes we won't send.  The new entity needs to be correct though,
        // so we should get a Jsonstring now, and finish it off if we're going to send
        EventBuilder eventBuilder = eventFactory.getEventBuilder(Target.CONSUMER, Type.MODIFIED)
            .setEventData(toUpdate);

        // version changed on non-checked in consumer, or list of capabilities
        // changed on checked in consumer
        boolean changesMade = updateCapabilities(toUpdate, updated);

        boolean complianceFactsChanged = complianceFactsChanged(updated, toUpdate);
        boolean installedProductsChanged = checkForInstalledProductsUpdate(toUpdate, updated);
        boolean guestMigrationChanged = guestMigration.isMigrationPending();
        boolean complianceChangesMade = complianceFactsChanged ||
            installedProductsChanged || guestMigrationChanged;
        changesMade |= this.updateConsumerCryptoCapabilities(updated, toUpdate);
        changesMade |= this.updateCloudIdentifierData(updated, toUpdate);
        changesMade |= this.checkForHypervisorIdUpdate(toUpdate, updated);
        changesMade |= this.checkForFactsUpdate(toUpdate, updated);

        if (updated.getContentTags() != null && !updated.getContentTags().equals(toUpdate.getContentTags())) {
            log.info("   Updating content tags.");
            toUpdate.setContentTags(updated.getContentTags());
            changesMade = true;
        }

        // Allow optional setting of the autoheal attribute:
        if (updated.getAutoheal() != null && !updated.getAutoheal().equals(toUpdate.isAutoheal())) {
            log.info("   Updating consumer autoheal setting.");
            toUpdate.setAutoheal(updated.getAutoheal());
            changesMade = true;
        }

        if (updated.getReleaseVer() != null && updated.getReleaseVer().getReleaseVer() != null) {
            String releaseVer = toUpdate.getReleaseVer() == null ?
                null :
                toUpdate.getReleaseVer().getReleaseVer();
            if (!updated.getReleaseVer().getReleaseVer().equals(releaseVer)) {
                log.info("   Updating consumer releaseVer setting.");
                toUpdate.setReleaseVer(new Release(updated.getReleaseVer().getReleaseVer()));
                changesMade = true;
            }
        }

        boolean sysPurposeChangesMade = updateSystemPurposeData(updated, toUpdate);

        changesMade = updateEnvironments(updated, toUpdate, true) || changesMade;

        ConsumerType ctype = this.consumerTypeCurator.getConsumerType(toUpdate);

        // like the other values in an update, if consumer name is null, act as if
        // it should remain the same
        if (updated.getName() != null && !toUpdate.getName().equals(updated.getName())) {
            validateConsumerName(updated, ctype);

            log.info("Updating consumer name: {} -> {}", toUpdate.getName(), updated.getName());
            toUpdate.setName(updated.getName());
            changesMade = true;
            // get the new name into the id cert if we are using the cert
            if (isIdCert) {
                IdentityCertificate ic = generateIdCert(toUpdate, true);
                toUpdate.setIdCert(ic);
            }
        }

        // Apply consumer-level content access changes
        String updatedContentAccessMode = updated.getContentAccessMode();
        if (updatedContentAccessMode != null) {
            if (!updatedContentAccessMode.isEmpty()) {
                if (!ctype.isManifest()) {
                    throw new BadRequestException(
                        i18n.tr("This consumer cannot be assigned a content access mode"));
                }

                Owner toUpdateOwner = toUpdate.getOwner();
                if (!toUpdateOwner.isAllowedContentAccessMode(updatedContentAccessMode)) {
                    throw new BadRequestException(i18n.tr(
                        "This consumer cannot use the supplied content access mode: {0}",
                        updatedContentAccessMode));
                }

                toUpdate.setContentAccessMode(updatedContentAccessMode);
                changesMade = true;
            }
            else if (toUpdate.getContentAccessMode() != null) {
                // Allow falling back to "inherit" mode
                toUpdate.setContentAccessMode(null);
                changesMade = true;
            }
        }

        if (updated.getLastCheckin() != null) {
            log.info("Updating to specific last checkin time: {}", updated.getLastCheckin());
            toUpdate.setLastCheckin(Util.toDate(updated.getLastCheckin()));
            changesMade = true;
        }

        changesMade = changesMade || complianceChangesMade || sysPurposeChangesMade;

        if (changesMade) {
            log.debug("Consumer {} updated.", toUpdate.getUuid());

            // Set the updated date here b/c @PreUpdate will not get fired
            // since only the facts table will receive the update.
            toUpdate.setUpdated(new Date());

            Event event = eventBuilder.setEventData(toUpdate).buildEvent();
            sink.queueEvent(event);
        }

        if (sysPurposeChangesMade) {
            // this should update compliance on toUpdate, but not call the curator
            systemPurposeComplianceRules.getStatus(toUpdate, toUpdate.getEntitlements(), null, false);
        }

        if (complianceChangesMade) {
            // this should update compliance on toUpdate, but not call the curator
            complianceRules.getStatus(toUpdate, null, false, false);
        }

        return changesMade;
    }

    /**
     * Updates the Consumer's cloud identifier data and returns true if any cloud fact
     * updates/removals/additions happened. It performs no updates and returns false otherwise.
     *
     * @param updated The DTO to update the cloud data from
     * @param toUpdate The existing consumer to be updated
     * @return true if any cloud facts were updated/added/removed, false otherwise
     */
    private boolean updateCloudIdentifierData(ConsumerDTO updated, Consumer toUpdate) {
        Map<String, String> incomingFacts = updated.getFacts();
        if (incomingFacts == null || incomingFacts.equals(toUpdate.getFacts())) {
            return false;
        }

        ConsumerCloudData incomingCloudData = this.consumerCloudDataBuilder.build(updated).orElse(null);
        ConsumerCloudData existingCloudData = toUpdate.getConsumerCloudData();

        boolean sameCloudData = existingCloudData == null ?
            incomingCloudData == null :
            existingCloudData.hasSameCloudIdentifiers(incomingCloudData);

        if (sameCloudData) {
            return false;
        }
        toUpdate.setConsumerCloudData(incomingCloudData);
        return true;
    }

    private boolean complianceFactsChanged(ConsumerDTO updated, Consumer toUpdate) {
        if (updated == null || updated.getFacts() == null) {
            return false;
        }

        return !Objects.equals(ComplianceFacts.of(updated), ComplianceFacts.of(toUpdate));
    }

    /**
     * Validates and updates consumer's multiple environments.
     *
     * @param updated
     *  The incoming consumer DTO for which to fetch multiple environments object
     * @param toUpdate
     *  The consumer instance to set the validated environments
     * @param existing
     *  This identifies whether the consumer is new or existing
     *  if existing=true, it will regenerate the certificates
     *
     * @throws NotFoundException
     *  if environment is not found by provided id or name
     *
     * @throws ConflictException
     *  if environment is specified more than once
     *
     * @return boolean status whether any updates are made or not.
     */
    private boolean updateEnvironments(ConsumerDTO updated, Consumer toUpdate, boolean existing) {
        List<EnvironmentDTO> environments = updated.getEnvironments();

        if (environments == null) {
            return false;
        }

        List<String> validatedEnvIds = new ArrayList<>();

        for (EnvironmentDTO environment : environments) {
            String environmentId = environment == null ? null : environment.getId();
            String environmentName = environment == null ? null : environment.getName();

            if (environmentId != null) {
                if (!environmentCurator.exists(environmentId)) {
                    throw new NotFoundException(i18n.tr(
                        "Environment with ID \"{0}\" could not be found.", environmentId));
                }
            }
            else if (environmentName != null) {
                environmentId = this.environmentCurator
                    .getEnvironmentIdByName(toUpdate.getOwnerId(), environmentName);

                if (environmentId == null) {
                    throw new NotFoundException(i18n.tr(
                        "Environment with name \"{0}\" could not be found.", environmentName));
                }
            }
            else {
                throw new NotFoundException(i18n.tr("Environment could not be" +
                    " found using provided details."));
            }

            if (validatedEnvIds.contains(environmentId)) {
                throw new ConflictException(i18n.tr("Environment \"{0}\" specified more than once.",
                    environmentId));
            }

            validatedEnvIds.add(environmentId);
        }

        // Make sure we actually have a different list of environment IDs, otherwise this is an expensive
        // no-op.
        List<String> currentEnvironmentIds = toUpdate.getEnvironmentIds();
        if (Util.listsAreEqual(currentEnvironmentIds, validatedEnvIds, String::equals)) {
            return false;
        }

        toUpdate.setEnvironmentIds(validatedEnvIds);
        if (existing) {
            // reset content access cert
            Owner owner = this.ownerCurator.findOwnerById(toUpdate.getOwnerId());

            if (owner.isUsingSimpleContentAccess()) {
                toUpdate.setContentAccessCert(null);
                this.contentAccessManager.removeContentAccessCert(toUpdate);
            }

            if (currentEnvironmentIds != null && !currentEnvironmentIds.isEmpty()) {
                EnvironmentUpdates environmentUpdates = new EnvironmentUpdates()
                    .put(toUpdate.getId(), currentEnvironmentIds, validatedEnvIds);

                Set<String> entitlements = this.entitlementEnvironmentFilter
                    .filterEntitlements(environmentUpdates);

                this.entCertService.regenerateCertificatesByEntitlementIds(entitlements, true);
            }
            else {
                // Consumer was not in any environments prior to this update, so just update everything
                this.entCertService.regenerateCertificatesOf(toUpdate, true);
            }
        }

        return true;
    }

    private boolean updateConsumerCryptoCapabilities(ConsumerDTO updated, Consumer toUpdate) {
        boolean consumerUpdated = false;

        try {
            CryptographicCapabilitiesDTO cryptoCapabilities = updated.getCryptographicCapabilities();
            if (cryptoCapabilities != null) {
                if (cryptoCapabilities.getKeyAlgorithms() != null) {
                    log.info("Updating consumer supported crypto key algorithms");
                    toUpdate.setSupportedKeyAlgorithmOids(cryptoCapabilities.getKeyAlgorithms());
                    consumerUpdated = true;
                }

                if (cryptoCapabilities.getSignatureAlgorithms() != null) {
                    log.info("Updating consumer supported crypto signature algorithms");
                    toUpdate.setSupportedSignatureAlgorithmOids(cryptoCapabilities.getSignatureAlgorithms());
                    consumerUpdated = true;
                }
            }
        }
        catch (ValueTooLargeException e) {
            throw new BadRequestException(i18n.tr("Unable to persist consumer: cryptographic capabilities " +
                "exceed data storage capabilities"));
        }

        return consumerUpdated;
    }

    private boolean updateSystemPurposeData(ConsumerDTO updated, Consumer toUpdate) {
        boolean changesMade = false;

        // Allow optional setting of the service level attribute:
        String level = updated.getServiceLevel();
        if (level != null && !level.equals(toUpdate.getServiceLevel())) {
            log.info("   Updating consumer service level setting: \"{}\" => \"{}\"",
                toUpdate.getServiceLevel(), level);

            // BZ 1618398 Remove validation check on consumer service level
            // consumerBindUtil.validateServiceLevel(toUpdate.getOwnerId(), level);
            toUpdate.setServiceLevel(level);
            changesMade = true;
        }

        String role = updated.getRole();
        if (role != null && !role.equals(toUpdate.getRole())) {
            log.info("   Updating consumer role setting: \"{}\" => \"{}\"", toUpdate.getRole(), role);
            toUpdate.setRole(role);
            changesMade = true;
        }

        String usage = updated.getUsage();
        if (usage != null && !usage.equals(toUpdate.getUsage())) {
            log.info("   Updating consumer usage setting: \"{}\" => \"{}\"", toUpdate.getUsage(), usage);
            toUpdate.setUsage(usage);
            changesMade = true;
        }

        if (updated.getAddOns() != null && !updated.getAddOns().equals(toUpdate.getAddOns())) {
            log.info("   Updating consumer system purpose add ons: {} => {}",
                toUpdate.getAddOns(), updated.getAddOns());

            toUpdate.setAddOns(updated.getAddOns());
            changesMade = true;
        }

        String serviceType = updated.getServiceType();
        if (serviceType != null && !serviceType.equals(toUpdate.getServiceType())) {
            log.info("   Updating consumer service type setting: \"{}\" => \"{}\"",
                toUpdate.getServiceType(), serviceType);
            toUpdate.setServiceType(serviceType);
            changesMade = true;
        }

        return changesMade;
    }

    private boolean checkForHypervisorIdUpdate(Consumer existing, ConsumerDTO incoming) {
        HypervisorIdDTO incomingId = incoming.getHypervisorId();
        if (incomingId != null) {
            HypervisorId existingId = existing.getHypervisorId();
            if (incomingId.getHypervisorId() == null || incomingId.getHypervisorId().isEmpty()) {
                // Allow hypervisorId to be removed
                existing.setHypervisorId(null);
            }
            else {
                Owner owner = ownerCurator.findOwnerById(existing.getOwnerId());
                if ((existingId == null ||
                    !incomingId.getHypervisorId().equals(existingId.getHypervisorId())) &&
                    isUsedByOwner(incomingId, owner)) {

                    throw new BadRequestException(i18n.tr(
                        "Problem updating unit {0}. Hypervisor id: {1} is already used.",
                        incoming, incomingId.getHypervisorId()));
                }

                if (existingId != null) {
                    if (existingId.getHypervisorId() != null &&
                        !existingId.getHypervisorId().equals(incomingId.getHypervisorId())) {

                        existingId.setHypervisorId(incomingId.getHypervisorId());
                        existingId.setOwner(owner);
                    }
                    else {
                        return false;
                    }
                }
                else {
                    // Safer to build a new clean HypervisorId object
                    HypervisorId hid = new HypervisorId()
                        .setOwner(owner)
                        .setHypervisorId(incomingId.getHypervisorId());

                    existing.setHypervisorId(hid);
                }
            }

            return true;
        }
        return false;
    }

    private boolean isUsedByOwner(HypervisorIdDTO hypervisor, Owner owner) {
        if (hypervisor == null) {
            return false;
        }
        return consumerCurator.getHypervisor(hypervisor.getHypervisorId(), owner.getId()) != null;
    }

    /**
     * Check if the consumers facts have changed. If they do not appear to have been
     * specified in this PUT, skip updating facts entirely. It returns true if facts
     * were included in request and have changed
     *
     * @param existing existing consumer
     * @param incomingFacts incoming facts
     * @return a boolean
     */
    private boolean checkForFactsUpdate(Consumer existing, Map<String, String> incomingFacts) {
        if (incomingFacts == null) {
            log.debug("Facts not included in this consumer update, skipping update.");
            return false;
        }
        else if (!existing.factsAreEqual(incomingFacts)) {
            log.info("Updating facts.");
            existing.setFacts(incomingFacts);
            return true;
        }
        return false;
    }

    /**
     * Check if the consumers facts have changed. If they do not appear to have been
     * specified in this PUT, skip updating facts entirely. It returns true if facts
     * were included in request and have changed
     *
     * @param existing existing consumer
     * @param incoming incoming consumer
     * @return a boolean
     */
    private boolean checkForFactsUpdate(Consumer existing, Consumer incoming) {
        return this.checkForFactsUpdate(existing, incoming.getFacts());
    }

    /**
     * Check if the consumers facts have changed. If they do not appear to have been
     * specified in this PUT, skip updating facts entirely. It returns true if facts
     * were included in request and have changed
     *
     * @param existing existing consumer
     * @param incomingDTO incoming consumer DTO
     * @return a boolean
     */
    public boolean checkForFactsUpdate(Consumer existing, ConsumerDTO incomingDTO) {
        return this.checkForFactsUpdate(existing, incomingDTO.getFacts());
    }

    /**
     * Check if the consumers installed products have changed. If they do not appear to
     * have been specified in this PUT, skip updating installed products entirely.
     * <p></p>
     * It will return true if installed products were included in request and have changed.
     *
     * @param existing existing consumer
     * @param incoming incoming consumer
     * @return a boolean
     */
    private boolean checkForInstalledProductsUpdate(Consumer existing, ConsumerDTO incoming) {
        if (incoming.getInstalledProducts() == null) {
            log.debug("Installed packages not included in this consumer update, skipping update.");
            return false;
        }

        Set<ConsumerInstalledProduct> incomingInstalled = populateInstalledProducts(existing, incoming);
        Set<ConsumerInstalledProduct> existingInstalled = existing.getInstalledProducts();

        if (existingInstalled == null || !existingInstalled.equals(incomingInstalled)) {
            log.info("Updating installed products...");
            existing.setInstalledProducts(incomingInstalled);

            return true;
        }

        log.debug("No change to installed products.");
        return false;
    }

    /*
     * Check if this consumer is a guest, and if it appears to have migrated.
     * We only check for existing entitlements, restricted to a host that does not match
     * the guest's current host, as determined by the most recent guest ID report in the
     * db. If autobind has been disabled for the guest's owner, the host_restricted entitlements
     * from the old host are still removed, but no auto-bind occurs.
     */
    // TODO: FIXME: This method is only public due to it being called directly by tests. Refactor the
    // tests to not be invoking individual methods like this and stick to the testing the public interface
    // directly. Implementation details leaking into tests makes for very brittle and unreliable tests.
    public void revokeOnGuestMigration(Consumer guest) {
        if (guest == null || !guest.isGuest() || !guest.hasFact(Consumer.Facts.VIRT_UUID)) {
            // No consumer provided, it's not a guest or it doesn't have a virt UUID
            return;
        }

        String guestVirtUuid = guest.getFact(Consumer.Facts.VIRT_UUID);

        Consumer host = consumerCurator.getHost(guestVirtUuid, guest.getOwnerId());

        // we need to create a list of entitlements to delete before actually
        // deleting, otherwise we are tampering with the loop iterator (BZ #786730)
        Set<Entitlement> deletableGuestEntitlements = new HashSet<>();
        log.debug("Revoking {} entitlements not matching host: {}", guest, host);

        for (Entitlement entitlement : guest.getEntitlements()) {
            Pool pool = entitlement.getPool();

            // If there is no host required, the pool isn't for unmapped guests, or the pool is not
            // virt-only then the host-guest dynamic doesn't apply, so skip it.
            if (!pool.hasAttribute(Pool.Attributes.REQUIRES_HOST) && !pool.isUnmappedGuestPool() &&
                !isVirtOnly(pool)) {
                continue;
            }

            if (pool.hasAttribute(Pool.Attributes.REQUIRES_HOST)) {
                String requiredHost = getRequiredHost(pool);
                if (host != null && !requiredHost.equals(host.getUuid())) {
                    log.debug("Removing entitlement {} from guest {} due to host mismatch.",
                        entitlement.getId(), guest.getUuid());
                    deletableGuestEntitlements.add(entitlement);
                }
            }
            else if (pool.isUnmappedGuestPool() && host != null) {
                log.debug("Removing unmapped guest pool from {} now that it is mapped", guest.getUuid());
                deletableGuestEntitlements.add(entitlement);
            }
        }

        // perform the entitlement revocation
        for (Entitlement entitlement : deletableGuestEntitlements) {
            this.poolService.revokeEntitlement(entitlement);
        }

        if (deletableGuestEntitlements.size() > 0) {
            // auto heal guests after revocations
            boolean hasInstalledProducts = guest.getInstalledProducts() != null &&
                !guest.getInstalledProducts().isEmpty();

            if (guest.isAutoheal() && !deletableGuestEntitlements.isEmpty() && hasInstalledProducts) {
                Owner owner = this.ownerCurator.findOwnerById(guest.getOwnerId());
                AutobindData autobindData = new AutobindData(guest, owner)
                    .on(new Date());

                // Autobind could be disabled for the owner. If it is, we simply don't
                // perform the autobind for the guest.
                try {
                    List<Entitlement> ents = entitler.bindByProducts(autobindData);
                    entitler.sendEvents(ents);
                }
                catch (AutobindDisabledForOwnerException | AutobindHypervisorDisabledException e) {
                    log.warn("Guest auto-attach skipped. {}", e.getMessage(), e);
                }
            }
        }
    }

    private String getRequiredHost(Pool pool) {
        String value = pool.getAttributeValue(Pool.Attributes.REQUIRES_HOST);
        return value != null ? value : "";
    }

    private boolean isVirtOnly(Pool pool) {
        String value = pool.getAttributeValue(Pool.Attributes.VIRT_ONLY);
        return "true".equalsIgnoreCase(value) || "1".equals(value);
    }

    @Override
    @Transactional
    public void deleteConsumer(@Verify(Consumer.class) String uuid) {
        log.debug("Deleting consumer_uuid {}", uuid);
        Consumer toDelete = consumerCurator.findByUuid(uuid);
        // The consumer may have already been deleted if multiple requests come in at the same time.
        // NOTE: The Verify on the Consumer class should handle cases where a 404 should be thrown
        //       for a consumer that has never existed.
        if (toDelete == null) {
            throw new GoneException(i18n.tr("Consumer with UUID {0} was already deleted.", uuid));
        }

        try {
            this.consumerCurator.lock(toDelete);
        }
        catch (OptimisticLockException e) {
            // We *must* check by the consumer's internal instance ID and *not* the UUID, as UUID REUSE IS A
            // THING. Checking for a record by UUID could result in erroneously reporting that a consumer was
            // already deleted when some other issue actually occurred.
            DeletedConsumer deleted = this.deletedConsumerCurator.findByConsumerId(toDelete.getId());
            if (deleted != null) {
                log.debug("The consumer with UUID {} was deleted while waiting for lock.", uuid);
                throw new GoneException(this.i18n.tr("Consumer with UUID {0} was already deleted.", uuid));
            }

            // Could have just been an update that caused the exception. In that case just rethrow the
            // exception.
            throw e;
        }

        try {
            // We're about to delete this consumer; no need to regen/dirty its dependent
            // entitlements or recalculate status.
            this.poolService.revokeAllEntitlements(toDelete, false);
        }
        catch (ForbiddenException e) {
            ConsumerType ctype = this.consumerTypeCurator.get(toDelete.getTypeId());

            String msg = e.message().getDisplayMessage();
            throw new ForbiddenException(i18n.tr("Cannot unregister {0} {1} because: {2}",
                ctype != null ? ctype.getLabel() : "unknown type", toDelete.getName(), msg), e);
        }

        consumerRules.onConsumerDelete(toDelete);
        contentAccessManager.removeContentAccessCert(toDelete);
        Event event = eventFactory.consumerDeleted(toDelete);
        consumerCurator.delete(toDelete);
        sink.queueEvent(event);
    }

    /**
     * Converts the given string of comma-delimited serials into a set of longs. Each serial must be numeric,
     * but leading or trailing whitespace on the entire list or between each element is ignored. If the list
     * of contains one or more serials using non-numeric characters, this method throws a BadRequestException.
     * If the input list of serials is null, empty, or blank, this method returns null.
     *
     * @param serials
     *  a comma-delimited list of serials to parse
     *
     * @throws BadRequestException
     *  if any of the provided serials contain non-numeric characters
     *
     * @return
     *  the provided serials converted to a set of longs, or null if no serials were provided.
     */
    private Set<Long> extractSerials(String serials) {
        if (serials == null || serials.isBlank()) {
            return null;
        }

        Function<String, Long> converter = serial -> {
            try {
                return Long.valueOf(serial);
            }
            catch (NumberFormatException e) {
                throw new BadRequestException(this.i18n.tr(
                    "Invalid certificate serial; serials may only contain numeric characters: {}", serial));
            }
        };

        return Stream.of(serials.trim().split("\\s*,\\s*"))
            .map(converter)
            .collect(Collectors.toSet());
    }

    /**
     * Builds a stream containing all of the certificates in the provided collection, and any
     * additional certificates that might not be included in the collection (such as the content
     * access cert). Null elements will be filtered from the resulting stream.
     *
     * @param certificates
     *  a collection of certificates to include in the certificate stream
     *
     * @param extraCerts
     *  any additional certificates to include in the certificate stream
     *
     * @return
     *  a stream containing a combination of all the certificates
     */
    private Stream<? extends Certificate> buildCertificateStream(
        Collection<? extends Certificate> certificates, Certificate... extraCerts) {

        Stream<? extends Certificate> baseCertStream = certificates != null ?
            certificates.stream() :
            Stream.empty();

        Stream<? extends Certificate> extraCertStream = extraCerts != null ?
            Stream.of(extraCerts) :
            Stream.empty();

        return Stream.concat(baseCertStream, extraCertStream)
            .filter(Objects::nonNull);
    }

    @Override
    public Response getContentAccessBody(@Verify(Consumer.class) String consumerUuid, String since) {
        // Impl note: transaction is managed by a transactional block. This method MUST NOT be annotated
        // with @Transactional

        CheckedSupplier<Response, ConcurrentContentPayloadCreationException> task = () -> {
            Consumer consumer = this.consumerCurator.verifyAndLookupConsumer(consumerUuid);
            log.debug("Getting content access certificate for consumer: {}", consumerUuid);

            Owner owner = this.ownerCurator.findOwnerById(consumer.getOwnerId());
            if (!owner.isUsingSimpleContentAccess()) {
                throw new BadRequestException(i18n.tr("Content access mode does not allow this request."));
            }

            // TODO: Come up with a better way of dealing with all of these checked exceptions.
            try {
                SCACertificateComponents components = this.scaCertificateGenerator
                    .getSCACertificateComponents(consumer);

                if (components == null || components.certificate() == null || components.payload() == null) {
                    String msg = I18n.marktr("Cannot retrieve content access certificate for consumer: {0}");
                    throw new BadRequestException(i18n.tr(msg, consumerUuid));
                }

                SCACertificate scaCert = components.certificate();
                ContentAccessPayload scaPayload = components.payload();

                Date certUpdated = Util.firstOf(scaCert.getUpdated(), new Date());
                Date payloadUpdated = scaPayload.getTimestamp();
                Date lastUpdated = certUpdated.after(payloadUpdated) ? certUpdated : payloadUpdated;

                // Check if either component has updated since the target date
                if (since != null) {
                    // We are truncating the certs lasts update date to seconds and returning the certificate
                    // if and only if the cert's last update date is after the provided 'isModifiedSince' date
                    // so that the cert's last updated date can be used as the 'isModifiedSince' value in
                    // other requests without returning the certificate repeatedly.
                    OffsetDateTime lastUpdatedODT = lastUpdated.toInstant()
                        .atOffset(ZoneOffset.UTC)
                        .truncatedTo(ChronoUnit.SECONDS);
                    OffsetDateTime sinceODT = Util.parseOffsetDateTime(SINCE_DATE_FORMATER, since);

                    if (!lastUpdatedODT.isAfter(sinceODT)) {
                        return Response.status(Response.Status.NOT_MODIFIED)
                            .entity("Not modified since date supplied.")
                            .build();
                    }
                }

                // No target date specified, or the components are newer than the target date
                List<String> pieces = List.of(scaCert.getCert(), scaPayload.getPayload());

                ContentAccessListing result = new ContentAccessListing()
                    .setContentListing(scaCert.getSerial().getId(), pieces)
                    .setLastUpdate(lastUpdated);

                return Response.ok(result, MediaType.APPLICATION_JSON)
                    .build();
            }
            catch (CryptoCapabilitiesException e) {
                String msg = I18n.marktr("Unable to generate usable content access payload " +
                    "for consumer: {0}");
                throw new ConflictException(i18n.tr(msg, consumerUuid), e);
            }
        };

        try {
            return new ExpectedExceptionRetryWrapper()
                .addException(ConcurrentContentPayloadCreationException.class)
                .checkedExecute(() -> this.consumerCurator.checkedTransactional(task));
        }
        catch (ConcurrentContentPayloadCreationException e) {
            throw new TooManyRequestsException(i18n.tr("Unable to create content access payload"), e)
                .setRetryAfterTime(CONTENT_PAYLOAD_CREATION_EXCEPTION_RETRY_AFTER_TIME);
        }
    }

    /**
     * Builds and returns a collection containing the entitlement and content access certificates for the
     * given consumer, optionally filtered by the provided serials.
     * <p>
     * If the serials parameter is null, empty, or blank, no filtering will occur and all applicable
     * certificates will be included in the output. If a list of serials is provided, only certificates with
     * a serial matching an entry in the provided list will be returned.
     * <p>
     * <strong>Note</strong>: This method is a delegate of the exportCertificates endpoint handler, and should
     * not be called by any other methods.
     *
     * @param consumerUuid
     *  The UUID of the consumer for which to fetch a certificate archive
     *
     * @param serials
     *  A comma-delimited list of serials of the certificates to fetch, or a null, empty or blank string to
     *  fetch all certificates
     *
     * @return
     *  a response consisting of the certificate collection and any applicable headers and typing for clients
     *  to properly interpret the output.
     */
    private Response getConsumerEntitlementCertificates(String consumerUuid, String serials)
        throws ConcurrentContentPayloadCreationException {

        Principal principal = ResteasyContext.getContextData(Principal.class);

        try {
            Set<Long> serialSet = this.extractSerials(serials);
            Stream<? extends Certificate> certStream;

            // TODO: This split is a mess, but is kind of necessary since anon cloud consumers and reggo
            // consumers don't share a common ancestor, so while the logic should be reusable/innocuous
            // between the two, the typing gets in the way a bit. In the future, anon consumers should just be
            // another type of consumer and this problem goes away.
            if (principal instanceof AnonymousCloudConsumerPrincipal anonPrincipal) {
                log.debug("Getting client certificates for anonymous consumer: {}", consumerUuid);

                try {
                    AnonymousCloudConsumer consumer = anonPrincipal.getAnonymousCloudConsumer();
                    AnonymousContentAccessCertificate anonCert = this.anonymousCertGenerator
                        .generate(consumer);

                    certStream = Stream.of(anonCert);
                }
                catch (Exception e) {
                    log.error(e.getMessage(), e);
                    throw new IseException(this.i18n.tr("Unable to retrieve or create anonymous content " +
                        "access certificate for consumer"));
                }
            }
            else {
                log.debug("Getting client certificates for consumer: {}", consumerUuid);

                Consumer consumer = this.consumerCurator.verifyAndLookupConsumer(consumerUuid);
                this.revokeOnGuestMigration(consumer);

                this.poolManager.regenerateDirtyEntitlements(consumer);
                List<? extends Certificate> entitlementCerts = this.entCertAdapter.listForConsumer(consumer);
                SCACertificate caCert = this.scaCertificateGenerator.generate(consumer);

                certStream = this.buildCertificateStream(entitlementCerts, caCert);
            }

            // Check if we should filter certs by the cert serial
            if (serialSet != null && !serialSet.isEmpty()) {
                certStream = certStream
                    .filter(cert -> cert.getSerial() != null && serialSet.contains(cert.getSerial().getId()));
            }

            Stream<CertificateDTO> translatedCertStream = certStream
                .map(this.translator.getStreamMapper(Certificate.class, CertificateDTO.class));

            return Response.ok()
                .type(MediaType.APPLICATION_JSON)
                .entity(translatedCertStream)
                .build();
        }
        catch (CryptoCapabilitiesException e) {
            throw new ConflictException(i18n.tr("Unable to generate usable certificates for consumer: {0}",
                consumerUuid), e);
        }
    }

    /**
     * Builds and returns an archive containing the entitlement and content access certificates for the given
     * consumer, optionally filtered by the provided serials.
     * <p>
     * If the serials parameter is null, empty, or blank, no filtering will occur and all applicable
     * certificates will be included in the output. If a list of serials is provided, only certificates with
     * a serial matching an entry in the provided list will be returned.
     * <p>
     * <strong>Note</strong>: This method is a delegate of the exportCertificates endpoint handler, and should
     * not be called by any other methods.
     *
     * @param consumerUuid
     *  The UUID of the consumer for which to fetch a certificate archive
     *
     * @param serials
     *  A comma-delimited list of serials of the certificates to fetch, or a null, empty or blank string to
     *  fetch all certificates
     *
     * @return
     *  a response consisting of the certificate archive and any applicable headers and typing for clients to
     *  properly interpret the output.
     */
    private Response getConsumerEntitlementCertificateArchive(String consumerUuid, String serials)
        throws ConcurrentContentPayloadCreationException {

        Principal principal = ResteasyContext.getContextData(Principal.class);
        if (principal instanceof AnonymousCloudConsumerPrincipal) {
            throw new BadRequestException(this.i18n.tr("Cannot create export for anonymous cloud consumer"));
        }

        Consumer consumer = this.consumerCurator.verifyAndLookupConsumer(consumerUuid);
        this.revokeOnGuestMigration(consumer);

        try {
            Set<Long> serialSet = this.extractSerials(serials);
            File archive = this.manifestManager.generateEntitlementArchive(consumer, serialSet);

            return Response.ok()
                .type("application/zip")
                .header("Content-Disposition", "attachment; filename=" + archive.getName())
                .entity(archive)
                .build();
        }
        catch (ExportCreationException e) {
            throw new IseException(this.i18n.tr("Unable to create entitlement certificate archive"), e);
        }
        catch (CryptoCapabilitiesException e) {
            throw new ConflictException(i18n.tr("Unable to generate usable export for consumer: {0}",
                consumer.getUuid()), e);
        }
    }

    /**
     * API endpoint for exporting certificates in both JSON and binary archive formats; combined due to
     * limitations in OpenAPI. Actual logic for each export format can be found at
     * <tt>getConsumerEntitlementCertificates</tt> and <tt>getConsumerEntitlementCertificateArchive</tt>
     * respectively.
     *
     * @param consumerUuid
     *  The UUID of the consumer for which to export certificates
     *
     * @param serials
     *  An optional, comma-delimited string consisting of the serials to fetch. Only certificates with
     *  serials matching those provided in this string will be returned by this endpoint. If omitted,
     *  no filtering will occur.
     *
     * @return
     *  a Response containing the consumer's certificates in the appropriate export format
     */
    @Override
    @UpdateConsumerCheckIn
    public Response exportCertificates(
        @Verify({AnonymousCloudConsumer.class, Consumer.class}) String consumerUuid, String serials) {

        // Impl note: the transaction for these operations are managed by a transactional block defined below.
        // This method MUST NOT be annotated with @Transactional.

        boolean jsonRequest = ResteasyContext.getContextData(HttpRequest.class)
            .getHttpHeaders()
            .getRequestHeaders()
            .getOrDefault("accept", List.of())
            .stream()
            .anyMatch(header -> APPLICATION_JSON_ACCEPT_HEADER_REGEX.matcher(header).matches());

        CheckedSupplier<Response, ConcurrentContentPayloadCreationException> task = () -> jsonRequest ?
            this.getConsumerEntitlementCertificates(consumerUuid, serials) :
            this.getConsumerEntitlementCertificateArchive(consumerUuid, serials);

        try {
            return new ExpectedExceptionRetryWrapper()
                .addException(ConcurrentContentPayloadCreationException.class)
                .checkedExecute(() -> this.consumerCurator.checkedTransactional(task));
        }
        catch (ConcurrentContentPayloadCreationException e) {
            throw new TooManyRequestsException(i18n.tr("Unable to create content access payload"), e)
                .setRetryAfterTime(CONTENT_PAYLOAD_CREATION_EXCEPTION_RETRY_AFTER_TIME);
        }
    }

    private Set<String> splitKeys(String activationKeyString) {
        Set<String> keys = new LinkedHashSet<>();
        if (activationKeyString != null) {
            Collections.addAll(keys, activationKeyString.split(","));
        }
        return keys;
    }

    @Override
    @Transactional
    @Wrapped(element = "serials")
    @UpdateConsumerCheckIn
    public List<CertificateSerialDTO> getEntitlementCertificateSerials(
        @Verify(Consumer.class) String consumerUuid) {

        log.debug("Getting client certificate serials for consumer: {}", consumerUuid);
        Consumer consumer = consumerCurator.verifyAndLookupConsumer(consumerUuid);

        revokeOnGuestMigration(consumer);
        poolManager.regenerateDirtyEntitlements(consumer);
        this.entitlementCurator.flush();

        try {
            List<CertificateSerialDTO> allCertsSerials = new ArrayList<>();
            for (Long id : entCertAdapter.listEntitlementSerialIds(consumer)) {
                allCertsSerials.add(new CertificateSerialDTO().serial(id));
            }

            SCACertificate x509Certificate = this.scaCertificateGenerator.getX509Certificate(consumer);
            if (x509Certificate != null) {
                allCertsSerials.add(new CertificateSerialDTO().serial(x509Certificate.getSerial().getId()));
            }

            return allCertsSerials;
        }
        catch (CryptoCapabilitiesException e) {
            throw new ConflictException(i18n.tr("Unable to generate usable certificates for consumer: {0}",
                consumer.getUuid()), e);
        }
    }

    private void validateBindArguments(String poolIdString, Integer quantity, Collection<String> productIds,
        Collection<String> fromPools, Date entitleDate, Consumer consumer, boolean async) {

        short parameters = 0;

        if (poolIdString != null) {
            parameters++;
        }

        if (CollectionUtils.isNotEmpty(productIds) || CollectionUtils.isNotEmpty(fromPools) ||
            entitleDate != null) {
            parameters++;
        }

        if (parameters > 1) {
            throw new BadRequestException(i18n.tr("Cannot bind by multiple parameters."));
        }

        if (poolIdString == null && quantity != null) {
            throw new BadRequestException(i18n.tr("Cannot specify a quantity when auto-binding."));
        }

    }

    @Override
    @Transactional
    @SuppressWarnings({ "checkstyle:indentation", "checkstyle:methodlength" })
    public Response bind(
        @Verify(Consumer.class) String consumerUuid,
        @Verify(value = Pool.class, nullable = true, subResource = SubResource.ENTITLEMENTS) String poolId,
        List<String> productIds,
        Integer quantity,
        String email,
        String emailLocale,
        Boolean async,
        OffsetDateTime entitleDateStr,
        List<String> fromPools) {
        /* NOTE: This method should NEVER be provided with a POST body.
           While technically that change would be backwards compatible,
           there are older clients which erroneously provide an empty string
           as a post body and hence result in a serialization error.
           ref: BZ: 1502807
         */

        Date entitleDate = Util.toDate(entitleDateStr);

        // Verify consumer exists:
        Consumer consumer = consumerCurator.verifyAndLookupConsumerWithEntitlements(consumerUuid);
        ConsumerType ctype = this.consumerTypeCurator.getConsumerType(consumer);
        log.debug("Consumer (post verify): {}", consumer);

        // Not allow to attach ent to consumer in SCA mode(Only manifest consumers are allowed)
        boolean scaEnabled = consumer.getOwner().isUsingSimpleContentAccess();
        if (scaEnabled && !ctype.isManifest()) {
            ExceptionMessage message = new ExceptionMessage(
                i18n.tr("Attach operations are ignored in organizations using simple content access"));

            return Response.status(Response.Status.BAD_REQUEST)
                .entity(message)
                .build();
        }

        // Check that only one query param was set, and some other validations
        validateBindArguments(poolId, quantity, productIds, fromPools,
            entitleDate, consumer, async);

        Owner owner = ownerCurator.findOwnerById(consumer.getOwnerId());

        try {
            // I hate double negatives, but if they have accepted all
            // terms, we want comeToTerms to be true.
            long subTermsStart = System.currentTimeMillis();

            if (subAdapter.hasUnacceptedSubscriptionTerms(owner.getKey())) {
                ExceptionMessage message = new ExceptionMessage(
                    i18n.tr("You must first accept Red Hat''s Terms and conditions. Please visit {0}",
                    "https://www.redhat.com/wapps/tnc/ackrequired?site=candlepin" +
                    "&event=attachSubscription"));
                return Response.serverError().entity(message).build();
            }

            log.debug("Checked if consumer has unaccepted subscription terms in {}ms",
                (System.currentTimeMillis() - subTermsStart));
        }
        catch (SubscriptionServiceException e) {
            throw SubscriptionServiceExceptionTranslator.translate(e, this.i18n, log);
        }
        catch (CandlepinException e) {
            log.debug(e.getMessage(), e);
            throw e;
        }

        if (poolId != null && quantity == null) {
            Pool pool = poolService.get(poolId);
            quantity = pool != null ? consumerBindUtil.getQuantityToBind(pool, consumer) : 1;
        }

        //
        // HANDLE ASYNC
        //
        if (async) {
            JobConfig jobConfig;

            if (poolId != null) {
                String cfg = ConfigProperties.jobConfig(EntitlerJob.JOB_KEY, EntitlerJob.CFG_JOB_THROTTLE);
                int throttle = config.getInt(cfg);

                jobConfig = EntitlerJob.createConfig(throttle)
                    .setOwner(owner)
                    .setConsumer(consumer)
                    .setPoolQuantity(poolId, quantity);
            }
            else {
                jobConfig = EntitleByProductsJob.createConfig()
                    .setOwner(owner)
                    .setConsumer(consumer)
                    .setProductIds(productIds)
                    .setEntitleDate(entitleDate)
                    .setPools(fromPools);
            }

            // events will be triggered by the job
            AsyncJobStatus status = null;

            try {
                status = jobManager.queueJob(jobConfig);
            }
            catch (JobException e) {
                String errmsg = this.i18n.tr("An unexpected exception occurred " +
                    "while scheduling job \"{0}\"", jobConfig.getJobKey());
                log.error(errmsg, e);
                throw new IseException(errmsg, e);
            }

            AsyncJobStatusDTO statusDTO = this.translator.translate(status, AsyncJobStatusDTO.class);
            return Response.status(Response.Status.OK)
                .type(MediaType.APPLICATION_JSON)
                .entity(statusDTO)
                .build();
        }

        //
        // otherwise we do what we do today.
        //
        List<Entitlement> entitlements = null;

        if (poolId != null) {
            entitlements = entitler.bindByPoolQuantity(consumer, poolId,
                quantity);
        }
        else {
            try {
                AutobindData autobindData = new AutobindData(consumer, owner)
                    .on(entitleDate)
                    .forProducts(productIds)
                    .withPools(fromPools);

                entitlements = entitler.bindByProducts(autobindData);
            }
            catch (AutobindDisabledForOwnerException e) {
                if (owner.isUsingSimpleContentAccess()) {
                    log.debug("Ignoring request to auto-attach. " +
                        "Attaching subscriptions is disabled for org \"{}\" " +
                        "because simple content access is enabled.", owner.getKey(), e);
                    return Response.status(Response.Status.OK).build();
                }
                else {
                    throw new BadRequestException(i18n.tr("Ignoring request to auto-attach. " +
                        "It is disabled for org \"{0}\".", owner.getKey()), e);
                }
            }
            catch (AutobindHypervisorDisabledException e) {
                throw new BadRequestException(i18n.tr("Ignoring request to auto-attach. " +
                    "It is disabled for org \"{0}\" because of the hypervisor auto-attach setting.",
                    owner.getKey()), e);
            }
        }

        List<EntitlementDTO> entitlementDTOs = null;
        if (entitlements != null) {
            entitlementDTOs = new ArrayList<>();

            for (Entitlement ent : entitlements) {
                // we need to supply the compliance type for the pools
                // the method in this class does not do quantity
                addCalculatedAttributes(ent);

                entitlementDTOs.add(this.translator.translate(ent, EntitlementDTO.class));
            }
        }

        // Trigger events:
        entitler.sendEvents(entitlements);

        return Response.status(Response.Status.OK)
            .type(MediaType.APPLICATION_JSON).entity(entitlementDTOs).build();
    }

    @Override
    @Transactional
    public List<PoolQuantityDTO> dryBind(@Verify(Consumer.class) String consumerUuid, String serviceLevel) {
        // Verify consumer exists:
        Consumer consumer = consumerCurator.verifyAndLookupConsumer(consumerUuid);
        Owner owner = ownerCurator.findOwnerById(consumer.getOwnerId());

        if (owner.isAutobindDisabled()) {
            String message = "";

            if (owner.isUsingSimpleContentAccess()) {
                log.debug("Organization \"{}\" has auto-attach disabled because " +
                    "simple content access is enabled.", owner.getKey());
                return Collections.emptyList();
            }
            else {
                message = (i18n.tr("Organization \"{0}\" has auto-attach disabled.", owner.getKey()));
                throw new BadRequestException(message);
            }
        }

        List<PoolQuantity> dryRunPools = new ArrayList<>();

        try {
            // BZ 1618398 Remove validation check on consumer service level
            // consumerBindUtil.validateServiceLevel(consumer.getOwnerId(), serviceLevel);
            dryRunPools = entitler.getDryRun(consumer, owner, serviceLevel);
        }
        catch (ForbiddenException e) {
            return Collections.emptyList();
        }
        catch (BadRequestException e) {
            throw e;
        }
        catch (RuntimeException e) {
            log.debug("Unexpected exception occurred while performing dry-run:", e);
            return Collections.emptyList();
        }

        if (dryRunPools != null) {
            List<PoolQuantityDTO> dryRunPoolDtos = new ArrayList<>();
            for (PoolQuantity pq : dryRunPools) {
                dryRunPoolDtos.add(this.translator.translate(pq, PoolQuantityDTO.class));
            }

            return dryRunPoolDtos;
        }
        else {
            return Collections.emptyList();
        }
    }

    @Override
    @Transactional
    public List<EntitlementDTO> listEntitlements(
        @Verify(Consumer.class) String consumerUuid,
        String productId,
        Boolean regen,
        List<String> attrFilters,
        Integer page, Integer perPage, String order, String sortBy) {

        Consumer consumer = consumerCurator.verifyAndLookupConsumer(consumerUuid);
        PageRequest pageRequest = ResteasyContext.getContextData(PageRequest.class);
        if (regen) {
            revokeOnGuestMigration(consumer);
        }

        EntitlementFilterBuilder filters = new EntitlementFilterBuilder();

        new KeyValueStringParser(this.i18n).parseKeyValuePairs(attrFilters)
            .forEach(kvpair -> filters.addAttributeFilter(kvpair.getKey(), kvpair.getValue()));

        Page<List<Entitlement>> entitlementsPage = entitlementCurator.listByConsumer(consumer, productId,
            filters, pageRequest);

        // Store the page for the LinkHeaderPostInterceptor
        ResteasyContext.pushContext(Page.class, entitlementsPage);

        if (regen) {
            poolManager.regenerateDirtyEntitlements(entitlementsPage.getPageData());
            this.entitlementCurator.flush();
        }
        else {
            log.debug("Skipping certificate regeneration.");
        }

        // we need to supply the compliance type for the pools
        // the method in this class does not do quantity
        if (entitlementsPage.getPageData() != null) {
            for (Entitlement ent : entitlementsPage.getPageData()) {
                addCalculatedAttributes(ent);
            }
        }

        List<EntitlementDTO> entitlementDTOs = new ArrayList<>();
        for (Entitlement entitlement : entitlementsPage.getPageData()) {
            entitlementDTOs.add(this.translator.translate(entitlement, EntitlementDTO.class));
        }

        return entitlementDTOs;
    }

    @Override
    @Transactional
    public OwnerDTO getOwnerByConsumerUuid(@Verify(Consumer.class) String consumerUuid) {
        Consumer consumer = consumerCurator.verifyAndLookupConsumer(consumerUuid);
        Owner owner = ownerCurator.findOwnerById(consumer.getOwnerId());

        OwnerDTO dto = translator.translate(owner, OwnerDTO.class);
        // Strip upstreamConsumer from the response to prevent leaking the manifest
        // consumer's identity certificate and key to registered clients (SAT-42216).
        dto.setUpstreamConsumer(null);
        return dto;
    }

    @Override
    @Transactional
    public DeleteResult unbindAll(@Verify(Consumer.class) String consumerUuid) {

        // FIXME: just a stub, needs CertifcateService (and/or a
        // CertificateCurator) to lookup by serialNumber
        Consumer consumer = consumerCurator.verifyAndLookupConsumer(consumerUuid);

        int total = this.poolService.revokeAllEntitlements(consumer, true);
        log.debug("Revoked {} entitlements from {}", total, consumerUuid);
        DeleteResult dr = new DeleteResult();
        dr.setDeletedRecords(total);
        return dr;

        // Need to parse off the value of subscriptionNumberArgs, probably
        // use comma separated see IntergerList in sparklines example in
        // jersey examples find all entitlements for this consumer and
        // subscription numbers delete all of those (and/or return them to
        // entitlement pool)
    }

    @Override
    @Transactional
    public void unbindByEntitlementId(@Verify(Consumer.class) String consumerUuid,
        @Verify(Entitlement.class) String dbid) {
        Consumer consumer = consumerCurator.verifyAndLookupConsumer(consumerUuid);
        Entitlement toDelete = entitlementCurator.get(dbid);
        if (toDelete != null && toDelete.getConsumer().getId().equals(consumer.getId())) {
            this.poolService.revokeEntitlement(toDelete);
            return;
        }

        throw new NotFoundException(i18n.tr(
            "Entitlement with ID \"{0}\" could not be found.", dbid));
    }

    @Override
    @Transactional
    public void unbindBySerial(@Verify(Consumer.class) String consumerUuid, Long serial) {
        Consumer consumer = consumerCurator.verifyAndLookupConsumer(consumerUuid);
        Entitlement toDelete = entitlementCurator
            .findByCertificateSerial(serial);

        if (toDelete != null && toDelete.getConsumer().getId().equals(consumer.getId())) {
            this.poolService.revokeEntitlement(toDelete);
            return;
        }
        throw new NotFoundException(i18n.tr(
            "Entitlement Certificate with serial number \"{0}\" could not be found.",
            serial.toString())); // prevent serial number formatting.
    }

    @Override
    @Transactional
    public void unbindByPool(@Verify(Consumer.class) String consumerUuid, String poolId) {
        Consumer consumer = consumerCurator.verifyAndLookupConsumer(consumerUuid);
        List<Entitlement> entitlementsToDelete = entitlementCurator
            .listByConsumerAndPoolId(consumer, poolId);
        if (!entitlementsToDelete.isEmpty()) {
            for (Entitlement toDelete : entitlementsToDelete) {
                this.poolService.revokeEntitlement(toDelete);
            }
        }
        else {
            throw new NotFoundException(i18n.tr(
                "No entitlements for consumer \"{0}\" with pool id \"{1}\"", consumerUuid, poolId));
        }
    }

    private Entitlement verifyAndLookupEntitlement(String entitlementId) {
        Entitlement entitlement = entitlementCurator.get(entitlementId);
        if (entitlement == null) {
            throw new NotFoundException(i18n.tr("Entitlement with ID \"{0}\" could not be found.",
                entitlementId));
        }

        return entitlement;
    }

    @Override
    @Transactional
    @UpdateConsumerCheckIn
    public void regenerateEntitlementCertificates(@Verify(Consumer.class) String consumerUuid,
        String entitlementId, Boolean lazyRegen, Boolean cleanupEntitlements) {

        Consumer consumer = consumerCurator.verifyAndLookupConsumer(consumerUuid);
        Entitlement entitlement = null;
        if (entitlementId != null) {
            entitlement = this.verifyAndLookupEntitlement(entitlementId);
            if (!consumer.getId().equals(entitlement.getConsumer().getId())) {
                throw new NotFoundException(i18n.tr("Entitlement with ID \"{0}\" could not be found.",
                    entitlementId));
            }
        }

        // Normalize boxed flags to avoid any NPEs during unboxing
        lazyRegen = lazyRegen == null || lazyRegen;
        cleanupEntitlements = cleanupEntitlements != null && cleanupEntitlements;

        // If consumer is in an org running in SCA mode and the client has requested entitlement cleanup,
        // revoke all entitlements. They won't be needing them anymore, apparently.
        if (cleanupEntitlements && consumer.getOwner().isUsingSimpleContentAccess()) {
            // At the time of writing, we should only be doing this cleanup in SCA mode, which
            // omits consumer status calculation anyway. As a result, we can save some time by
            // skipping the recalculation during revocation.
            log.info("Cleaning up entitlements for consumer: {}", consumer);
            this.poolService.revokeAllEntitlements(consumer, false);
            if (entitlement != null) {
                return;
            }
        }

        if (entitlement != null) {
            this.entCertService.regenerateCertificatesOf(entitlement, lazyRegen);
        }
        else {
            this.entCertService.regenerateCertificatesOf(consumer, lazyRegen);
        }
    }

    /**
     * Retrieves a compressed file representation of a Consumer (manifest).
     *
     * @deprecated use GET /consumers/:consumer_uuid/export/async
     * @param consumerUuid
     * @param cdnLabel
     * @param webAppPrefix
     * @param apiUrl
     * @return the generated file archive.
     */
    @Deprecated
    @Override
    @Transactional
    public File exportData(@Verify(Consumer.class) String consumerUuid, String cdnLabel, String webAppPrefix,
        String apiUrl) {
        Consumer consumer = consumerCurator.verifyAndLookupConsumer(consumerUuid);
        HttpServletResponse response = ResteasyContext.getContextData(HttpServletResponse.class);
        try {
            File archive = manifestManager.generateManifest(consumerUuid, cdnLabel, webAppPrefix);
            response.addHeader("Content-Disposition", "attachment; filename=" + archive.getName());
            return archive;
        }
        catch (ExportCreationException e) {
            throw new IseException(i18n.tr("Unable to create export archive"), e);
        }
        catch (CryptoCapabilitiesException e) {
            throw new ConflictException(i18n.tr("Unable to determine the signature scheme for consumer: {0}",
                consumer.getUuid()), e);
        }
    }

    /**
     * Initiates an async generation of a compressed file representation of a {@link Consumer} (manifest).
     * The response will contain the id of the job from which its result data will contain the href to
     * download the generated file.
     *
     * @param consumerUuid the uuid of the target consumer.
     * @param cdnLabel the CDN label to store in the meta file.
     * @param webAppPrefix the URL pointing to the manifest's originating web application.
     * @param apiUrl the API URL pointing to the manifest's originating candlepin API.
     * @return the details of the async export job that is to be started.
     */
    @Override
    @Transactional
    public AsyncJobStatusDTO exportDataAsync(@Verify(Consumer.class) String consumerUuid,
        String cdnLabel, String webAppPrefix, String apiUrl) {
        Consumer consumer = consumerCurator.verifyAndLookupConsumer(consumerUuid);

        Owner owner = ownerCurator.findOwnerById(consumer.getOwnerId());

        JobConfig config = manifestManager.generateManifestAsync(consumerUuid, owner, cdnLabel, webAppPrefix);
        AsyncJobStatus job = null;

        try {
            job = this.jobManager.queueJob(config);
        }
        catch (JobException e) {
            String errmsg = this.i18n.tr("An unexpected exception occurred " +
                "while scheduling job \"{0}\"", config.getJobKey());
            log.error(errmsg, e);
            throw new IseException(errmsg, e);
        }

        return this.translator.translate(job, AsyncJobStatusDTO.class);
    }

    /**
     * Queues asynchronous generation and storage of a version 2 manifest for a consumer
     * <p>
     * Looks up the consumer and its owner, delegates export eligibility validation and job configuration
     * to the manifest manager, and queues the export job. The returned status identifies the job to poll;
     * after successful completion, its result supplies the export ID and download link for the stored manifest.
     * Manifest generation runs in the background and uses the configured API and web application URLs.
     *
     * @param consumerUuid
     *     UUID of the manifest consumer whose owner's subscriptions and products are to be exported
     * @throws ForbiddenException
     *     if the consumer's type does not support manifest exports
     * @throws IseException
     *     if the export job cannot be queued
     * @return the status of the queued export job
     */
    @Override
    public AsyncJobStatusDTO exportDataAsyncV2(@Verify(Consumer.class) String consumerUuid) {
        Consumer consumer = consumerCurator.verifyAndLookupConsumer(consumerUuid);

        Owner owner = ownerCurator.findOwnerById(consumer.getOwnerId());

        JobConfig<ExportJobV2.ExportJobConfigV2> jobConfig = manifestManager.generateManifestAsyncV2(consumerUuid, owner);

        AsyncJobStatus job = null;

        try {
            job = this.jobManager.queueJob(jobConfig);
        }
        catch (JobException e) {
            String errmsg = this.i18n.tr("An unexpected exception occurred " +
                "while scheduling job \"{0}\"", jobConfig.getJobKey());
            log.error(errmsg, e);
            throw new IseException(errmsg, e);
        }

        return this.translator.translate(job, AsyncJobStatusDTO.class);
    }

    /**
     * Downloads an asynchronously generated consumer export file (manifest). If the file
     * was successfully downloaded, it will be deleted.
     *
     * @param consumerUuid the UUID of the target consumer.
     * @param exportId the id of the stored export.
     */
    @Override
    @Transactional
    public File downloadExistingExport(@Verify(Consumer.class) String consumerUuid, String exportId) {
        Consumer consumer = consumerCurator.verifyAndLookupConsumer(consumerUuid);
        HttpServletResponse response = ResteasyContext.getContextData(HttpServletResponse.class);
        // *******************************************************************************
        // NOTE: If changing the path or parameters of this end point, be sure to update
        // the HREF generation in ExportResult.buildAsyncDownloadManifestHref.
        // *******************************************************************************

        // The response for this request is formulated a little different for this
        // file download. In some cases, such as for a hibernate DB file service, we must
        // stream the results from the DB to the client by directly writing to the
        // response output stream.
        //
        // NOTE: Passing the database input stream to the response builder seems
        //       like it would be a correct approach here, but large object streaming
        //       can only be done inside a single transaction, so we have to stream it
        //       manually.
        // TODO See if there is a way to get RestEasy to do this so we don't have to.
        manifestManager.writeStoredExportToResponse(exportId, consumerUuid, response);

        // On successful manifest read, delete the record. The manifest can only be
        // downloaded once and must then be regenerated.
        manifestManager.deleteStoredManifest(exportId);

        // Done intentionally due to OpenAPI constraints on return type.
        return null;
    }

    /**
     * Retrieves a single Consumer & regenerate Identity Certificates
     *
     * @param uuid uuid of the consumer sought.
     * @return a Consumer object
     * @httpcode 400
     * @httpcode 404
     * @httpcode 200
     */
    @Override
    @Transactional
    public ConsumerDTO regenerateIdentityCertificates(@Verify(Consumer.class) String uuid) {
        Consumer consumer = consumerCurator.verifyAndLookupConsumer(uuid);
        consumer = regenerateIdentityCertificate(consumer);
        return translator.translate(consumer, ConsumerDTO.class);
    }

    /**
     * Identity Certificate regeneration for a given consumer.
     * Includes persistence of the certificate and consumer
     *
     * @param consumer consumer that will get new identity cert
     * @return a Consumer object
     */
    private Consumer regenerateIdentityCertificate(Consumer consumer) {
        EventBuilder eventBuilder = eventFactory
            .getEventBuilder(Target.CONSUMER, Type.MODIFIED)
            .setEventData(consumer);

        IdentityCertificate ic = generateIdCert(consumer, true);
        consumer.setIdCert(ic);
        consumerCurator.update(consumer);
        sink.queueEvent(eventBuilder.setEventData(consumer).buildEvent());
        return consumer;
    }

    /**
     * Generates the identity certificate for the given consumer and user.
     * Throws RuntimeException if there is a problem with generating the
     * certificate.
     * <p>
     * Regenerating an Id Cert is ok to do at any time. Since we only check
     * that the cert's date range is valid, and that it is signed by us,
     * and that the consumer UUID is in our db, it doesn't matter if the actual
     * cert itself is the one stored in our db (and therefore the most recent
     * version) or not.
     *
     * @param c
     *  Consumer whose certificate needs to be generated
     *
     * @param regen
     *  if true, forces a regen of the certificate
     *
     * @throws BadRequestException
     *  if unable to generate or regenerate an ID certificate
     *
     * @throws ConflictException
     *  if unable to generate or regenerate an ID certificate due to cryptographic issues
     *
     * @return an IdentityCertificate object
     */
    private IdentityCertificate generateIdCert(Consumer c, boolean regen) {
        IdentityCertificate idCert = null;

        try {
            idCert = regen ?
                identityCertificateGenerator.regenerate(c) :
                identityCertificateGenerator.generate(c);

            if (idCert == null) {
                throw new BadRequestException(i18n.tr("Problem regenerating ID cert for unit {0}", c));
            }
        }
        catch (CertificateCreationException e) {
            log.error("Problem regenerating ID cert for unit:", e);
            throw new BadRequestException(i18n.tr("Problem regenerating ID cert for unit {0}", c), e);
        }
        catch (CryptoCapabilitiesException e) {
            String msg = i18n.tr("Unable to generate ID certificate for consumer: {0}", c.getUuid());
            throw new ConflictException(msg, e);
        }

        log.debug("Generated identity cert: {}", idCert.getSerial());
        return idCert;
    }

    @Override
    @Transactional
    public List<ConsumerDTOArrayElement> getGuests(@Verify(Consumer.class) String consumerUuid) {
        Consumer consumer = consumerCurator.verifyAndLookupConsumer(consumerUuid);
        List<Consumer> consumers = consumerCurator.getGuests(consumer);
        return translate(consumers);
    }

    private List<ConsumerDTOArrayElement> translate(List<Consumer> consumers) {
        if (consumers != null) {
            List<ConsumerDTOArrayElement> results = new LinkedList<>();
            for (Consumer consumer : consumers) {
                results.add(translator.translate(consumer, ConsumerDTOArrayElement.class));
            }
            return results;
        }
        else {
            return null;
        }
    }

    @Override
    @Transactional
    public ConsumerDTO getHost(@Verify(Consumer.class) String consumerUuid) {
        Consumer consumer = consumerCurator.verifyAndLookupConsumer(consumerUuid);

        if (consumer.getFact(Consumer.Facts.VIRT_UUID) == null ||
            consumer.getFact(Consumer.Facts.VIRT_UUID).trim().equals("")) {
            throw new BadRequestException(i18n.tr("The system with UUID {0} is not a virtual guest.",
                consumer.getUuid()));
        }

        Consumer host = consumerCurator.getHost(consumer.getFact(Consumer.Facts.VIRT_UUID),
            consumer.getOwnerId());

        return translator.translate(host, ConsumerDTO.class);
    }

    @Override
    @Transactional
    public ReleaseVerDTO getRelease(@Verify(Consumer.class) String consumerUuid) {
        Consumer consumer = consumerCurator.verifyAndLookupConsumer(consumerUuid);
        ReleaseVerDTO release = new ReleaseVerDTO();

        if (consumer.getReleaseVer() != null) {
            return release.releaseVer(consumer.getReleaseVer().getReleaseVer());
        }
        else {
            release.setReleaseVer("");
        }

        return release;
    }

    private static final ComplianceStatusDTO GET_COMPLIANCE_STATUS_RESPONSE = new ComplianceStatusDTO()
        .compliant(true)
        .status(ComplianceStatus.GRAY)
        .partiallyCompliantProducts(Map.of())
        .productComplianceDateRanges(Map.of())
        .reasons(Set.of())
        .compliantProducts(Map.of())
        .nonCompliantProducts(Set.of())
        .partialStacks(Map.of());

    @Override
    @SecurityHole(consumer = true)
    @Transactional
    public ComplianceStatusDTO getComplianceStatus(String uuid, OffsetDateTime onDate) {

        // We are returning a static response here and short circuiting legacy entitlement mode logic to
        // improve performance

        return GET_COMPLIANCE_STATUS_RESPONSE;
    }

    @Override
    @Transactional
    public SystemPurposeComplianceStatusDTO getSystemPurposeComplianceStatus(
        @Verify(Consumer.class) String uuid, OffsetDateTime onDate) {
        SystemPurposeComplianceStatus status = null;
        Consumer consumer = consumerCurator.verifyAndLookupConsumer(uuid);
        Date date = Util.toDate(onDate);
        status = this.systemPurposeComplianceRules.getStatus(consumer, consumer.getEntitlements(), null,
            date, true);

        return this.translator.translate(status, SystemPurposeComplianceStatusDTO.class);
    }

    @Override
    @Transactional
    public Map<String, ComplianceStatusDTO> getComplianceStatusList(
        @Verify(value = Consumer.class, nullable = true) List<String> uuids) {

        Map<String, ComplianceStatusDTO> results = new HashMap<>();

        if (uuids != null && !uuids.isEmpty()) {
            for (Consumer consumer : consumerCurator.findByUuids(uuids)) {
                ComplianceStatus status;

                status = complianceRules.getStatus(consumer, null);

                results.put(consumer.getUuid(), this.translator.translate(status, ComplianceStatusDTO.class));
            }
        }

        return results;
    }

    @Override
    @Transactional
    public void removeDeletionRecords(String uuid) {
        log.warn("Received request to remove consumer deletion records for consumer UUID: {}", uuid);

        // wtf...? This method should not exist, and everything about its assumptions are wrong.
        List<DeletedConsumer> records = this.deletedConsumerCurator.findByConsumerUuid(uuid);
        if (records == null || records.isEmpty()) {
            throw new NotFoundException(
                this.i18n.tr("Deletion record for hypervisor \"{0}\" not found.", uuid));
        }

        log.info("Deleting {} consumer deletion records with consumer UUID: {}", records.size(), uuid);
        for (DeletedConsumer rec : records) {
            this.deletedConsumerCurator.delete(rec);
        }

        // I guess we're just outputting nothing here...?
    }

    private void addCalculatedAttributes(Entitlement ent) {
        // With no consumer/date, this will not build suggested quantity
        Map<String, String> calculatedAttributes = calculatedAttributesUtil
            .buildCalculatedAttributes(ent.getPool(), null);
        ent.getPool().setCalculatedAttributes(calculatedAttributes);
    }

    public String getFactValue(Map<String, String> facts, String factsKey) {
        if (facts != null) {
            return facts.get(factsKey);
        }
        return null;
    }

    /**
     * Populates the specified entities with data from the provided guestIds.
     *
     * @param entities
     *  The entities instance to populate
     *
     * @param guestIds
     *  The list of string containing the guestIds to populate the entity
     *
     * @throws IllegalArgumentException
     *  if either entity or dto are null
     */
    protected void populateEntities(List<GuestId> entities, List<String> guestIds) {
        if (entities == null) {
            throw new IllegalArgumentException("the guestId model entity is null");
        }

        if (guestIds == null) {
            throw new IllegalArgumentException("the list of guestId is null");
        }

        for (String guestId : guestIds) {
            if (guestId == null) {
                continue;
            }
            entities.add(new GuestId(guestId));
        }
    }
}
