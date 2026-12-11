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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.candlepin.test.TestUtil.createConsumerDTO;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.candlepin.auth.Access;
import org.candlepin.auth.ConsumerPrincipal;
import org.candlepin.auth.Principal;
import org.candlepin.auth.UserPrincipal;
import org.candlepin.auth.permissions.Permission;
import org.candlepin.config.ConfigProperties;
import org.candlepin.controller.ContentAccessMode;
import org.candlepin.controller.PoolService;
import org.candlepin.dto.api.server.v1.CertificateDTO;
import org.candlepin.dto.api.server.v1.CertificateSerialDTO;
import org.candlepin.dto.api.server.v1.ConsumerDTO;
import org.candlepin.dto.api.server.v1.ConsumerInstalledProductDTO;
import org.candlepin.dto.api.server.v1.ConsumerTypeDTO;
import org.candlepin.dto.api.server.v1.CryptographicCapabilitiesDTO;
import org.candlepin.dto.api.server.v1.EntitlementDTO;
import org.candlepin.dto.api.server.v1.HypervisorIdDTO;
import org.candlepin.dto.api.server.v1.OwnerDTO;
import org.candlepin.dto.api.server.v1.ReleaseVerDTO;
import org.candlepin.exceptions.BadRequestException;
import org.candlepin.exceptions.ConflictException;
import org.candlepin.exceptions.ForbiddenException;
import org.candlepin.exceptions.NotFoundException;
import org.candlepin.guice.PrincipalProvider;
import org.candlepin.model.CertificateSerial;
import org.candlepin.model.CloudIdentifierFacts;
import org.candlepin.model.CloudProfileFacts;
import org.candlepin.model.Consumer;
import org.candlepin.model.ConsumerType;
import org.candlepin.model.ConsumerType.ConsumerTypeEnum;
import org.candlepin.model.Entitlement;
import org.candlepin.model.IdentityCertificate;
import org.candlepin.model.Owner;
import org.candlepin.model.Pool;
import org.candlepin.model.Product;
import org.candlepin.model.Role;
import org.candlepin.model.User;
import org.candlepin.pki.OidUtil;
import org.candlepin.pki.Scheme;
import org.candlepin.pki.certs.IdentityCertificateGenerator;
import org.candlepin.test.CryptoUtil;
import org.candlepin.test.DatabaseTestFixture;
import org.candlepin.test.TestUtil;
import org.candlepin.util.Util;
import org.jboss.resteasy.core.ResteasyContext;
import org.jboss.resteasy.mock.MockHttpRequest;
import org.jboss.resteasy.spi.HttpRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Path;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.ws.rs.core.Response;


public class ConsumerResourceIntegrationTest extends DatabaseTestFixture {
    private static final String METADATA_VALUE = "jsontestname";
    private static final String METADATA_NAME = "name";
    private static final String CONSUMER_NAME = "consumer_name";
    private static final String USER_NAME = "testing user";

    private PoolService poolService;
    private ConsumerResource consumerResource;
    private IdentityCertificateGenerator idCertGenerator;

    private ConsumerType standardSystemType;
    private ConsumerTypeDTO standardSystemTypeDTO;
    private ConsumerType personType;
    private ConsumerTypeDTO personTypeDTO;
    private Consumer consumer;
    private Product product;
    private Pool pool;

    private Principal principal;
    private Owner owner;
    private OwnerDTO ownerDTO;
    private Role ownerAdminRole;

    private PrincipalProvider principalProvider;

    private User someuser;

    @TempDir
    private Path exportDirectory;

    private static final String DEFAULT_SERVICE_LEVEL = "VIP";

    public static Stream<Arguments> supportedSignatureAlgorithmsSource() {
        return CryptoUtil.SUPPORTED_SCHEMES.values()
            .stream()
            .map(Scheme::signatureAlgorithm)
            .map(Arguments::of);
    }

    public static Stream<Arguments> supportedKeyAlgorithmsSource() {
        return CryptoUtil.SUPPORTED_SCHEMES.values()
            .stream()
            .map(Scheme::keyAlgorithm)
            .map(Arguments::of);
    }

    public static Stream<Arguments> largeAlgorithmOidsSource() {
        StringBuilder largeOidBuilder = new StringBuilder();
        for (int i = 1; i <= Consumer.ALGORITHM_OIDS_MAX_LENGTH; ++i) {
            largeOidBuilder.append(i).append('.');

            if (largeOidBuilder.length() > Consumer.ALGORITHM_OIDS_MAX_LENGTH) {
                break; // no reason to keep going once the OID is large enough to hit the max on its own
            }
        }

        List<String> largeOidCount = new ArrayList<>();
        for (int i = 1; i <= Consumer.ALGORITHM_OIDS_MAX_LENGTH; ++i) {
            largeOidCount.add(String.valueOf(i));

            if (String.join(",", largeOidCount).length() > Consumer.ALGORITHM_OIDS_MAX_LENGTH) {
                break; // we can abort once the stringified size is enough to hit the max column size
            }
        }

        return Stream.of(
            Arguments.of(List.of(largeOidBuilder.toString())),
            Arguments.of(largeOidCount));
    }

    public static Stream<Arguments> systemConsumerContentAccessModeInputSource() {
        String entMode = ContentAccessMode.ENTITLEMENT.toDatabaseValue();
        String scaMode = ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue();

        return Stream.of(
            Arguments.of(entMode, null, false),
            Arguments.of(scaMode, null, false),
            Arguments.of("potato", null, false),
            Arguments.of("", null, true),
            Arguments.of(null, null, true));
    }

    public static Stream<Arguments> manifestConsumerContentAccessModeInputSource() {
        String entMode = ContentAccessMode.ENTITLEMENT.toDatabaseValue();
        String scaMode = ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue();
        String combined = String.join(",", entMode, scaMode);

        return Stream.of(
            Arguments.of(entMode, entMode, entMode, entMode, true),
            Arguments.of(entMode, entMode, scaMode, entMode, false),
            Arguments.of(entMode, entMode, "potato", entMode, false),
            Arguments.of(entMode, entMode, "", null, true),
            Arguments.of(entMode, entMode, null, entMode, true),

            Arguments.of(scaMode, scaMode, entMode, scaMode, false),
            Arguments.of(scaMode, scaMode, scaMode, scaMode, true),
            Arguments.of(scaMode, scaMode, "potato", scaMode, false),
            Arguments.of(scaMode, scaMode, "", null, true),
            Arguments.of(scaMode, scaMode, null, scaMode, true),

            Arguments.of(combined, entMode, entMode, entMode, true),
            Arguments.of(combined, entMode, scaMode, scaMode, true),
            Arguments.of(combined, entMode, "potato", scaMode, false),
            Arguments.of(combined, entMode, "", null, true),
            Arguments.of(combined, entMode, null, scaMode, true),

            Arguments.of(combined, scaMode, entMode, entMode, true),
            Arguments.of(combined, scaMode, scaMode, scaMode, true),
            Arguments.of(combined, scaMode, "potato", null, false),
            Arguments.of(combined, scaMode, "", null, true),
            Arguments.of(combined, scaMode, null, scaMode, true));
    }

    @BeforeEach
    @Override
    public void init() throws Exception {
        super.init(false);
        this.config.setProperty(ConfigProperties.SYNC_WORK_DIR, this.exportDirectory.toString());

        poolService = injector.getInstance(PoolService.class);
        consumerResource = injector.getInstance(ConsumerResource.class);
        idCertGenerator = injector.getInstance(IdentityCertificateGenerator.class);

        standardSystemType = consumerTypeCurator.create(new ConsumerType("standard-system"));
        standardSystemTypeDTO = modelTranslator.translate(standardSystemType, ConsumerTypeDTO.class);
        personType = consumerTypeCurator.create(new ConsumerType(ConsumerTypeEnum.PERSON));
        personTypeDTO = modelTranslator.translate(personType, ConsumerTypeDTO.class);

        this.owner = new Owner()
            .setKey("test-owner")
            .setDisplayName("test-owner")
            .setDefaultServiceLevel(DEFAULT_SERVICE_LEVEL);

        // Many of these tests were written before the conception of SCA mode, so explicitly set the
        // shared owners's CA mode to entitlement. In the future, the tests should be updated to
        // (a) not use shared data like this, and (b) be explicit about the operating mode necessary
        // for testing a given unit.
        this.owner.setContentAccessModeList(ContentAccessMode.ENTITLEMENT.toDatabaseValue())
            .setContentAccessMode(ContentAccessMode.ENTITLEMENT.toDatabaseValue());

        this.owner = this.ownerCurator.create(owner);

        this.ownerDTO = modelTranslator.translate(owner, OwnerDTO.class);

        this.principalProvider = mock(PrincipalProvider.class);
        someuser = userCurator.create(new User(USER_NAME, "dontcare"));

        ownerAdminRole = createAdminRole(owner);
        ownerAdminRole.addUser(someuser);
        roleCurator.create(ownerAdminRole);

        Collection<Permission> perms = permissionFactory.createPermissions(someuser,
            ownerAdminRole.getPermissions());

        principal = new UserPrincipal(USER_NAME, perms, false);
        setupPrincipal(principal);

        consumer = TestUtil.createConsumer(standardSystemType, owner);
        consumerCurator.create(consumer);

        product = TestUtil.createProduct();
        product.setAttribute(Product.Attributes.SUPPORT_LEVEL, DEFAULT_SERVICE_LEVEL);
        productCurator.create(product);

        pool = createPool(owner, product, 10L,
            TestUtil.createDate(2010, 1, 1), TestUtil.createDateOffset(10, 0, 0));
    }

    @Test
    void getCerts() throws Exception {
        ConsumerPrincipal principal = new ConsumerPrincipal(consumer, owner);
        ResteasyContext.pushContext(Principal.class, principal);
        MockHttpRequest mockReq = MockHttpRequest.create("GET", "http://localhost/candlepin/fake")
            .header("accept", "application/json");
        ResteasyContext.pushContext(HttpRequest.class, mockReq);
        ResteasyContext.pushContext(HttpServletResponse.class, mock(HttpServletResponse.class));

        consumerResource.bind(consumer.getUuid(), pool.getId(), null, 1, null, null, false, null, null);

        Response response = this.consumerResource.exportCertificates(consumer.getUuid(), null);
        assertThat(response)
            .isNotNull()
            .extracting(Response::getEntity)
            .isInstanceOf(Stream.class);

        List<CertificateDTO> certificates = ((Stream<CertificateDTO>) response.getEntity()).toList();
        assertThat(certificates).hasSize(1);
    }

    @Test
    void getSerialFiltering() throws Exception {
        ConsumerPrincipal principal = new ConsumerPrincipal(consumer, owner);
        ResteasyContext.pushContext(Principal.class, principal);
        MockHttpRequest mockReq = MockHttpRequest.create("GET", "http://localhost/candlepin/fake")
            .header("accept", "application/json");
        ResteasyContext.pushContext(HttpRequest.class, mockReq);
        ResteasyContext.pushContext(HttpServletResponse.class, mock(HttpServletResponse.class));

        consumerResource.bind(consumer.getUuid(), pool.getId(), null, 1, null, null, false, null, null);
        consumerResource.bind(consumer.getUuid(), pool.getId(), null, 1, null, null, false, null, null);
        consumerResource.bind(consumer.getUuid(), pool.getId(), null, 1, null, null, false, null, null);
        consumerResource.bind(consumer.getUuid(), pool.getId(), null, 1, null, null, false, null, null);

        Response response = this.consumerResource.exportCertificates(consumer.getUuid(), null);
        assertThat(response)
            .isNotNull()
            .extracting(Response::getEntity)
            .isInstanceOf(Stream.class);

        List<CertificateDTO> certificates = ((Stream<CertificateDTO>) response.getEntity()).toList();
        assertThat(certificates)
            .hasSize(4);

        Long serial1 = certificates.get(0).getSerial().getId();
        Long serial2 = certificates.get(3).getSerial().getId();

        String serialsToFilter = serial1 + "," + serial2;

        response = this.consumerResource.exportCertificates(consumer.getUuid(), serialsToFilter);
        assertThat(response)
            .isNotNull()
            .extracting(Response::getEntity)
            .isInstanceOf(Stream.class);

        certificates = ((Stream<CertificateDTO>) response.getEntity()).toList();
        assertThat(certificates)
            .hasSize(2);

        assertThat(certificates.get(0).getSerial().getId()).isEqualTo(serial1);
        assertThat(certificates.get(1).getSerial().getId()).isEqualTo(serial2);
    }

    @Test
    @SuppressWarnings("checkstyle:indentation")
    void createConsumer() {
        ConsumerDTO toSubmit = createConsumerDTO(CONSUMER_NAME, USER_NAME, null,
            standardSystemTypeDTO);
        assertThat(toSubmit.getUuid()).isNull();
        toSubmit.putFactsItem(METADATA_NAME, METADATA_VALUE);
        ConsumerDTO submitted = consumerResource.createConsumer(
            toSubmit,
            someuser.getUsername(),
            owner.getKey(), null, true);

        assertThat(submitted).isNotNull();
        assertThat(Util.isUuid(submitted.getUuid())).isTrue();
        assertThat(consumerCurator.get(submitted.getId())).isNotNull();
        assertThat(submitted.getType().getLabel()).isEqualTo(standardSystemType.getLabel());
        assertThat(consumerResource.getFactValue(submitted.getFacts(), METADATA_NAME)).isEqualTo(METADATA_VALUE);
    }

    @Test
    void createConsumerForClaimedOwner() {
        Owner claimedOwner = this.ownerCurator.saveOrUpdate(createOwner()
            .setClaimed(true).setClaimantOwner(owner.getKey()));
        ConsumerDTO toSubmit = createConsumerDTO(CONSUMER_NAME, USER_NAME, toDto(claimedOwner),
            standardSystemTypeDTO);
        toSubmit.putFactsItem(METADATA_NAME, METADATA_VALUE);
        ConsumerDTO submitted = consumerResource.createConsumer(
            toSubmit,
            someuser.getUsername(),
            owner.getKey(), null, true);

        assertThat(submitted).isNotNull();
        assertThat(consumerCurator.get(submitted.getId())).isNotNull();
        assertThat(submitted.getType().getLabel()).isEqualTo(standardSystemType.getLabel());
        assertThat(consumerResource.getFactValue(submitted.getFacts(), METADATA_NAME)).isEqualTo(METADATA_VALUE);
        assertThat(submitted.getOwner().getKey()).isEqualTo(owner.getKey());
    }

    private static OwnerDTO toDto(Owner owner) {
        return new OwnerDTO()
            .key(owner.getKey())
            .displayName(owner.getDisplayName())
            .claimed(owner.getClaimed())
            .claimantOwner(owner.getClaimantOwner());
    }

    @Test
    @SuppressWarnings("checkstyle:indentation")
    void createConsumerVsDefaultServiceLevelForOwner() {
        ConsumerDTO toSubmit = createConsumerDTO(CONSUMER_NAME, USER_NAME, null, standardSystemTypeDTO);
        ConsumerDTO submitted = consumerResource.createConsumer(
            toSubmit,
            someuser.getUsername(),
            owner.getKey(), null, true);

        assertThat(submitted.getServiceLevel()).isEqualTo(DEFAULT_SERVICE_LEVEL);

    }

    @ParameterizedTest
    @ValueSource(strings = {
        "78d7e200-b7d6-4cfe-b7a9-5700e8094df3",
        "78D7E200-B7D6-4CFE-B7A9-5700E8094DF3",
        "78d7E200-b7d6-4cfe-B7a9-5700e8094DF3",
        "00000000-0000-0000-0000-000000000000",
        "ffffffff-ffff-ffff-ffff-ffffffffffff"
    })
    void createConsumerWithUUID(String uuid) {
        ConsumerDTO toSubmit = createConsumerDTO(CONSUMER_NAME, USER_NAME, null, standardSystemTypeDTO);
        assertThat(toSubmit.getId()).isNull();
        toSubmit.setUuid(uuid);
        toSubmit.putFactsItem(METADATA_NAME, METADATA_VALUE);

        ConsumerDTO submitted = consumerResource.createConsumer(toSubmit, null, owner.getKey(), null,
            true);
        assertThat(submitted).isNotNull();
        assertThat(submitted.getId()).isNotNull();
        assertThat(consumerCurator.get(submitted.getId())).isNotNull();
        assertThat(consumerCurator.findByUuid(uuid)).isNotNull();
        assertThat(submitted.getType().getLabel()).isEqualTo(standardSystemType.getLabel());
        assertThat(consumerResource.getFactValue(submitted.getFacts(), METADATA_NAME)).isEqualTo(METADATA_VALUE);
        assertThat(submitted.getUuid()).isEqualTo(uuid);

        // The second post should fail because of constraint failures
        ConsumerDTO anotherToSubmit = createConsumerDTO(CONSUMER_NAME, USER_NAME, null,
            standardSystemTypeDTO);
        anotherToSubmit.setUuid(uuid);
        anotherToSubmit.putFactsItem(METADATA_NAME, METADATA_VALUE);
        anotherToSubmit.setId(null);
        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> consumerResource.createConsumer(anotherToSubmit, null, owner.getKey(), null, true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "", " ", "invalid-uuid", "#/$%?", "1-1-1-1-1",
        "78d7e200b7d64cfeb7a95700e8094df3",
        "78d7e200-b7d6-4cfe-b7a9-5700e8094df",
        "78d7e200-b7d6-4cfe-b7a9-5700e8094df34",
        "78d7e20-0b7d6-4cfe-b7a9-5700e8094df3",
        "78d7e200-b7d6-4cfe-b7g9-5700e8094df3",
        " 78d7e200-b7d6-4cfe-b7a9-5700e8094df3",
        "78d7e200-b7d6-4cfe-b7a9-5700e8094df3\n",
        "{78d7e200-b7d6-4cfe-b7a9-5700e8094df3}",
        "７8d7e200-b7d6-4cfe-b7a9-5700e8094df3"
    })
    void createConsumerWithInvalidUUID(String uuid) {
        ConsumerDTO toSubmit = createConsumerDTO(CONSUMER_NAME, USER_NAME, null, this.standardSystemTypeDTO)
            .uuid(uuid);
        String ownerKey = this.owner.getKey();

        BadRequestException exception = assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> this.consumerResource.createConsumer(toSubmit, null, ownerKey, null, true)).actual();

        assertThat(exception.httpReturnCode()).isEqualTo(Response.Status.BAD_REQUEST);
        assertThat(exception.getMessage()).isEqualTo("Consumer UUID must be in UUID format.");
        assertThat(this.consumerCurator.findByUuid(uuid)).isNull();
    }

    @ParameterizedTest(name = "{displayName} {index}: {0} {1} {2} {3}")
    @MethodSource("manifestConsumerContentAccessModeInputSource")
    void manifestConsumerCreationContentAccessMode(String ownerModeList, String ownerMode,
        String providedContentAccessMode, String expectedConsumerMode, boolean validInputs) {

        this.owner.setContentAccessModeList(ownerModeList);
        this.owner.setContentAccessMode(ownerMode);

        ConsumerType manifestType = new ConsumerType("manifest");
        manifestType.setManifest(true);
        manifestType = this.consumerTypeCurator.create(manifestType);
        ConsumerTypeDTO manifestTypeDTO = modelTranslator.translate(manifestType, ConsumerTypeDTO.class);

        ConsumerDTO dto = createConsumerDTO(CONSUMER_NAME, USER_NAME, null, manifestTypeDTO);
        dto.setContentAccessMode(providedContentAccessMode);

        if (validInputs) {
            ConsumerDTO output = this.consumerResource
                .createConsumer(dto, null, this.owner.getKey(), null, false);

            assertThat(output).isNotNull();
            assertThat(output.getContentAccessMode()).isEqualTo(expectedConsumerMode);
        }
        else {
            assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> this.consumerResource.createConsumer(dto, null, this.owner.getKey(), null, false));
        }
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @MethodSource("systemConsumerContentAccessModeInputSource")
    void systemConsumerCreationContentAccessMode(String providedConsumerMode,
        String expectedConsumerMode, boolean validInputs) {

        ConsumerDTO dto = createConsumerDTO(CONSUMER_NAME, USER_NAME, null, this.standardSystemTypeDTO);
        dto.setContentAccessMode(providedConsumerMode);

        if (validInputs) {
            ConsumerDTO output = this.consumerResource
                .createConsumer(dto, null, this.owner.getKey(), null, false);

            assertThat(output).isNotNull();
            assertThat(output.getContentAccessMode()).isNull();
        }
        else {
            assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> this.consumerResource.createConsumer(dto, null, this.owner.getKey(), null, false));
        }
    }

    @Test
    @Disabled
    void deleteResource() {
        Consumer created = consumerCurator.create(new Consumer()
            .setName(CONSUMER_NAME)
            .setUsername(USER_NAME)
            .setOwner(owner)
            .setType(standardSystemType));
        consumerResource.deleteConsumer(consumer.getUuid());

        assertThat(consumerCurator.get(created.getId())).isNull();
    }

    @Test
    void username() {
        // not setting the username here - this should be set by
        // examining the user principal
        ConsumerDTO consumer = createConsumerDTO("random-consumer", null, null, standardSystemTypeDTO);
        consumer = consumerResource.createConsumer(consumer, null, null, null, true);

        assertThat(consumer.getUsername()).isEqualTo(USER_NAME);
    }

    @Test
    void readOnlyUsersCanGenerateExports() {
        // add an identity certificate for the export
        IdentityCertificate idCert = TestUtil.createIdCert();
        idCert.setId(null); // needs to be null to persist
        certSerialCurator.create(idCert.getSerial());
        identityCertificateCurator.create(idCert);
        consumer.setIdCert(idCert);

        consumer.setType(consumerTypeCurator.create(new ConsumerType(ConsumerTypeEnum.CANDLEPIN)));
        consumerCurator.update(consumer);
        setupPrincipal(owner, Access.READ_ONLY);
        securityInterceptor.enable();
        ResteasyContext.pushContext(HttpServletResponse.class, mock(HttpServletResponse.class));
        consumerResource.exportData(consumer.getUuid(), null, null, null);
        // if no exception, we're good
    }

    @SuppressWarnings("unchecked")
    @Test
    void bindByPool() {
        Response rsp = consumerResource.bind(
            consumer.getUuid(), pool.getId(), null, 1, null,
            null, false, null, null);

        List<EntitlementDTO> resultList = (List<EntitlementDTO>) rsp.getEntity();

        consumer = consumerCurator.findByUuid(consumer.getUuid());
        assertThat(consumer.getEntitlements()).hasSize(1);

        pool = poolService.get(pool.getId());
        assertThat(pool.getConsumed()).isEqualTo(Long.valueOf(1));
        assertThat(resultList).hasSize(1);
        assertThat(resultList.get(0).getPool().getId()).isEqualTo(pool.getId());

        Entitlement ent = new Entitlement();
        ent.setId(resultList.get(0).getId());

        assertThat(entitlementCertificateCurator.listForEntitlement(ent)).hasSize(1);
    }

    @Test
    void registerWithConsumerId() {
        ConsumerDTO toSubmit = createConsumerDTO(CONSUMER_NAME, USER_NAME, null, standardSystemTypeDTO);
        toSubmit.setUuid(Util.generateUUID());
        toSubmit.putFactsItem(METADATA_NAME, METADATA_VALUE);

        ConsumerDTO submitted = consumerResource.createConsumer(toSubmit, null, null, null, true);

        assertThat(submitted).isNotNull();
        assertThat(submitted.getUuid()).isEqualTo(toSubmit.getUuid());
        assertThat(consumerCurator.get(submitted.getId())).isNotNull();
        assertThat(submitted.getType().getLabel()).isEqualTo(standardSystemType.getLabel());
        assertThat(consumerResource.getFactValue(submitted.getFacts(), METADATA_NAME)).isEqualTo(METADATA_VALUE);

        // now pass in consumer type with null id just like the client would
        ConsumerTypeDTO type = new ConsumerTypeDTO()
            .label(standardSystemType.getLabel());

        assertThat(type.getId()).isNull();
        ConsumerDTO nulltypeid = createConsumerDTO(CONSUMER_NAME, USER_NAME, null, type);
        submitted = consumerResource.createConsumer(
            nulltypeid,
            null, null, null, true);
        assertThat(submitted).isNotNull();
        assertThat(submitted.getUuid()).isNotNull();
        assertThat(submitted.getType().getId()).isNotNull();
    }

    @Test
    void unbindBySerialWithExistingCertificateShouldPass() throws Exception {
        ConsumerPrincipal principal = new ConsumerPrincipal(consumer, owner);
        ResteasyContext.pushContext(Principal.class, principal);
        MockHttpRequest mockReq = MockHttpRequest.create("GET", "http://localhost/candlepin/fake")
            .header("accept", "application/json");
        ResteasyContext.pushContext(HttpRequest.class, mockReq);
        ResteasyContext.pushContext(HttpServletResponse.class, mock(HttpServletResponse.class));

        consumerResource.bind(consumer.getUuid(), pool.getId(),
            null, 1, null, null, false, null, null);

        Response response = this.consumerResource.exportCertificates(consumer.getUuid(), null);
        assertThat(response)
            .isNotNull()
            .extracting(Response::getEntity)
            .isInstanceOf(Stream.class);

        List<CertificateDTO> certificates = ((Stream<CertificateDTO>) response.getEntity()).toList();
        assertThat(certificates).hasSize(1);

        this.consumerResource.unbindBySerial(consumer.getUuid(),
            Long.valueOf(certificates.get(0).getSerial().getId()));
        assertThat(consumerResource.listEntitlements(
            consumer.getUuid(), null, true, new ArrayList<>(), null, null, null, null)).hasSize(0);
    }

    @Test
    void cannotGetAnotherConsumersCerts() {
        ConsumerPrincipal principal = new ConsumerPrincipal(consumer, owner);
        ResteasyContext.pushContext(Principal.class, principal);
        consumerResource.bind(consumer.getUuid(), pool.getId(),
            null, 1, null, null, false, null, null);
        consumerResource.bind(consumer.getUuid(), pool.getId(),
            null, 1, null, null, false, null, null);
        consumerResource.bind(consumer.getUuid(), pool.getId(),
            null, 1, null, null, false, null, null);

        Consumer evilConsumer = TestUtil.createConsumer(standardSystemType, owner);
        consumerCurator.create(evilConsumer);
        setupPrincipal(new ConsumerPrincipal(evilConsumer, owner));

        securityInterceptor.enable();

        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> consumerResource.exportCertificates(consumer.getUuid(), null));
    }

    @Test
    void canGetOwnedConsumersCerts() throws Exception {
        ConsumerPrincipal principal = new ConsumerPrincipal(consumer, owner);
        ResteasyContext.pushContext(Principal.class, principal);
        MockHttpRequest mockReq = MockHttpRequest.create("GET", "http://localhost/candlepin/fake")
            .header("accept", "application/json");
        ResteasyContext.pushContext(HttpRequest.class, mockReq);
        ResteasyContext.pushContext(HttpServletResponse.class, mock(HttpServletResponse.class));

        consumerResource.bind(consumer.getUuid(), pool.getId(),
            null, 1, null, null, false, null, null);
        consumerResource.bind(consumer.getUuid(), pool.getId(),
            null, 1, null, null, false, null, null);
        consumerResource.bind(consumer.getUuid(), pool.getId(),
            null, 1, null, null, false, null, null);
        setupPrincipal(new ConsumerPrincipal(consumer, owner));

        Response response = this.consumerResource.exportCertificates(consumer.getUuid(), null);
        assertThat(response)
            .isNotNull()
            .extracting(Response::getEntity)
            .isInstanceOf(Stream.class);

        List<CertificateDTO> certificates = ((Stream<CertificateDTO>) response.getEntity()).toList();
        assertThat(certificates).hasSize(3);
    }

    @Test
    void canNotDeleteConsumerOtherThanSelf() {
        Consumer evilConsumer = TestUtil.createConsumer(standardSystemType, owner);
        consumerCurator.create(evilConsumer);
        Principal p = setupPrincipal(new ConsumerPrincipal(evilConsumer, owner));

        securityInterceptor.enable();
        when(this.principalProvider.get()).thenReturn(p);
        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> consumerResource.deleteConsumer(consumer.getUuid()));
    }

    @Test
    void consumerCanDeleteSelf() throws Exception {
        Consumer toSubmit = new Consumer()
            .setName(CONSUMER_NAME)
            .setUsername(USER_NAME)
            .setOwner(owner)
            .setType(standardSystemType)
            .setFact(METADATA_NAME, METADATA_VALUE);

        Consumer c = consumerCurator.create(toSubmit);

        IdentityCertificate idCert = idCertGenerator.generate(c);
        c.setIdCert(idCert);
        setupPrincipal(new ConsumerPrincipal(c, owner));
        consumerResource.deleteConsumer(c.getUuid());
    }

    @Test
    void getConsumersCerts() throws Exception {
        ConsumerPrincipal principal = new ConsumerPrincipal(consumer, owner);
        ResteasyContext.pushContext(Principal.class, principal);
        MockHttpRequest mockReq = MockHttpRequest.create("GET", "http://localhost/candlepin/fake")
            .header("accept", "application/json");
        ResteasyContext.pushContext(HttpRequest.class, mockReq);
        ResteasyContext.pushContext(HttpServletResponse.class, mock(HttpServletResponse.class));

        setupAdminPrincipal("admin");
        securityInterceptor.enable();

        Response response = this.consumerResource.exportCertificates(consumer.getUuid(), null);
        assertThat(response)
            .isNotNull()
            .extracting(Response::getEntity)
            .isInstanceOf(Stream.class);

        List<CertificateDTO> certificates = ((Stream<CertificateDTO>) response.getEntity()).toList();
        assertThat(certificates).hasSize(0);
    }

    @Test
    void cannotGetAnotherOwnersConsumersCerts() {
        Consumer evilConsumer = TestUtil.createConsumer(standardSystemType, owner);
        consumerCurator.create(evilConsumer);

        Owner evilOwner = this.createOwner("another-owner");

        setupPrincipal(evilOwner, Access.ALL);
        securityInterceptor.enable();

        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> consumerResource.exportCertificates(consumer.getUuid(), null));
    }

    @Test
    void consumerCannotListAllConsumers() {
        setupPrincipal(new ConsumerPrincipal(consumer, owner));
        securityInterceptor.enable();

        assertThatExceptionOfType(ForbiddenException.class).isThrownBy(() -> consumerResource.searchConsumers(null, null, null,
            new ArrayList<>(), null, null, null, null, null, null, null, null, null));
    }

    @Test
    void consumerShouldSeeOwnEntitlements() {
        consumerResource.bind(consumer.getUuid(), pool.getId(),
            null, 1, null, null, false, null, null);
        consumerResource.bind(consumer.getUuid(), pool.getId(),
            null, 1, null, null, false, null, null);
        consumerResource.bind(consumer.getUuid(), pool.getId(),
            null, 1, null, null, false, null, null);

        setupPrincipal(new ConsumerPrincipal(consumer, owner));
        securityInterceptor.enable();

        assertThat(consumerResource.listEntitlements(
            consumer.getUuid(), null, true, new ArrayList<>(), null, null, null, null)).hasSize(3);
    }

    @Test
    void consumerShouldNotSeeAnotherConsumersEntitlements() {
        Consumer evilConsumer = TestUtil.createConsumer(standardSystemType, owner);
        consumerCurator.create(evilConsumer);

        consumerResource.bind(consumer.getUuid(), pool.getId(),
            null, 1, null, null, false, null, null);
        consumerResource.bind(consumer.getUuid(), pool.getId(),
            null, 1, null, null, false, null, null);
        consumerResource.bind(evilConsumer.getUuid(), pool.getId(),
            null, 1, null, null, false, null, null);

        setupPrincipal(new ConsumerPrincipal(evilConsumer, owner));
        securityInterceptor.enable();

        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> consumerResource.listEntitlements(consumer.getUuid(),
            null, true, new ArrayList<>(), null, null, null, null));
    }

    @Test
    void ownerShouldNotSeeOtherOwnerEntitlements() {
        consumerResource.bind(consumer.getUuid(), pool.getId(),
            null, 1, null, null, false, null, null);
        consumerResource.bind(consumer.getUuid(), pool.getId(),
            null, 1, null, null, false, null, null);
        consumerResource.bind(consumer.getUuid(), pool.getId(),
            null, 1, null, null, false, null, null);

        Owner evilOwner = this.createOwner("another-owner");

        securityInterceptor.enable();
        setupPrincipal(evilOwner, Access.ALL);

        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> consumerResource.listEntitlements(consumer.getUuid(),
            null, true, new ArrayList<>(), null, null, null, null));
    }

    @Test
    void ownerShouldSeeOwnEntitlements() {
        consumerResource.bind(consumer.getUuid(), pool.getId(),
            null, 1, null, null, false, null, null);
        consumerResource.bind(consumer.getUuid(), pool.getId(),
            null, 1, null, null, false, null, null);
        consumerResource.bind(consumer.getUuid(), pool.getId(),
            null, 1, null, null, false, null, null);
        securityInterceptor.enable();

        assertThat(consumerResource.listEntitlements(
            consumer.getUuid(), null, true, new ArrayList<>(), null, null, null, null)).hasSize(3);
    }

    @Test
    void personalNameOverride() {
        ConsumerDTO personal = createConsumerDTO(personTypeDTO, ownerDTO);

        personal = consumerResource.createConsumer(personal, null, null, null, true);

        // Not sure if this should be hard-coded to default
        assertThat(personal.getName()).isEqualTo(USER_NAME);
    }

    @Test
    void userWithEmail() {
        String username = "(foo)@{baz}.[com]&?";
        User u = userCurator.create(new User(username, "dontcare"));
        ownerAdminRole.addUser(u);
        roleCurator.merge(ownerAdminRole);

        Principal emailuser = TestUtil.createPrincipal(username, owner, Access.ALL);
        setupPrincipal(emailuser);

        ConsumerDTO personal = createConsumerDTO(personTypeDTO, ownerDTO);
        personal.setName(emailuser.getUsername());

        personal = consumerResource.createConsumer(personal, username, null, null, true);

        // Not sure if this should be hard-coded to default
        assertThat(personal.getName()).isEqualTo(username);
    }

    @Test
    void onlyOnePersonalConsumer() {
        ConsumerDTO personal = createConsumerDTO(personTypeDTO, ownerDTO);
        consumerResource.createConsumer(personal, null, null, null, true);

        personal = createConsumerDTO(personTypeDTO, ownerDTO);
        ConsumerDTO finalPersonal = personal;
        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> consumerResource.createConsumer(finalPersonal, null, null, null, true));
    }

    /**
     * Test verifies that list of certs changes after regeneration
     */
    @SuppressWarnings("unchecked")
    @Test
    void regenerateEntitlementCertificateWithValidConsumerByEntitlement() {
        ConsumerPrincipal principal = new ConsumerPrincipal(consumer, owner);
        ResteasyContext.pushContext(Principal.class, principal);
        Response rsp = consumerResource.bind(consumer.getUuid(), pool.getId(), null, 1, null,
            null, false, null, null);

        List<EntitlementDTO> resultList = (List<EntitlementDTO>) rsp.getEntity();
        EntitlementDTO ent = resultList.get(0);
        assertThat(ent.getCertificates()).hasSize(1);
        CertificateDTO entCertBefore = ent.getCertificates().iterator().next();

        consumerResource.regenerateEntitlementCertificates(this.consumer.getUuid(), ent.getId(), false,
            false);

        Entitlement entWithRefreshedCerts = entitlementCurator.get(ent.getId());
        ent = this.modelTranslator.translate(entWithRefreshedCerts, EntitlementDTO.class);
        assertThat(ent.getCertificates()).hasSize(1);
        CertificateDTO entCertAfter = ent.getCertificates().iterator().next();

        assertThat(entCertAfter).isNotEqualTo(entCertBefore);
    }

    @SuppressWarnings("unchecked")
    @Test
    void regenerateEntitlementCertificateOfAnotherConsumerWithValidConsumerByEntitlement() {
        // Create owner2/product2/pool2 and manifestConsumer in owner2.
        Owner owner2 = new Owner()
            .setKey("test-owner-2")
            .setDisplayName("test-owner-2")
            .setDefaultServiceLevel(DEFAULT_SERVICE_LEVEL);
        owner2.setContentAccessModeList(ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue())
            .setContentAccessMode(ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue());
        owner2 = this.ownerCurator.create(owner2);

        ConsumerType manifestType = consumerTypeCurator.create(
            new ConsumerType(ConsumerTypeEnum.CANDLEPIN).setManifest(true));
        Consumer manifestConsumer = TestUtil.createConsumer(manifestType, owner2);
        manifestConsumer = consumerCurator.create(manifestConsumer);

        Product product2 = TestUtil.createProduct();
        product2.setAttribute(Product.Attributes.SUPPORT_LEVEL, DEFAULT_SERVICE_LEVEL);
        product2 = productCurator.create(product2);

        Pool pool2 = createPool(owner2, product2, 10L,
            TestUtil.createDateOffset(0, 0, -1), TestUtil.createDateOffset(10, 0, 0));

        // manifestConsumer binds an entitlement from pool2
        ConsumerPrincipal principal2 = new ConsumerPrincipal(manifestConsumer, owner2);
        ResteasyContext.pushContext(Principal.class, principal2);
        setupPrincipal(principal2);
        Response rsp = consumerResource.bind(manifestConsumer.getUuid(), pool2.getId(), null, 1, null,
            null, false, null, null);

        List<EntitlementDTO> resultList = (List<EntitlementDTO>) rsp.getEntity();
        assertThat(resultList).hasSize(1);
        EntitlementDTO ent = resultList.getFirst();
        assertThat(ent.getCertificates()).hasSize(1);

        // consumer1 in a different org (owner), tries to regenerate manifestConsumer's entitlement by DB id
        ConsumerPrincipal principal1 = new ConsumerPrincipal(this.consumer, this.owner);
        ResteasyContext.pushContext(Principal.class, principal1);
        setupPrincipal(principal1);

        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> consumerResource.regenerateEntitlementCertificates(this.consumer.getUuid(), ent.getId(),
            false, false));
    }

    @Test
    void invalidProductId() {
        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> consumerResource.bind(consumer.getUuid(), "JarjarBinks",
            null, null, null, null, false, null, null));
    }

    @Test
    void contentAccessExpireRegen() throws Exception {
        ConsumerPrincipal principal = new ConsumerPrincipal(consumer, owner);
        ResteasyContext.pushContext(Principal.class, principal);
        MockHttpRequest mockReq = MockHttpRequest.create("GET", "http://localhost/candlepin/fake")
            .header("accept", "application/json");
        ResteasyContext.pushContext(HttpRequest.class, mockReq);
        ResteasyContext.pushContext(HttpServletResponse.class, mock(HttpServletResponse.class));

        owner.setContentAccessModeList(ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue());
        owner.setContentAccessMode(ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue());
        ownerCurator.merge(owner);

        consumer = TestUtil.createConsumer(standardSystemType, owner);
        consumer.setFact("system.certificate_version", "3.3");
        consumerCurator.create(consumer);

        Response response = this.consumerResource.exportCertificates(consumer.getUuid(), null);
        assertThat(response)
            .isNotNull()
            .extracting(Response::getEntity)
            .isInstanceOf(Stream.class);

        List<CertificateDTO> certificates = ((Stream<CertificateDTO>) response.getEntity()).toList();
        assertThat(certificates).hasSize(1);

        CertificateDTO original = certificates.get(0);
        CertificateSerialDTO serialDTO = original.getSerial();
        CertificateSerial serial = new CertificateSerial(serialDTO.getId(),
            Util.toDate(serialDTO.getExpiration()));
        serial.setSerial(serialDTO.getSerial());
        serial.setRevoked(serialDTO.getRevoked());

        Calendar cal = Calendar.getInstance();
        cal.setTime(serial.getExpiration());
        cal.add(Calendar.YEAR, -2);
        serial.setExpiration(cal.getTime());
        certSerialCurator.merge(serial);

        response = this.consumerResource.exportCertificates(consumer.getUuid(), null);
        assertThat(response)
            .isNotNull()
            .extracting(Response::getEntity)
            .isInstanceOf(Stream.class);

        certificates = ((Stream<CertificateDTO>) response.getEntity()).toList();
        assertThat(certificates).hasSize(1);

        assertThat(certificates.get(0))
            .isInstanceOf(CertificateDTO.class)
            .extracting(CertificateDTO::getSerial)
            .extracting(CertificateSerialDTO::getId)
            .isNotEqualTo(original.getSerial().getId());
    }

    @Test
    void cloudProfileUpdatedOnConsumerSysRoleUpdate() {
        ConsumerDTO consumer = createConsumerDTO("random-consumer", null, null, standardSystemTypeDTO);
        consumer = consumerResource.createConsumer(consumer, null, null, null, true);

        consumer.setRole("test-role");
        consumerResource.updateConsumer(consumer.getUuid(), consumer);
        Date profileModified = consumerCurator.get(consumer.getId()).getRHCloudProfileModified();

        assertThat(consumerCurator.get(consumer.getId()).getRHCloudProfileModified()).isNotNull();

        consumer.setRole("update-role");
        consumerResource.updateConsumer(consumer.getUuid(), consumer);
        Date updatedProfileModified = consumerCurator.get(consumer.getId()).getRHCloudProfileModified();

        assertThat(consumerCurator.get(consumer.getId()).getRHCloudProfileModified()).isNotNull();
        assertThat(updatedProfileModified).isNotEqualTo(profileModified);
    }

    @Test
    void cloudProfileUpdatedOnInstalledProductsUpdate() {
        ConsumerDTO consumer = createConsumerDTO("random-consumer", null, null, standardSystemTypeDTO);
        consumer = consumerResource.createConsumer(consumer, null, null, null, true);

        Date beforeUpdateTimestamp = consumerCurator.findByUuid(consumer.getUuid())
            .getRHCloudProfileModified();

        Product prod = TestUtil.createProduct("Product One");

        ConsumerInstalledProductDTO updatedInstalledProduct = new ConsumerInstalledProductDTO()
            .productId(prod.getId())
            .productName(prod.getName());

        consumer.setInstalledProducts(Set.of(updatedInstalledProduct));

        consumerResource.updateConsumer(consumer.getUuid(), consumer);

        Date afterUpdateTimestamp = consumerCurator.findByUuid(consumer.getUuid())
            .getRHCloudProfileModified();

        assertThat(afterUpdateTimestamp)
                .isNotNull()
                .isNotEqualTo(beforeUpdateTimestamp);
    }

    @Test
    void cloudProfileUpdatedOnHypervisorUpdate() {
        ConsumerDTO consumer = createConsumerDTO("random-consumer", null, null, standardSystemTypeDTO);
        consumer = consumerResource.createConsumer(consumer, null, null, null, true);

        Date beforeUpdateTimestamp = consumerCurator.findByUuid(consumer.getUuid())
            .getRHCloudProfileModified();

        HypervisorIdDTO updatedHypervisorId = new HypervisorIdDTO();
        consumer.setHypervisorId(updatedHypervisorId);
        consumerResource.updateConsumer(consumer.getUuid(), consumer);

        Date afterUpdateTimestamp = consumerCurator.findByUuid(consumer.getUuid())
            .getRHCloudProfileModified();

        assertThat(afterUpdateTimestamp)
                .isNotNull()
                .isNotEqualTo(beforeUpdateTimestamp);
    }

    @Test
    void cloudProfileUpdatedOnSpecificConsumerFactsUpdate() {
        ConsumerDTO consumer = createConsumerDTO("random-consumer", null, null, standardSystemTypeDTO);
        consumer = consumerResource.createConsumer(consumer, null, null, null, true);
        Date modifiedDateOnCreate = consumerCurator.get(consumer.getId()).getRHCloudProfileModified();

        ConsumerDTO updatedConsumerDTO = new ConsumerDTO();
        updatedConsumerDTO.putFactsItem("FACT", "FACT_VALUE");
        consumerResource.updateConsumer(consumer.getUuid(), updatedConsumerDTO);
        Date modifiedTSOnUnnecessaryFactUpdate = consumerCurator.get(consumer.getId())
            .getRHCloudProfileModified();

        assertThat(modifiedTSOnUnnecessaryFactUpdate).isEqualTo(modifiedDateOnCreate);

        updatedConsumerDTO = new ConsumerDTO();
        updatedConsumerDTO.putFactsItem(CloudProfileFacts.CPU_CORES_PER_SOCKET.getFact(), "1");
        consumerResource.updateConsumer(consumer.getUuid(), updatedConsumerDTO);
        Date modifiedTSOnNecessaryFactUpdate = consumerCurator.get(consumer.getId())
            .getRHCloudProfileModified();

        assertThat(consumerCurator.get(consumer.getId()).getRHCloudProfileModified()).isNotNull();
        assertThat(modifiedTSOnNecessaryFactUpdate).isNotEqualTo(modifiedTSOnUnnecessaryFactUpdate);
    }

    @Test
    void cloudProfileNotUpdatedOnConsumerUpdates() {
        ConsumerDTO consumer = createConsumerDTO("random-consumer", null, null, standardSystemTypeDTO);
        consumer = consumerResource.createConsumer(consumer, null, null, null, true);
        Date profileCreated = consumerCurator.get(consumer.getId()).getRHCloudProfileModified();

        // Impl note:
        // The generated DTOs blindly pass through any collections, which means we could end up with
        // an immutable collection here if we don't explicitly rebox them.
        Map<String, String> updatedFacts = new HashMap<>(consumer.getFacts());
        updatedFacts.put("lscpu.model", "78");

        consumer.setAutoheal(true);
        consumer.setSystemPurposeStatus("test-status");
        consumer.setReleaseVer(new ReleaseVerDTO().releaseVer("test-release-version"));
        consumer.setFacts(updatedFacts);

        consumerResource.updateConsumer(consumer.getUuid(), consumer);
        Date profileModified = consumerCurator.get(consumer.getId()).getRHCloudProfileModified();

        assertThat(profileModified).isEqualTo(profileCreated);
    }

    @Test
    void cloudProfileNotUpdatedOnNonCloudFactUpdates() {
        ConsumerDTO consumer = createConsumerDTO("random-consumer", null, null, standardSystemTypeDTO);
        consumer = consumerResource.createConsumer(consumer, null, null, null, true);
        Date profileCreated = consumerCurator.get(consumer.getId()).getRHCloudProfileModified();

        // Impl note:
        // The generated DTOs blindly pass through any collections, which means we could end up with
        // an immutable collection here if we don't explicitly rebox them.
        Map<String, String> updatedFacts = new HashMap<>(consumer.getFacts());
        updatedFacts.put("lscpu.model", "78");
        updatedFacts.put("test-dmi.bios.vendor", "vendorA");

        consumer.setFacts(updatedFacts);

        consumerResource.updateConsumer(consumer.getUuid(), consumer);
        Date profileModified = consumerCurator.get(consumer.getId()).getRHCloudProfileModified();

        assertThat(profileModified).isEqualTo(profileCreated);
    }

    @Test
    void createConsumerWithCloudData() {
        ConsumerDTO dto = createConsumerDTO(CONSUMER_NAME, USER_NAME, null, standardSystemTypeDTO);
        dto.putFactsItem(CloudIdentifierFacts.AWS_ACCOUNT_ID.getValue(), "account-1");
        dto.putFactsItem(CloudIdentifierFacts.AWS_INSTANCE_ID.getValue(), "instance-1");
        dto.putFactsItem(CloudIdentifierFacts.AWS_MARKETPLACE_PRODUCT_CODES.getValue(), "product-1");
        ConsumerDTO submitted = consumerResource.createConsumer(
            dto, someuser.getUsername(), owner.getKey(), null, false);

        assertThat(submitted).isNotNull();
        Consumer result = consumerCurator.get(submitted.getId());
        assertThat(result).isNotNull();
        assertThat(result.getConsumerCloudData()).isNotNull();
    }

    @Test
    void createConsumerWithCloudDataWithoutFacts() {
        ConsumerDTO dto = createConsumerDTO(CONSUMER_NAME, USER_NAME, null, standardSystemTypeDTO);
        ConsumerDTO submitted = consumerResource.createConsumer(
            dto, someuser.getUsername(), owner.getKey(), null, false);

        assertThat(submitted).isNotNull();
        Consumer result = consumerCurator.get(submitted.getId());
        assertThat(result.getConsumerCloudData()).isNull();
    }

    @Test
    void createConsumerWithCloudDataJustOneFactSpecifiedAccount() {
        ConsumerDTO dto = createConsumerDTO(CONSUMER_NAME, USER_NAME, null, standardSystemTypeDTO);
        dto.putFactsItem(CloudIdentifierFacts.AWS_ACCOUNT_ID.getValue(), "account-1");
        ConsumerDTO submitted = consumerResource.createConsumer(
            dto, someuser.getUsername(), owner.getKey(), null, false);

        assertThat(submitted).isNotNull();
        Consumer result = consumerCurator.get(submitted.getId());
        assertThat(result).isNotNull();
        assertThat(result.getConsumerCloudData()).isNotNull();
    }

    @Test
    void createConsumerWithCloudDataJustOneFactSpecifiedInstance() {
        ConsumerDTO dto = createConsumerDTO(CONSUMER_NAME, USER_NAME, null, standardSystemTypeDTO);
        dto.putFactsItem(CloudIdentifierFacts.AWS_INSTANCE_ID.getValue(), "instance-1");
        ConsumerDTO submitted = consumerResource.createConsumer(
            dto, someuser.getUsername(), owner.getKey(), null, false);

        assertThat(submitted).isNotNull();
        Consumer result = consumerCurator.get(submitted.getId());
        assertThat(result).isNotNull();
        assertThat(result.getConsumerCloudData()).isNotNull();
    }

    @Test
    void createConsumerWithCloudDataJustOneFactSpecifiedOffering() {
        ConsumerDTO dto = createConsumerDTO(CONSUMER_NAME, USER_NAME, null, standardSystemTypeDTO);
        dto.putFactsItem(CloudIdentifierFacts.AWS_MARKETPLACE_PRODUCT_CODES.getValue(), "product-1");
        ConsumerDTO submitted = consumerResource.createConsumer(
            dto, someuser.getUsername(), owner.getKey(), null, false);

        assertThat(submitted).isNotNull();
        Consumer result = consumerCurator.get(submitted.getId());
        assertThat(result).isNotNull();
        assertThat(result.getConsumerCloudData()).isNotNull();
    }

    @Test
    void createConsumerWithCloudDataFailDueToMultipleFacts() {
        ConsumerDTO dto = createConsumerDTO(CONSUMER_NAME, USER_NAME, null, standardSystemTypeDTO);
        dto.putFactsItem(CloudIdentifierFacts.AZURE_INSTANCE_ID.getValue(), "instance-1");
        dto.putFactsItem(CloudIdentifierFacts.AWS_ACCOUNT_ID.getValue(), "account-1");

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() ->
            consumerResource.createConsumer(dto, someuser.getUsername(), owner.getKey(), null, false));
    }

    @Test
    void createConsumerWithoutCryptoCapabilities() {
        ConsumerDTO input = createConsumerDTO(CONSUMER_NAME, USER_NAME, null, standardSystemTypeDTO)
            .cryptographicCapabilities(null);

        ConsumerDTO output = this.consumerResource.createConsumer(input, USER_NAME, this.owner.getKey(), null,
            false);

        assertThat(output)
            .isNotNull()
            .returns(null, ConsumerDTO::getCryptographicCapabilities);
    }

    @Test
    void createConsumerWithCryptoCapabilities() {
        CryptographicCapabilitiesDTO cryptoCapabilities = new CryptographicCapabilitiesDTO()
            .keyAlgorithms(List.of("1.2", "2.3", "3.4"))
            .signatureAlgorithms(List.of("5.6", "6.7", "7.8"));

        ConsumerDTO input = createConsumerDTO(CONSUMER_NAME, USER_NAME, null, standardSystemTypeDTO)
            .cryptographicCapabilities(cryptoCapabilities);

        ConsumerDTO output = this.consumerResource.createConsumer(input, USER_NAME, this.owner.getKey(), null,
            false);

        assertThat(output)
            .isNotNull()
            .doesNotReturn(null, ConsumerDTO::getCryptographicCapabilities);

        Consumer consumer = this.consumerCurator.get(output.getId());

        assertThat(consumer.getSupportedKeyAlgorithmOids()).hasSameElementsAs(cryptoCapabilities.getKeyAlgorithms());

        assertThat(consumer.getSupportedSignatureAlgorithmOids()).hasSameElementsAs(cryptoCapabilities.getSignatureAlgorithms());
    }

    @Test
    void createConsumerWithPartialCryptoCapabilitiesKeyAlgorithms() {
        CryptographicCapabilitiesDTO cryptoCapabilities = new CryptographicCapabilitiesDTO()
            .keyAlgorithms(List.of("1.2", "2.3", "3.4"))
            .signatureAlgorithms(null);

        ConsumerDTO input = createConsumerDTO(CONSUMER_NAME, USER_NAME, null, standardSystemTypeDTO)
            .cryptographicCapabilities(cryptoCapabilities);

        ConsumerDTO output = this.consumerResource.createConsumer(input, USER_NAME, this.owner.getKey(), null,
            false);

        assertThat(output)
            .isNotNull()
            .doesNotReturn(null, ConsumerDTO::getCryptographicCapabilities);

        Consumer consumer = this.consumerCurator.get(output.getId());

        assertThat(consumer.getSupportedKeyAlgorithmOids()).hasSameElementsAs(cryptoCapabilities.getKeyAlgorithms());

        assertThat(consumer.getSupportedSignatureAlgorithmOids())
            .isNull();
    }

    @Test
    void createConsumerWithPartialCryptoCapabilitiesSignatureAlgorithms() {
        CryptographicCapabilitiesDTO cryptoCapabilities = new CryptographicCapabilitiesDTO()
            .keyAlgorithms(null)
            .signatureAlgorithms(List.of("5.6", "6.7", "7.8"));

        ConsumerDTO input = createConsumerDTO(CONSUMER_NAME, USER_NAME, null, standardSystemTypeDTO)
            .cryptographicCapabilities(cryptoCapabilities);

        ConsumerDTO output = this.consumerResource.createConsumer(input, USER_NAME, this.owner.getKey(), null,
            false);

        assertThat(output)
            .isNotNull()
            .doesNotReturn(null, ConsumerDTO::getCryptographicCapabilities);

        Consumer consumer = this.consumerCurator.get(output.getId());

        assertThat(consumer.getSupportedKeyAlgorithmOids())
            .isNull();

        assertThat(consumer.getSupportedSignatureAlgorithmOids()).hasSameElementsAs(cryptoCapabilities.getSignatureAlgorithms());
    }

    @ParameterizedTest(name = "{displayName} {index}")
    @MethodSource("largeAlgorithmOidsSource")
    void createConsumerWithExcessivelyLargeKeyAlgorithmsThrowsException(List<String> oids) {
        CryptographicCapabilitiesDTO cryptoCapabilities = new CryptographicCapabilitiesDTO()
            .keyAlgorithms(oids)
            .signatureAlgorithms(null);

        ConsumerDTO input = createConsumerDTO(CONSUMER_NAME, USER_NAME, null, standardSystemTypeDTO)
            .cryptographicCapabilities(cryptoCapabilities);

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> this.consumerResource.createConsumer(input, USER_NAME, this.owner.getKey(), null, false));
    }

    @ParameterizedTest(name = "{displayName} {index}")
    @MethodSource("largeAlgorithmOidsSource")
    void createConsumerWithExcessivelyLargeSignatureAlgorithmsThrowsException(List<String> oids) {
        CryptographicCapabilitiesDTO cryptoCapabilities = new CryptographicCapabilitiesDTO()
            .keyAlgorithms(null)
            .signatureAlgorithms(oids);

        ConsumerDTO input = createConsumerDTO(CONSUMER_NAME, USER_NAME, null, standardSystemTypeDTO)
            .cryptographicCapabilities(cryptoCapabilities);

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> this.consumerResource.createConsumer(input, USER_NAME, this.owner.getKey(), null, false));
    }

    @Test
    void createConsumerWithUnmappableCryptoCapabilitiesPreventsIdentityCertificateGeneration() {
        CryptographicCapabilitiesDTO cryptoCapabilities = new CryptographicCapabilitiesDTO()
            .keyAlgorithms(List.of("1", "2", "3"))
            .signatureAlgorithms(List.of("4", "5", "6"));

        ConsumerDTO input = createConsumerDTO(CONSUMER_NAME, USER_NAME, null, standardSystemTypeDTO)
            .cryptographicCapabilities(cryptoCapabilities);

        assertThatExceptionOfType(ConflictException.class).isThrownBy(() -> this.consumerResource.createConsumer(input, USER_NAME, this.owner.getKey(), null, true));
    }

    @ParameterizedTest
    @MethodSource("supportedSignatureAlgorithmsSource")
    void createConsumerWithCryptoCapsSigAlgosGeneratesCorrectIDCertificate(String algorithm)
        throws Exception {

        OidUtil oidUtil = CryptoUtil.getOidUtil();

        String algorithmOid = oidUtil.getSignatureAlgorithmOid(algorithm)
            .orElseThrow(() -> new RuntimeException("Unable to convert algorithm name to an OID"));

        CryptographicCapabilitiesDTO cryptoCapabilities = new CryptographicCapabilitiesDTO()
            .keyAlgorithms(null)
            .signatureAlgorithms(List.of(algorithmOid));

        ConsumerDTO input = createConsumerDTO(CONSUMER_NAME, USER_NAME, null, standardSystemTypeDTO)
            .cryptographicCapabilities(cryptoCapabilities);

        ConsumerDTO output = this.consumerResource.createConsumer(input, USER_NAME, this.owner.getKey(), null,
            true);

        assertThat(output)
            .isNotNull()
            .doesNotReturn(null, ConsumerDTO::getIdCert);

        X509Certificate certificate = CryptoUtil.extractCertificateFromContainer(output.getIdCert());
        assertThat(certificate.getSigAlgOID()).isEqualTo(algorithmOid);
    }

    @ParameterizedTest
    @MethodSource("supportedKeyAlgorithmsSource")
    void createConsumerWithCryptoCapsKeyAlgosGeneratesCorrectIDCertificate(String algorithm)
        throws Exception {

        OidUtil oidUtil = CryptoUtil.getOidUtil();

        String algorithmOid = oidUtil.getKeyAlgorithmOid(algorithm)
            .orElseThrow(() -> new RuntimeException("Unable to convert algorithm name to an OID"));

        CryptographicCapabilitiesDTO cryptoCapabilities = new CryptographicCapabilitiesDTO()
            .keyAlgorithms(List.of(algorithmOid))
            .signatureAlgorithms(null);

        ConsumerDTO input = createConsumerDTO(CONSUMER_NAME, USER_NAME, null, standardSystemTypeDTO)
            .cryptographicCapabilities(cryptoCapabilities);

        ConsumerDTO output = this.consumerResource.createConsumer(input, USER_NAME, this.owner.getKey(), null,
            true);

        assertThat(output)
            .isNotNull()
            .doesNotReturn(null, ConsumerDTO::getIdCert);

        PrivateKey pkey = CryptoUtil.extractPrivateKeyFromContainer(output.getIdCert());
        String receivedAlgorithmOid = oidUtil.getKeyAlgorithmOid(pkey.getAlgorithm())
            .orElseThrow(() -> new RuntimeException("Unable to convert received algorithm name to an OID"));

        assertThat(receivedAlgorithmOid).isEqualTo(algorithmOid);
    }

    @Test
    void updateConsumerWithoutCryptoCapabilities() {
        Consumer consumer = this.createConsumer(this.owner);

        ConsumerDTO input = new ConsumerDTO()
            .cryptographicCapabilities(null);

        this.consumerResource.updateConsumer(consumer.getUuid(), input);

        // Impl note: This is likely to return the exact same instance as our consumer; but this will isolate
        // us from any changes in backend. But, this does mean that we can't directly compare values on this
        // result object to those on consumer: they're likely to be the same.
        Consumer result = this.consumerCurator.get(consumer.getId());

        assertThat(result)
            .isNotNull()
            .returns(null, Consumer::getSupportedKeyAlgorithmOids)
            .returns(null, Consumer::getSupportedSignatureAlgorithmOids);
    }

    @Test
    void updateConsumerWithCryptoCapabilities() {
        Consumer consumer = this.createConsumer(this.owner);

        CryptographicCapabilitiesDTO cryptoCapabilities = new CryptographicCapabilitiesDTO()
            .keyAlgorithms(List.of("1.2", "2.3", "3.4"))
            .signatureAlgorithms(List.of("5.6", "6.7", "7.8"));

        ConsumerDTO input = new ConsumerDTO()
            .cryptographicCapabilities(cryptoCapabilities);

        this.consumerResource.updateConsumer(consumer.getUuid(), input);
        Consumer result = this.consumerCurator.get(consumer.getId());

        assertThat(result.getSupportedKeyAlgorithmOids()).hasSameElementsAs(cryptoCapabilities.getKeyAlgorithms());

        assertThat(result.getSupportedSignatureAlgorithmOids()).hasSameElementsAs(cryptoCapabilities.getSignatureAlgorithms());
    }

    @Test
    void updateConsumerWithPartialCryptoCapabilitiesKeyAlgorithms() {
        Consumer consumer = this.createConsumer(this.owner);

        CryptographicCapabilitiesDTO cryptoCapabilities = new CryptographicCapabilitiesDTO()
            .keyAlgorithms(List.of("1.2", "2.3", "3.4"))
            .signatureAlgorithms(null);

        ConsumerDTO input = new ConsumerDTO()
            .cryptographicCapabilities(cryptoCapabilities);

        this.consumerResource.updateConsumer(consumer.getUuid(), input);
        Consumer result = this.consumerCurator.get(consumer.getId());

        assertThat(result.getSupportedKeyAlgorithmOids()).hasSameElementsAs(cryptoCapabilities.getKeyAlgorithms());

        assertThat(result.getSupportedSignatureAlgorithmOids())
            .isNull();
    }

    @Test
    void updateConsumerWithPartialCryptoCapabilitiesSignatureAlgorithms() {
        Consumer consumer = this.createConsumer(this.owner);

        CryptographicCapabilitiesDTO cryptoCapabilities = new CryptographicCapabilitiesDTO()
            .keyAlgorithms(null)
            .signatureAlgorithms(List.of("5.6", "6.7", "7.8"));

        ConsumerDTO input = new ConsumerDTO()
            .cryptographicCapabilities(cryptoCapabilities);

        this.consumerResource.updateConsumer(consumer.getUuid(), input);
        Consumer result = this.consumerCurator.get(consumer.getId());

        assertThat(result.getSupportedKeyAlgorithmOids())
            .isNull();

        assertThat(result.getSupportedSignatureAlgorithmOids()).hasSameElementsAs(cryptoCapabilities.getSignatureAlgorithms());
    }

    @Test
    void updateConsumerCanClearExistingCryptoCapabilities() {
        Consumer consumer = this.createConsumer(this.owner)
            .setSupportedKeyAlgorithmOids(List.of("1.2", "2.3", "3.4"))
            .setSupportedSignatureAlgorithmOids(List.of("5.6", "6.7", "7.8"));

        CryptographicCapabilitiesDTO cryptoCapabilities = new CryptographicCapabilitiesDTO()
            .keyAlgorithms(List.of())
            .signatureAlgorithms(List.of());

        ConsumerDTO input = new ConsumerDTO()
            .cryptographicCapabilities(cryptoCapabilities);

        this.consumerResource.updateConsumer(consumer.getUuid(), input);
        Consumer result = this.consumerCurator.get(consumer.getId());

        assertThat(result.getSupportedKeyAlgorithmOids())
            .isNull();

        assertThat(result.getSupportedSignatureAlgorithmOids())
            .isNull();
    }

    @Test
    void updateConsumerCanClearExistingKeyAlgorithms() {
        Consumer consumer = this.createConsumer(this.owner)
            .setSupportedKeyAlgorithmOids(List.of("1.2", "2.3", "3.4"));

        CryptographicCapabilitiesDTO cryptoCapabilities = new CryptographicCapabilitiesDTO()
            .keyAlgorithms(List.of())
            .signatureAlgorithms(null);

        ConsumerDTO input = new ConsumerDTO()
            .cryptographicCapabilities(cryptoCapabilities);

        this.consumerResource.updateConsumer(consumer.getUuid(), input);
        Consumer result = this.consumerCurator.get(consumer.getId());

        assertThat(result.getSupportedKeyAlgorithmOids())
            .isNull();

        assertThat(result.getSupportedSignatureAlgorithmOids())
            .isNull();
    }

    @Test
    void updateConsumerCanClearExistingSignatureAlgorithms() {
        Consumer consumer = this.createConsumer(this.owner)
            .setSupportedSignatureAlgorithmOids(List.of("5.6", "6.7", "7.8"));

        CryptographicCapabilitiesDTO cryptoCapabilities = new CryptographicCapabilitiesDTO()
            .keyAlgorithms(null)
            .signatureAlgorithms(List.of());

        ConsumerDTO input = new ConsumerDTO()
            .cryptographicCapabilities(cryptoCapabilities);

        this.consumerResource.updateConsumer(consumer.getUuid(), input);
        Consumer result = this.consumerCurator.get(consumer.getId());

        assertThat(result.getSupportedKeyAlgorithmOids())
            .isNull();

        assertThat(result.getSupportedSignatureAlgorithmOids())
            .isNull();
    }

    @ParameterizedTest(name = "{displayName} {index}")
    @MethodSource("largeAlgorithmOidsSource")
    void updateConsumerWithExcessivelyLargeKeyAlgorithmsThrowsException(List<String> oids) {
        Consumer consumer = this.createConsumer(this.owner);

        CryptographicCapabilitiesDTO cryptoCapabilities = new CryptographicCapabilitiesDTO()
            .keyAlgorithms(oids)
            .signatureAlgorithms(null);

        ConsumerDTO input = new ConsumerDTO()
            .cryptographicCapabilities(cryptoCapabilities);

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> this.consumerResource.updateConsumer(consumer.getUuid(), input));
    }

    @ParameterizedTest(name = "{displayName} {index}")
    @MethodSource("largeAlgorithmOidsSource")
    void updateConsumerWithExcessivelyLargeSignatureAlgorithmsThrowsException(List<String> oids) {
        Consumer consumer = this.createConsumer(this.owner);

        CryptographicCapabilitiesDTO cryptoCapabilities = new CryptographicCapabilitiesDTO()
            .keyAlgorithms(null)
            .signatureAlgorithms(oids);

        ConsumerDTO input = new ConsumerDTO()
            .cryptographicCapabilities(cryptoCapabilities);

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> this.consumerResource.updateConsumer(consumer.getUuid(), input));
    }

}
