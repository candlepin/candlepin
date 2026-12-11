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
import static org.candlepin.model.SourceSubscription.DERIVED_POOL_SUB_KEY;
import static org.candlepin.model.SourceSubscription.PRIMARY_POOL_SUB_KEY;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.candlepin.async.JobConfig;
import org.candlepin.async.JobManager;
import org.candlepin.async.tasks.ImportJob;
import org.candlepin.audit.Event;
import org.candlepin.audit.EventFactory;
import org.candlepin.audit.EventSink;
import org.candlepin.auth.Access;
import org.candlepin.auth.ConsumerPrincipal;
import org.candlepin.auth.Principal;
import org.candlepin.auth.permissions.PermissionFactory.PermissionType;
import org.candlepin.config.ConfigProperties;
import org.candlepin.config.TestConfig;
import org.candlepin.controller.ConsumerManager;
import org.candlepin.controller.ContentAccessManager;
import org.candlepin.controller.ContentAccessMode;
import org.candlepin.controller.ManifestManager;
import org.candlepin.controller.OwnerContentAccess;
import org.candlepin.controller.OwnerManager;
import org.candlepin.controller.PoolManager;
import org.candlepin.controller.PoolService;
import org.candlepin.dto.api.server.v1.ActivationKeyDTO;
import org.candlepin.dto.api.server.v1.ActivationKeyPoolDTO;
import org.candlepin.dto.api.server.v1.ActivationKeyProductDTO;
import org.candlepin.dto.api.server.v1.AsyncJobStatusDTO;
import org.candlepin.dto.api.server.v1.AttributeDTO;
import org.candlepin.dto.api.server.v1.ConsumerDTOArrayElement;
import org.candlepin.dto.api.server.v1.ContentAccessDTO;
import org.candlepin.dto.api.server.v1.ContentDTO;
import org.candlepin.dto.api.server.v1.ContentOverrideDTO;
import org.candlepin.dto.api.server.v1.EntitlementDTO;
import org.candlepin.dto.api.server.v1.HypervisorIdDTO;
import org.candlepin.dto.api.server.v1.NestedOwnerDTO;
import org.candlepin.dto.api.server.v1.OwnerDTO;
import org.candlepin.dto.api.server.v1.PoolDTO;
import org.candlepin.dto.api.server.v1.ProductContentDTO;
import org.candlepin.dto.api.server.v1.ProductDTO;
import org.candlepin.dto.api.server.v1.ReleaseVerDTO;
import org.candlepin.dto.api.server.v1.SetConsumerEnvironmentsDTO;
import org.candlepin.dto.api.server.v1.SystemPurposeAttributesDTO;
import org.candlepin.dto.api.server.v1.UpstreamConsumerDTOArrayElement;
import org.candlepin.exceptions.BadRequestException;
import org.candlepin.exceptions.ConflictException;
import org.candlepin.exceptions.ForbiddenException;
import org.candlepin.exceptions.NotFoundException;
import org.candlepin.guice.PrincipalProvider;
import org.candlepin.model.AsyncJobStatus;
import org.candlepin.model.Consumer;
import org.candlepin.model.ConsumerCurator;
import org.candlepin.model.ConsumerCurator.ConsumerQueryArguments;
import org.candlepin.model.ConsumerType;
import org.candlepin.model.ConsumerTypeCurator;
import org.candlepin.model.Entitlement;
import org.candlepin.model.EntitlementCurator;
import org.candlepin.model.EnvironmentCurator;
import org.candlepin.model.ExporterMetadataCurator;
import org.candlepin.model.HypervisorId;
import org.candlepin.model.ImportRecordCurator;
import org.candlepin.model.Owner;
import org.candlepin.model.OwnerCurator;
import org.candlepin.model.OwnerCurator.OwnerQueryArguments;
import org.candlepin.model.OwnerInfoCurator;
import org.candlepin.model.PermissionBlueprint;
import org.candlepin.model.Pool;
import org.candlepin.model.PoolCurator;
import org.candlepin.model.Product;
import org.candlepin.model.ProductCurator;
import org.candlepin.model.Role;
import org.candlepin.model.SystemPurposeAttributeType;
import org.candlepin.model.UeberCertificate;
import org.candlepin.model.UeberCertificateCurator;
import org.candlepin.model.UpstreamConsumer;
import org.candlepin.model.activationkeys.ActivationKey;
import org.candlepin.model.activationkeys.ActivationKeyCurator;
import org.candlepin.model.exceptions.OwnerNotFoundException;
import org.candlepin.paging.Page;
import org.candlepin.paging.PageRequest;
import org.candlepin.paging.PageRequest.Order;
import org.candlepin.paging.PagingUtilFactory;
import org.candlepin.pki.CryptoManager;
import org.candlepin.pki.OidUtil;
import org.candlepin.pki.Scheme;
import org.candlepin.pki.certs.UeberCertificateGenerator;
import org.candlepin.resource.util.CalculatedAttributesUtil;
import org.candlepin.resource.util.ConsumerTypeValidator;
import org.candlepin.resource.validation.DTOValidator;
import org.candlepin.service.OwnerServiceAdapter;
import org.candlepin.service.impl.DefaultOwnerServiceAdapter;
import org.candlepin.sync.ConflictOverrides;
import org.candlepin.test.CryptoUtil;
import org.candlepin.test.DatabaseTestFixture;
import org.candlepin.test.TestUtil;
import org.candlepin.util.ContentOverrideValidator;
import org.candlepin.util.NonNullLinkedHashSet;
import org.candlepin.util.ServiceLevelValidator;
import org.candlepin.util.Util;
import org.hibernate.exception.ConstraintViolationException;
import org.jboss.resteasy.core.ResteasyContext;
import org.jboss.resteasy.plugins.providers.multipart.InputPart;
import org.jboss.resteasy.plugins.providers.multipart.MultipartInput;
import org.jboss.resteasy.specimpl.MultivaluedMapImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.mockito.invocation.InvocationOnMock;
import org.mockito.stubbing.Answer;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import jakarta.persistence.PersistenceException;
import jakarta.ws.rs.core.GenericType;
import jakarta.ws.rs.core.MultivaluedMap;


class OwnerResourceTest extends DatabaseTestFixture {
    private static final String OWNER_NAME = "Jar Jar Binks";
    private PoolManager poolManager;
    private OwnerResource ownerResource;
    private CalculatedAttributesUtil calculatedAttributesUtil;
    private ContentOverrideValidator contentOverrideValidator;
    private UeberCertificateGenerator ueberCertGenerator;
    private DTOValidator dtoValidator;
    private ContentAccessManager contentAccessManager;
    private PoolService poolService;
    private PagingUtilFactory pagingUtilFactory;

    // Mocks used to build the owner resource
    private ActivationKeyCurator mockActivationKeyCurator;
    private ConsumerCurator mockConsumerCurator;
    private ConsumerManager mockConsumerManager;
    private ConsumerTypeCurator mockConsumerTypeCurator;
    private EntitlementCurator mockEntitlementCurator;
    private EnvironmentCurator mockEnvironmentCurator;
    private ExporterMetadataCurator mockExportCurator;
    private ImportRecordCurator mockImportRecordCurator;
    private OwnerCurator mockOwnerCurator;
    private OwnerInfoCurator mockOwnerInfoCurator;
    private PoolCurator mockPoolCurator;
    private ProductCurator mockProductCurator;
    private PrincipalProvider principalProvider;
    private UeberCertificateCurator mockUeberCertCurator;
    private UeberCertificateGenerator mockUeberCertificateGenerator;

    private EventSink mockEventSink;
    private EventFactory mockEventFactory;

    private ManifestManager mockManifestManager;
    private OwnerManager ownerManager;
    private PoolManager mockPoolManager;
    private JobManager mockJobManager;

    private PoolService mockPoolService;

    private OwnerServiceAdapter ownerServiceAdapter;
    private ServiceLevelValidator serviceLevelValidator;
    private ConsumerTypeValidator consumerTypeValidator;
    private CryptoManager cryptoManager;
    private OidUtil oidUtil;

    private Owner owner;
    private Product product;

    @BeforeEach
    void setUp() {
        poolManager = this.injector.getInstance(PoolManager.class);
        poolService = this.injector.getInstance(PoolService.class);
        ownerResource = this.injector.getInstance(OwnerResource.class);
        calculatedAttributesUtil = this.injector.getInstance(CalculatedAttributesUtil.class);
        contentOverrideValidator = this.injector.getInstance(ContentOverrideValidator.class);
        ueberCertGenerator = this.injector.getInstance(UeberCertificateGenerator.class);
        dtoValidator = this.injector.getInstance(DTOValidator.class);
        contentAccessManager = this.injector.getInstance(ContentAccessManager.class);
        pagingUtilFactory = this.injector.getInstance(PagingUtilFactory.class);
        this.cryptoManager = this.injector.getInstance(CryptoManager.class);
        this.oidUtil = this.injector.getInstance(OidUtil.class);

        this.owner = this.ownerCurator.create(new Owner()
            .setKey(OWNER_NAME)
            .setDisplayName(OWNER_NAME));

        product = this.createProduct();

        // Setup mocks and other such things...
        this.mockActivationKeyCurator = mock(ActivationKeyCurator.class);
        this.mockConsumerCurator = mock(ConsumerCurator.class);
        this.mockConsumerManager = mock(ConsumerManager.class);

        this.mockConsumerTypeCurator = mock(ConsumerTypeCurator.class);
        this.mockEntitlementCurator = mock(EntitlementCurator.class);
        this.mockEnvironmentCurator = mock(EnvironmentCurator.class);
        this.mockExportCurator = mock(ExporterMetadataCurator.class);
        this.mockImportRecordCurator = mock(ImportRecordCurator.class);
        this.mockOwnerCurator = mock(OwnerCurator.class);
        this.mockOwnerInfoCurator = mock(OwnerInfoCurator.class);
        this.mockPoolCurator = mock(PoolCurator.class);
        this.mockProductCurator = mock(ProductCurator.class);
        this.mockUeberCertCurator = mock(UeberCertificateCurator.class);
        this.mockUeberCertificateGenerator = mock(UeberCertificateGenerator.class);

        this.mockEventSink = mock(EventSink.class);
        this.mockEventFactory = mock(EventFactory.class);

        this.mockManifestManager = mock(ManifestManager.class);
        this.ownerManager = mock(OwnerManager.class);
        this.mockPoolManager = mock(PoolManager.class);
        this.mockJobManager = mock(JobManager.class);
        this.principalProvider = mock(PrincipalProvider.class);
        this.pagingUtilFactory = mock(PagingUtilFactory.class);

        this.mockPoolService = mock(PoolService.class);

        this.ownerServiceAdapter = new DefaultOwnerServiceAdapter();
        this.serviceLevelValidator = new ServiceLevelValidator(this.i18n, this.mockPoolManager,
            this.mockOwnerCurator);
        this.consumerTypeValidator = new ConsumerTypeValidator(this.mockConsumerTypeCurator, this.i18n);
    }

    private OwnerResource buildOwnerResource() {
        return new OwnerResource(this.mockOwnerCurator, this.mockActivationKeyCurator,
            this.mockConsumerCurator, this.mockConsumerManager, this.i18n, this.mockEventSink,
            this.mockEventFactory, this.contentAccessManager, this.mockManifestManager, this.mockPoolManager,
            this.poolService, this.mockPoolCurator, this.ownerManager, this.mockExportCurator,
            this.mockOwnerInfoCurator, this.mockImportRecordCurator, this.mockEntitlementCurator,
            this.mockUeberCertCurator, this.mockUeberCertificateGenerator, this.mockEnvironmentCurator,
            this.calculatedAttributesUtil, this.contentOverrideValidator, this.serviceLevelValidator,
            this.ownerServiceAdapter, this.config, this.consumerTypeValidator, this.mockProductCurator,
            this.modelTranslator, this.mockJobManager, this.dtoValidator, this.principalProvider,
            this.pagingUtilFactory, this.cryptoManager, this.oidUtil);
    }

    private ProductDTO buildTestProductDTO() {
        return TestUtil.createProductDTO("test_product")
            .addAttributesItem(this.createAttribute(Product.Attributes.VERSION, "1.0"))
            .addAttributesItem(this.createAttribute(Product.Attributes.VARIANT, "server"))
            .addAttributesItem(this.createAttribute(Product.Attributes.TYPE, "SVC"))
            .addAttributesItem(this.createAttribute(Product.Attributes.ARCHITECTURE, "ALL"));
    }

    private AttributeDTO createAttribute(String name, String value) {
        return new AttributeDTO()
            .name(name)
            .value(value);
    }

    private void addContent(ProductDTO product, ContentDTO dto) {
        if (dto == null || dto.getId() == null) {
            throw new IllegalArgumentException("dto references incomplete content");
        }

        if (product.getProductContent() == null) {
            product.setProductContent(new HashSet<>());
        }

        ProductContentDTO content = new ProductContentDTO();
        content.setContent(dto);
        content.setEnabled(true);

        product.getProductContent().add(content);
    }

    @Test
    void testCreateOwner() {
        assertThat(owner).isNotNull();
        assertThat(ownerCurator.get(owner.getId())).isNotNull();
        assertThat(owner.getPools()).isEmpty();
    }

    @Test
    void simpleDeleteOwner() {
        String id = owner.getId();
        ownerResource.deleteOwner(owner.getKey(), true, true);
        owner = ownerCurator.get(id);
        assertThat(owner).isNull();
    }

    @Test
    void complexDeleteOwner() throws Exception {
        // Create some consumers:
        Consumer c1 = createConsumer(owner);
        Consumer c2 = createConsumer(owner);

        // Create a pool for this owner:
        Pool pool = TestUtil.createPool(owner, product);
        poolCurator.create(pool);

        // Give those consumers entitlements:
        Map<String, Integer> pQs = new HashMap<>();
        pQs.put(pool.getId(), 1);
        poolManager.entitleByPools(c1, pQs);
        assertThat(poolCurator.listByOwner(owner)).hasSize(1);
        assertThat(entitlementCurator.listByOwner(owner)).hasSize(1);

        // Generate an ueber certificate for the Owner. This will need to
        // be cleaned up along with the owner deletion.
        Scheme scheme = CryptoUtil.SUPPORTED_SCHEMES.values().stream().findAny().get();

        String username = this.setupAdminPrincipal("test")
            .getUsername();

        UeberCertificate cert = this.ueberCertGenerator.generate(scheme, owner, username);
        assertThat(cert).isNotNull();

        ownerResource.deleteOwner(owner.getKey(), true, true);

        assertThat(consumerCurator.findByUuid(c1.getUuid())).isNull();
        assertThat(consumerCurator.findByUuid(c2.getUuid())).isNull();
        assertThat(poolCurator.listByOwner(owner)).hasSize(0);
        assertThat(entitlementCurator.listByOwner(owner)).hasSize(0);
        assertThat(ueberCertificateCurator.findForOwner(owner)).isNull();
    }

    @Test
    void consumerRoleCannotGetOwner() {
        Consumer c = createConsumer(owner);
        Principal principal = setupPrincipal(new ConsumerPrincipal(c, owner));
        when(this.principalProvider.get()).thenReturn(principal);
        securityInterceptor.enable();

        assertThatExceptionOfType(ForbiddenException.class).isThrownBy(() -> ownerResource.getOwner(owner.getKey()));
    }

    @Test
    void consumerCanListPools() {
        ResteasyContext.popContextData(PageRequest.class);
        Consumer c = createConsumer(owner);
        Principal principal = setupPrincipal(new ConsumerPrincipal(c, owner));
        when(this.principalProvider.get()).thenReturn(principal);
        securityInterceptor.enable();

        ownerResource.listOwnerPools(owner.getKey(), null, null, null, null, false, null,
            null, new ArrayList<>(), false, false, null, null, null, null, null, null);
    }

    @Test
    void unmappedGuestConsumerCanListPoolsForFuture() {
        Consumer c = this.createConsumer(owner);
        c.setFact("virt.is_guest", "true");
        c.setFact("virt.uuid", "system_uuid");
        consumerCurator.merge(c);
        Principal principal = setupPrincipal(new ConsumerPrincipal(c, owner));

        securityInterceptor.enable();

        Date now = new Date();
        Product p = this.createProduct();
        Pool pool1 = TestUtil.createPool(owner, p);
        pool1.setAttribute(Pool.Attributes.VIRT_ONLY, "true");
        pool1.setAttribute(Pool.Attributes.DERIVED_POOL, "true");
        pool1.setAttribute(Pool.Attributes.PHYSICAL_ONLY, "false");
        pool1.setAttribute(Pool.Attributes.UNMAPPED_GUESTS_ONLY, "true");
        pool1.setStartDate(now);
        pool1.setEndDate(new Date(now.getTime() + 1000L * 60 * 60 * 24 * 365));
        Pool pool2 = TestUtil.createPool(owner, p);
        pool2.setAttribute(Pool.Attributes.VIRT_ONLY, "true");
        pool2.setAttribute(Pool.Attributes.DERIVED_POOL, "true");
        pool2.setAttribute(Pool.Attributes.PHYSICAL_ONLY, "false");
        pool2.setAttribute(Pool.Attributes.UNMAPPED_GUESTS_ONLY, "true");
        pool2.setStartDate(new Date(now.getTime() + 2 * 1000L * 60 * 60 * 24 * 365));
        pool2.setEndDate(new Date(now.getTime() + 3 * 1000L * 60 * 60 * 24 * 365));
        poolCurator.create(pool1);
        poolCurator.create(pool2);

        when(this.principalProvider.get()).thenReturn(principal);
        Stream<PoolDTO> result = ownerResource.listOwnerPools(owner.getKey(), c.getUuid(), null, null, null,
            false, Util.toDateTime(new Date()), null, new ArrayList<>(),
            false, false, null, null, null, null, null, null);

        assertThat(result).isNotNull();
        List<PoolDTO> nowList = result.collect(Collectors.toList());

        assertThat(nowList).hasSize(1);
        assert (nowList.get(0).getId().equals(pool1.getId()));

        Date activeOn = new Date(pool2.getStartDate().getTime() + 1000L * 60 * 60 * 24);
        result = ownerResource.listOwnerPools(owner.getKey(), c.getUuid(), null, null, null, false,
            Util.toDateTime(activeOn), null, new ArrayList<>(),
            false, false, null, null, null, null, null, null);

        assertThat(result).isNotNull();
        List<PoolDTO> futureList = result.collect(Collectors.toList());

        assertThat(futureList).hasSize(1);
        assert (futureList.get(0).getId().equals(pool2.getId()));
    }

    @Test
    void ownerAdminCanGetPools() {
        ResteasyContext.popContextData(PageRequest.class);
        Principal principal = setupPrincipal(owner, Access.ALL);

        Product p = this.createProduct();
        Pool pool1 = TestUtil.createPool(owner, p);
        Pool pool2 = TestUtil.createPool(owner, p);
        poolCurator.create(pool1);
        poolCurator.create(pool2);

        when(this.principalProvider.get()).thenReturn(principal);

        Stream<PoolDTO> result = ownerResource.listOwnerPools(owner.getKey(), null, null, null, null, true,
            null, null, new ArrayList<>(), false, false, null, null, null, null, null, null);

        assertThat(result).isNotNull();
        List<PoolDTO> pools = result.collect(Collectors.toList());
        assertThat(pools).hasSize(2);
    }

    @Test
    void canFilterPoolsByAttribute() {
        ResteasyContext.popContextData(PageRequest.class);
        Principal principal = setupPrincipal(owner, Access.ALL);

        Product p = this.createProduct();
        Pool pool1 = TestUtil.createPool(owner, p);
        pool1.setAttribute(Product.Attributes.VIRT_ONLY, "true");
        poolCurator.create(pool1);

        Product p2 = TestUtil.createProduct();
        p2.setAttribute(Product.Attributes.CORES, "12");
        createProduct(p2);
        Pool pool2 = TestUtil.createPool(owner, p2);
        poolCurator.create(pool2);

        List<String> params = List.of("cores:12");

        when(this.principalProvider.get()).thenReturn(principal);
        Stream<PoolDTO> result = ownerResource.listOwnerPools(owner.getKey(), null,
            null, null, null, true, null, null, params, false, false, null, null, null, null, null, null);

        assertThat(result).isNotNull();
        List<PoolDTO> pools = result.collect(Collectors.toList());

        assertThat(pools).hasSize(1);
        assertModelEqualsDTO(pool2, pools.get(0));

        params = List.of("virt_only:true");

        result = ownerResource.listOwnerPools(owner.getKey(), null, null,
            null, null, true, null, null, params, false, false, null, null, null, null, null, null);

        assertThat(result).isNotNull();
        pools = result.collect(Collectors.toList());

        assertThat(pools).hasSize(1);
        assertModelEqualsDTO(pool1, pools.get(0));
    }

    private void assertModelEqualsDTO(Pool model, PoolDTO dto) {
        assertThat(dto.getId()).isEqualTo(model.getId());
        assertThat(dto.getType()).isEqualTo(model.getType().toString());
        assertThat(dto.getProductId()).isEqualTo(model.getProductId());
        assertThat(dto.getProductName()).isEqualTo(model.getProductName());
        assertThat(dto.getQuantity()).isEqualTo(model.getQuantity());
    }

    @Test
    void ownerAdminCannotAccessAnotherOwnersPools() {
        Owner evilOwner = new Owner()
            .setKey("evilowner")
            .setDisplayName("evilowner");
        ownerCurator.create(evilOwner);
        Principal principal = setupPrincipal(evilOwner, Access.ALL);

        Product p = this.createProduct();
        Pool pool1 = TestUtil.createPool(owner, p);
        Pool pool2 = TestUtil.createPool(owner, p);
        poolCurator.create(pool1);
        poolCurator.create(pool2);

        securityInterceptor.enable();
        OwnerResource ownerResource = this.buildOwnerResource();
        when(this.principalProvider.get()).thenReturn(principal);

        // Filtering should just cause this to return no results:
        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> ownerResource.listOwnerPools(owner.getKey(), null, null, null, null, true, null,
            null, new ArrayList<>(), false, false, null, null, null, null, null, null));
    }

    @Test
    void ownerAdminCannotListAllOwners() {
        Principal principal = setupPrincipal(owner, Access.ALL);
        when(this.principalProvider.get()).thenReturn(principal);
        securityInterceptor.enable();

        assertThatExceptionOfType(ForbiddenException.class).isThrownBy(() -> ownerResource.listOwners(null, null, null, null, null));
    }

    @Test
    void listOwnersWithKeys() {
        OwnerResource resource = buildOwnerResource();
        when(mockOwnerCurator.listAll(any(OwnerQueryArguments.class))).
            thenReturn(new LinkedList<>());
        ResteasyContext.pushContext(PageRequest.class,
            new PageRequest()
                .setPage(1)
                .setPerPage(10)
                .setSortBy("created"));
        resource.listOwners("test-key", 1, 10, "asc", "created");
        verify(mockOwnerCurator, atLeastOnce()).listAll(any(OwnerQueryArguments.class));
        ResteasyContext.popContextData(PageRequest.class);
    }

    @Test
    void getOwnersOverMaxNoPaging() {
        ResteasyContext.popContextData(PageRequest.class);
        OwnerResource resource = buildOwnerResource();
        config.setProperty(ConfigProperties.PAGING_MAX_PAGE_SIZE, "7");
        when(mockOwnerCurator.getOwnerCount(any(OwnerQueryArguments.class)))
            .thenReturn(10L);
        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> resource.listOwners(
            null, null, null, null, null));
    }

    @Test
    void getOwnersNoPaging() {
        ResteasyContext.popContextData(PageRequest.class);
        OwnerResource resource = buildOwnerResource();
        when(mockOwnerCurator.getOwnerCount(any(OwnerQueryArguments.class)))
            .thenReturn(1L);
        when(mockOwnerCurator.listAll(any(OwnerQueryArguments.class)))
            .thenReturn(List.of(new Owner()));
        assertThat(resource.listOwners(null, null, null, null, null).toList()).hasSize(1);
    }

    @Test
    void ownerAdminCannotDelete() {
        Principal principal = setupPrincipal(owner, Access.ALL);
        when(this.principalProvider.get()).thenReturn(principal);
        securityInterceptor.enable();

        assertThatExceptionOfType(ForbiddenException.class).isThrownBy(() -> ownerResource.deleteOwner(owner.getKey(), true, false));
    }

    @Test
    void consumerCannotListAllConsumersInOwner() {
        Consumer c = createConsumer(owner);

        Principal principal = setupPrincipal(new ConsumerPrincipal(c, owner));
        when(this.principalProvider.get()).thenReturn(principal);
        securityInterceptor.enable();

        assertThatExceptionOfType(ForbiddenException.class).isThrownBy(() -> ownerResource
            .listConsumers(owner.getKey(), null, null, new ArrayList<>(),
                null, null, null, null, null, null));
    }

    @Test
    void consumerCanListConsumersByIdWhenOtherParametersPresent() {
        Consumer c = createConsumer(owner);
        List<String> uuids = new ArrayList<>();
        uuids.add(c.getUuid());

        setupPrincipal(owner, Access.ALL);
        securityInterceptor.enable();

        Set<String> types = new HashSet<>();
        types.add("type");
        consumerTypeCurator.create(new ConsumerType("type"));

        Stream<ConsumerDTOArrayElement> result = ownerResource
            .listConsumers(owner.getKey(), "username", types, uuids, null, null, null, null, null, null);

        assertThat(result).isNotNull();
        List<ConsumerDTOArrayElement> consumers = result.collect(Collectors.toList());

        assertThat(consumers).hasSize(0);
    }

    @Test
    void consumerCannotListConsumersFromAnotherOwner() {
        Consumer c = createConsumer(owner);

        Owner owner2 = this.createOwner("Owner2");
        Consumer c2 = createConsumer(owner2);

        List<String> uuids = new ArrayList<>();
        uuids.add(c.getUuid());
        uuids.add(c2.getUuid());

        setupPrincipal(owner, Access.ALL);
        securityInterceptor.enable();

        Stream<ConsumerDTOArrayElement> result = ownerResource
            .listConsumers(owner.getKey(), null, null, uuids, null, null, null, null, null, null);

        assertThat(result).isNotNull();
        List<ConsumerDTOArrayElement> consumers = result.collect(Collectors.toList());

        assertThat(consumers).hasSize(1);
    }

    /**
     * I'm generally not a fan of testing this way, but in this case I want to check that the exception
     * message that is returned correctly concats the invalid type name.
     */
    @Test
    void failWhenListingByBadConsumerType() {
        Set<String> types = new HashSet<>();
        types.add("unknown");

        BadRequestException ex = assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> ownerResource
            .listConsumers(owner.getKey(), null, types, new ArrayList<>(),
                null, null, null, null, null, null)).actual();
        assertThat(ex.getMessage()).isEqualTo("No such unit type(s): unknown");
    }

    @Test
    void consumerCanListMultipleConsumers() {
        Consumer c = createConsumer(owner);
        Consumer c2 = createConsumer(owner);

        List<String> uuids = new ArrayList<>();
        uuids.add(c.getUuid());
        uuids.add(c2.getUuid());

        setupPrincipal(owner, Access.ALL);
        securityInterceptor.enable();

        Stream<ConsumerDTOArrayElement> result = ownerResource
            .listConsumers(owner.getKey(), null, null, uuids, null, null, null, null, null, null);

        assertThat(result).isNotNull();
        List<ConsumerDTOArrayElement> consumers = result.collect(Collectors.toList());

        assertThat(consumers).hasSize(2);
    }

    protected ConsumerType mockConsumerType() {
        int rnd = TestUtil.randomInt();
        ConsumerType ctype = new ConsumerType();
        ctype.setId("test_ctype-" + rnd);
        ctype.setLabel("ctype_label-" + rnd);

        doReturn(ctype).when(this.mockConsumerTypeCurator).getByLabel(ctype.getLabel());
        doReturn(ctype).when(this.mockConsumerTypeCurator).getByLabel(eq(ctype.getLabel()), anyBoolean());
        doReturn(ctype).when(this.mockConsumerTypeCurator).get(ctype.getId());

        doAnswer(new Answer<ConsumerType>() {
            @Override
            public ConsumerType answer(InvocationOnMock invocation) {
                Object[] args = invocation.getArguments();
                Consumer consumer = (Consumer) args[0];
                ConsumerTypeCurator curator = (ConsumerTypeCurator) invocation.getMock();
                ConsumerType ctype = null;

                if (consumer == null || consumer.getTypeId() == null) {
                    throw new IllegalArgumentException("consumer is null or lacks a type ID");
                }

                ctype = curator.get(consumer.getTypeId());
                if (ctype == null) {
                    throw new IllegalStateException("No such consumer type: " + consumer.getTypeId());
                }

                return ctype;
            }
        }).when(this.mockConsumerTypeCurator).getConsumerType(any(Consumer.class));

        return ctype;
    }

    protected Owner mockOwner(String ownerKey) {
        int rnd = TestUtil.randomInt();

        Owner owner = new Owner()
            .setId("test-owner-" + rnd)
            .setKey(ownerKey)
            .setDisplayName("Test Owner " + rnd);

        doReturn(owner).when(this.mockOwnerCurator).getByKey(owner.getKey());
        return owner;
    }

    protected Consumer mockConsumer(Owner owner, ConsumerType ctype) {
        int rnd = TestUtil.randomInt();

        Consumer consumer = new Consumer()
            .setName("test_consumer-" + rnd)
            .setUsername("test_user-" + rnd)
            .setOwner(owner)
            .setType(ctype);

        consumer.setId("test_consumer-" + rnd);
        consumer.ensureUUID();

        doReturn(consumer).when(this.mockConsumerCurator).verifyAndLookupConsumer(consumer.getUuid());
        doReturn(consumer).when(this.mockConsumerCurator)
            .verifyAndLookupConsumerWithEntitlements(consumer.getUuid());

        return consumer;
    }

    @Test
    void listConsumersDoesNotRequirePagingForSmallResultSets() {
        ResteasyContext.pushContext(PageRequest.class, null);
        Owner owner = this.mockOwner("test_owner");
        ConsumerType ctype = this.mockConsumerType();

        List<Consumer> expected = Stream.generate(() -> this.mockConsumer(owner, ctype))
            .limit(5)
            .collect(Collectors.toList());

        doReturn(5L).when(this.mockConsumerCurator).getConsumerCount(any(ConsumerQueryArguments.class));
        doReturn(expected).when(this.mockConsumerCurator).findConsumers(any(ConsumerQueryArguments.class));

        OwnerResource resource = this.buildOwnerResource();
        Stream<ConsumerDTOArrayElement> result = resource.listConsumers(owner.getKey(), "username", null,
            null, null, null, null, null, null, null);

        assertThat(result).isNotNull();
        assertThat(result.count()).isEqualTo(expected.size());
    }

    @Test
    void listConsumersRequiresPagingForLargeResultSets() {
        ResteasyContext.pushContext(PageRequest.class, null);
        String ownerKey = "test_owner";
        this.mockOwner(ownerKey);
        OwnerResource resource = this.buildOwnerResource();
        doReturn(12000L).when(this.mockConsumerCurator).getConsumerCount(any(ConsumerQueryArguments.class));

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> resource.listConsumers(ownerKey, "username", null, null,
            null, null, null, null, null, null));
    }

    @Test
    void listConsumersByOwner() {
        Owner owner = this.mockOwner("test_owner");
        ConsumerType ctype = this.mockConsumerType();

        List<Consumer> expected = Stream.generate(() -> this.mockConsumer(owner, ctype))
            .limit(3)
            .collect(Collectors.toList());

        doReturn(expected).when(this.mockConsumerCurator).findConsumers(any(ConsumerQueryArguments.class));

        OwnerResource resource = this.buildOwnerResource();
        ArgumentCaptor<ConsumerQueryArguments> captor = ArgumentCaptor.forClass(ConsumerQueryArguments.class);
        Stream<ConsumerDTOArrayElement> result = resource.listConsumers(owner.getKey(), null,
            null, null, null, null, null, null, null, null);

        // Verify the input passthrough is working properly
        verify(this.mockConsumerCurator, times(1)).findConsumers(captor.capture());
        ConsumerQueryArguments builder = captor.getValue();

        assertThat(builder).isNotNull();
        assertThat(builder.getOwner()).isSameAs(owner);
        assertThat(builder.getUsername()).isNull();
        assertThat(builder.getUuids()).isNull();
        assertThat(builder.getTypes()).isNull();
        assertThat(builder.getHypervisorIds()).isNull();
        assertThat(builder.getFacts()).isNull();

        // Verify the output passthrough is working properly
        assertThat(result).isNotNull();
        assertThat(result.count()).isEqualTo(expected.size());

        // Impl note: the DTOs converted from mocks will have nothing in them, so there's no reason
        // to bother checking that we got the exact ones we're expecting.
    }

    @Test
    void listConsumersByUsername() {
        String username = "test_user";
        Owner owner = this.mockOwner("test_owner");
        ConsumerType ctype = this.mockConsumerType();

        List<Consumer> expected = Stream.generate(() -> this.mockConsumer(owner, ctype))
            .limit(3)
            .collect(Collectors.toList());

        doReturn(expected).when(this.mockConsumerCurator).findConsumers(any(ConsumerQueryArguments.class));

        OwnerResource resource = this.buildOwnerResource();
        ArgumentCaptor<ConsumerQueryArguments> captor = ArgumentCaptor.forClass(ConsumerQueryArguments.class);
        Stream<ConsumerDTOArrayElement> result = resource.listConsumers(owner.getKey(), username, null,
            null, null, null, null, null, null, null);

        // Verify the input passthrough is working properly
        verify(this.mockConsumerCurator, times(1)).findConsumers(captor.capture());
        ConsumerQueryArguments builder = captor.getValue();

        assertThat(builder).isNotNull();
        assertThat(builder.getOwner()).isEqualTo(owner);
        assertThat(builder.getUsername()).isEqualTo(username);
        assertThat(builder.getUuids()).isNull();
        assertThat(builder.getTypes()).isNull();
        assertThat(builder.getHypervisorIds()).isNull();
        assertThat(builder.getFacts()).isNull();

        // Verify the output passthrough is working properly
        assertThat(result).isNotNull();
        assertThat(result.count()).isEqualTo(expected.size());

        // Impl note: the DTOs converted from mocks will have nothing in them, so there's no reason
        // to bother checking that we got the exact ones we're expecting.
    }

    @Test
    void listConsumersByUuid() {
        List<String> uuids = Arrays.asList("uuid-1", "uuid-2", "uuid-3");
        Owner owner = this.mockOwner("test_owner");
        ConsumerType ctype = this.mockConsumerType();

        List<Consumer> expected = Stream.generate(() -> this.mockConsumer(owner, ctype))
            .limit(3)
            .collect(Collectors.toList());

        doReturn(expected).when(this.mockConsumerCurator).findConsumers(any(ConsumerQueryArguments.class));

        OwnerResource resource = this.buildOwnerResource();
        ArgumentCaptor<ConsumerQueryArguments> captor = ArgumentCaptor.forClass(ConsumerQueryArguments.class);
        Stream<ConsumerDTOArrayElement> result = resource.listConsumers(owner.getKey(), null, null,
            uuids, null, null, null, null, null, null);

        // Verify the input passthrough is working properly
        verify(this.mockConsumerCurator, times(1)).findConsumers(captor.capture());
        ConsumerQueryArguments builder = captor.getValue();

        assertThat(builder).isNotNull();
        assertThat(builder.getOwner()).isEqualTo(owner);
        assertThat(builder.getUsername()).isNull();
        assertThat(builder.getUuids()).isEqualTo(uuids);
        assertThat(builder.getTypes()).isNull();
        assertThat(builder.getHypervisorIds()).isNull();
        assertThat(builder.getFacts()).isNull();

        // Verify the output passthrough is working properly
        assertThat(result).isNotNull();
        assertThat(result.count()).isEqualTo(expected.size());

        // Impl note: the DTOs converted from mocks will have nothing in them, so there's no reason
        // to bother checking that we got the exact ones we're expecting.
    }

    @Test
    void listConsumersByType() {
        List<ConsumerType> types = Stream.generate(this::mockConsumerType)
            .limit(3)
            .collect(Collectors.toList());

        Map<String, ConsumerType> typeMap = types.stream()
            .collect(Collectors.toMap(ConsumerType::getLabel, Function.identity()));

        doAnswer(new Answer<List<ConsumerType>>() {
            @Override
            public List<ConsumerType> answer(InvocationOnMock iom) {
                Set<String> labels = (Set<String>) iom.getArguments()[0];
                List<ConsumerType> output = new ArrayList<>();

                for (String label : labels) {
                    if (typeMap.containsKey(label)) {
                        output.add(typeMap.get(label));
                    }
                }

                return output;
            }
        }).when(this.mockConsumerTypeCurator).getByLabels(anySet());

        Owner owner = this.mockOwner("test_owner");
        ConsumerType ctype = this.mockConsumerType();

        List<Consumer> expected = Stream.generate(() -> this.mockConsumer(owner, ctype))
            .limit(3)
            .collect(Collectors.toList());

        doReturn(expected).when(this.mockConsumerCurator).findConsumers(any(ConsumerQueryArguments.class));

        OwnerResource resource = this.buildOwnerResource();
        ArgumentCaptor<ConsumerQueryArguments> captor = ArgumentCaptor.forClass(ConsumerQueryArguments.class);
        Stream<ConsumerDTOArrayElement> result = resource.listConsumers(owner.getKey(), null,
            typeMap.keySet(), null, null, null, null, null, null, null);

        // Verify the input passthrough is working properly
        verify(this.mockConsumerCurator, times(1)).findConsumers(captor.capture());
        ConsumerQueryArguments builder = captor.getValue();

        assertThat(builder).isNotNull();
        assertThat(builder.getOwner()).isEqualTo(owner);
        assertThat(builder.getUsername()).isNull();
        assertThat(builder.getUuids()).isNull();
        // We need an order-agnostic check here, and Hamcrest's matcher is busted, so we have to
        // do this one manually.
        assertThat(Util.collectionsAreEqual(types, builder.getTypes())).isTrue();
        assertThat(builder.getHypervisorIds()).isNull();
        assertThat(builder.getFacts()).isNull();

        // Verify the output passthrough is working properly
        assertThat(result).isNotNull();
        assertThat(result.count()).isEqualTo(expected.size());

        // Impl note: the DTOs converted from mocks will have nothing in them, so there's no reason
        // to bother checking that we got the exact ones we're expecting.
    }

    @Test
    void listConsumersByHypervisorId() {
        List<String> hids = Arrays.asList("hypervisor-1", "hypervisor-2", "hypervisor-3");
        Owner owner = this.mockOwner("test_owner");
        ConsumerType ctype = this.mockConsumerType();

        List<Consumer> expected = Stream.generate(() -> this.mockConsumer(owner, ctype))
            .limit(3)
            .collect(Collectors.toList());

        doReturn(expected).when(this.mockConsumerCurator).findConsumers(any(ConsumerQueryArguments.class));

        OwnerResource resource = this.buildOwnerResource();
        ArgumentCaptor<ConsumerQueryArguments> captor = ArgumentCaptor.forClass(ConsumerQueryArguments.class);
        Stream<ConsumerDTOArrayElement> result = resource.listConsumers(owner.getKey(), null, null,
            null, hids, null, null, null, null, null);

        // Verify the input passthrough is working properly
        verify(this.mockConsumerCurator, times(1)).findConsumers(captor.capture());
        ConsumerQueryArguments builder = captor.getValue();

        assertThat(builder).isNotNull();
        assertThat(builder.getOwner()).isEqualTo(owner);
        assertThat(builder.getUsername()).isNull();
        assertThat(builder.getUuids()).isNull();
        assertThat(builder.getTypes()).isNull();
        assertThat(builder.getHypervisorIds()).isEqualTo(hids);
        assertThat(builder.getFacts()).isNull();

        // Verify the output passthrough is working properly
        assertThat(result).isNotNull();
        assertThat(result.count()).isEqualTo(expected.size());

        // Impl note: the DTOs converted from mocks will have nothing in them, so there's no reason
        // to bother checking that we got the exact ones we're expecting.
    }

    @Test
    void listConsumersByFact() {
        List<String> factsParam = List.of(
            "fact-1:value-1a",
            "fact-1:value-1b",
            "fact-2:value-2",
            "fact-3:value-3");

        Map<String, Collection<String>> factsMap = Map.of(
            "fact-1", Set.of("value-1a", "value-1b"),
            "fact-2", Set.of("value-2"),
            "fact-3", Set.of("value-3"));

        Owner owner = this.mockOwner("test_owner");
        ConsumerType ctype = this.mockConsumerType();

        List<Consumer> expected = Stream.generate(() -> this.mockConsumer(owner, ctype))
            .limit(3)
            .collect(Collectors.toList());

        doReturn(expected).when(this.mockConsumerCurator).findConsumers(any(ConsumerQueryArguments.class));

        OwnerResource resource = this.buildOwnerResource();
        ArgumentCaptor<ConsumerQueryArguments> captor = ArgumentCaptor.forClass(ConsumerQueryArguments.class);
        Stream<ConsumerDTOArrayElement> result = resource.listConsumers(owner.getKey(), null, null,
            null, null, factsParam, null, null, null, null);

        // Verify the input passthrough is working properly
        verify(this.mockConsumerCurator, times(1)).findConsumers(captor.capture());
        ConsumerQueryArguments builder = captor.getValue();

        assertThat(builder).isNotNull();
        assertThat(builder.getOwner()).isEqualTo(owner);
        assertThat(builder.getUsername()).isNull();
        assertThat(builder.getUuids()).isNull();
        assertThat(builder.getTypes()).isNull();
        assertThat(builder.getHypervisorIds()).isNull();
        assertThat(builder.getFacts()).containsExactlyInAnyOrderEntriesOf(factsMap);

        // Verify the output passthrough is working properly
        assertThat(result).isNotNull();
        assertThat(result.count()).isEqualTo(expected.size());

        // Impl note: the DTOs converted from mocks will have nothing in them, so there's no reason
        // to bother checking that we got the exact ones we're expecting.
    }

    // copied from consumerCannotListAllConsumersInOwner
    @Test
    void consumerCannotCountAllConsumersInOwner() {
        Consumer c = createConsumer(owner);
        Principal principal = setupPrincipal(new ConsumerPrincipal(c, owner));
        when(this.principalProvider.get()).thenReturn(principal);
        securityInterceptor.enable();

        assertThatExceptionOfType(ForbiddenException.class).isThrownBy(() -> ownerResource.countConsumers(owner.getKey(), null, null, null, null));
    }

    // copied from failWhenListingByBadConsumerType
    @Test
    void failWhenCountingByBadConsumerType() {
        Set<String> types = new HashSet<>();
        types.add("unknown");

        BadRequestException ex = assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> ownerResource.countConsumers(owner.getKey(), null, types, null, null)).actual();

        assertThat(ex.getMessage()).isEqualTo("No such unit type(s): unknown");
    }

    @Test
    void countShouldThrowExceptionIfUnknownOwner() {
        String key = "unknown";
        createConsumer(owner);

        NotFoundException ex = assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> ownerResource.countConsumers(key, null, null, null, null)).actual();
        assertThat(ex.getMessage()).isEqualTo(i18n.tr("Owner with key \"{0}\" was not found", key));
    }

    @Test
    void consumerListPoolsGetCalculatedAttributes() {
        ResteasyContext.popContextData(PageRequest.class);
        Product p = this.createProduct();
        Pool pool1 = TestUtil.createPool(owner, p);
        poolCurator.create(pool1);

        Consumer c = this.createConsumer(owner);

        Principal principal = setupPrincipal(new ConsumerPrincipal(c, owner));
        when(this.principalProvider.get()).thenReturn(principal);

        securityInterceptor.enable();

        Stream<PoolDTO> poolStream = ownerResource.listOwnerPools(owner.getKey(), c.getUuid(), null,
            p.getId(), null, true, null, null, new ArrayList<>(),
            false, false, null, null, null, null, null, null);

        assertThat(poolStream).isNotNull();
        List<PoolDTO> pools = poolStream.collect(Collectors.toList());

        assertThat(pools).hasSize(1);
        PoolDTO returnedPool = pools.get(0);
        assertThat(returnedPool.getCalculatedAttributes()).isNotNull();
    }

    @Test
    void consumerListPoolsCannotAccessOtherConsumer() {
        Product p = this.createProduct();
        Pool pool1 = TestUtil.createPool(owner, p);
        poolCurator.create(pool1);

        Consumer c = createConsumer(owner);

        securityInterceptor.enable();

        Owner owner2 = createOwner();
        ownerCurator.create(owner2);

        Principal principal = setupPrincipal(owner2, Access.NONE);
        when(this.principalProvider.get()).thenReturn(principal);

        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> ownerResource.listOwnerPools(
            owner.getKey(), c.getUuid(), null, p.getUuid(), null, true, null, null,
            new ArrayList<>(), false, false, null, null, null, null, null, null));
    }

    static Stream<Order> testOrderSource() {
        return Stream.of(Order.ASCENDING, Order.DESCENDING);
    }

    @ParameterizedTest(name = "{displayName} {index}: {0} {1}")
    @MethodSource("testOrderSource")
    void listOwnerPoolsWithPaging(Order order) {
        int numberOfPools = 9;
        int pageSize = 3;

        List<String> expectedPoolIds = new ArrayList<>();
        for (int i = 0; i < numberOfPools; i++) {
            Product product = this.createProduct();
            Pool pool = poolCurator.create(TestUtil.createPool(owner, product));
            expectedPoolIds.add(pool.getId());
        }

        if (order == Order.ASCENDING) {
            Collections.sort(expectedPoolIds);
        }
        else {
            Collections.reverse(expectedPoolIds);
        }

        for (int page = 1; page <= numberOfPools / pageSize; page++) {
            ResteasyContext.pushContext(PageRequest.class,
                new PageRequest()
                    .setPage(page)
                    .setPerPage(pageSize)
                    .setSortBy("id")
                    .setOrder(order));

            Stream<PoolDTO> actual = ownerResource.listOwnerPools(
                owner.getKey(), null, null, null, null, true, null, null,
                new ArrayList<>(), false, false, null, null, null, null, null, null);

            int pageIndex = (page - 1) * pageSize;

            assertThat(actual)
                .isNotNull()
                .extracting(PoolDTO::getId)
                .containsExactlyElementsOf(expectedPoolIds.subList(pageIndex, pageIndex + pageSize));
        }
    }

    @Test
    void listOwnerPoolsWithPagingWithOrderByNotSpecified() {
        int numberOfPools = 9;
        int pageSize = 3;

        List<String> expectedPoolIds = new ArrayList<>();
        for (int i = 0; i < numberOfPools; i++) {
            Product product = this.createProduct();
            Pool pool = poolCurator.create(TestUtil.createPool(owner, product));
            expectedPoolIds.add(pool.getId());
        }

        Collections.sort(expectedPoolIds);

        for (int page = 1; page <= numberOfPools / pageSize; page++) {
            ResteasyContext.pushContext(PageRequest.class,
                new PageRequest()
                    .setPage(page)
                    .setPerPage(pageSize)
                    .setOrder(Order.ASCENDING));

            Stream<PoolDTO> actual = ownerResource.listOwnerPools(
                owner.getKey(), null, null, null, null, true, null, null,
                new ArrayList<>(), false, false, null, null, page, pageSize, null, "asc");

            int pageIndex = (page - 1) * pageSize;

            assertThat(actual)
                .isNotNull()
                .extracting(PoolDTO::getId)
                .containsExactlyElementsOf(expectedPoolIds.subList(pageIndex, pageIndex + pageSize));
        }
    }

    @Test
    void listOwnerPoolsWithPagingWithOrderNotSpecified() {
        int numberOfPools = 9;
        int pageSize = 3;

        List<String> expectedPoolIds = new ArrayList<>();
        for (int i = 0; i < numberOfPools; i++) {
            Product product = this.createProduct();
            Pool pool = poolCurator.create(TestUtil.createPool(owner, product));
            expectedPoolIds.add(pool.getId());
        }

        Collections.sort(expectedPoolIds);

        for (int page = 1; page <= numberOfPools / pageSize; page++) {
            ResteasyContext.pushContext(PageRequest.class,
                new PageRequest()
                    .setPage(page)
                    .setPerPage(pageSize)
                    .setSortBy("id"));

            Stream<PoolDTO> actual = ownerResource.listOwnerPools(
                owner.getKey(), null, null, null, null, true, null, null,
                new ArrayList<>(), false, false, null, null, page, pageSize, "id", null);

            int pageIndex = (page - 1) * pageSize;

            assertThat(actual)
                .isNotNull()
                .extracting(PoolDTO::getId)
                .containsExactlyElementsOf(expectedPoolIds.subList(pageIndex, pageIndex + pageSize));
        }
    }

    @Test
    void listOwnerPoolsWithInvalidOrderKeyException() {
        ResteasyContext.pushContext(PageRequest.class,
            new PageRequest()
                .setPage(1)
                .setPerPage(5)
                .setSortBy(TestUtil.randomString())
                .setOrder(Order.ASCENDING));

        String ownerKey = owner.getKey();

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() ->
            ownerResource.listOwnerPools(ownerKey, null, null, null, null, true, null, null,
                List.of(), false, false, null, null, null, null, null, null));
    }

    @ParameterizedTest(name = "{displayName} {index}: {0} {1}")
    @ValueSource(ints = { -1, 0 })
    void listOwnerPoolsWithInvalidPageParameters(int value) {
        Product product = this.createProduct();
        poolCurator.create(TestUtil.createPool(owner, product));

        ResteasyContext.pushContext(PageRequest.class,
            new PageRequest()
                .setPage(value)
                .setPerPage(5)
                .setSortBy(TestUtil.randomString())
                .setOrder(Order.ASCENDING));

        String ownerKey = owner.getKey();

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() ->
            ownerResource.listOwnerPools(ownerKey, null, null, null, null, true, null, null,
                List.of(), false, false, null, null, null, null, null, null));

        ResteasyContext.pushContext(PageRequest.class,
            new PageRequest()
                .setPage(1)
                .setPerPage(value)
                .setSortBy(TestUtil.randomString())
                .setOrder(Order.ASCENDING));

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() ->
            ownerResource.listOwnerPools(ownerKey, null, null, null, null, true, null, null,
                List.of(), false, false, null, null, null, null, null, null));
    }

    @Test
    void activationKeyCreateRead() {
        ActivationKeyDTO key = new ActivationKeyDTO()
            .name("dd")
            .releaseVer(new ReleaseVerDTO().releaseVer("release1"));

        key = ownerResource.createActivationKey(owner.getKey(), key);
        assertThat(key.getId()).isNotNull();
        assertThat(owner.getId()).isEqualTo(key.getOwner().getId());
        assertThat(key.getReleaseVer().getReleaseVer()).isEqualTo("release1");
        List<ActivationKeyDTO> result = ownerResource.ownerActivationKeys(owner.getKey(), null).toList();

        assertThat(result).isNotNull();
        assertThat(result).hasSize(1);
    }

    @Test
    void searchActivationsKeysByName() {
        ActivationKeyDTO key = new ActivationKeyDTO()
            .name("dd")
            .releaseVer(new ReleaseVerDTO().releaseVer("release1"));
        key = ownerResource.createActivationKey(owner.getKey(), key);
        assertThat(key.getId()).isNotNull();
        assertThat(owner.getId()).isEqualTo(key.getOwner().getId());
        assertThat(key.getReleaseVer().getReleaseVer()).isEqualTo("release1");

        key = new ActivationKeyDTO()
            .name("blah")
            .releaseVer(new ReleaseVerDTO().releaseVer("release2"));
        key = ownerResource.createActivationKey(owner.getKey(), key);
        assertThat(key.getId()).isNotNull();
        assertThat(owner.getId()).isEqualTo(key.getOwner().getId());
        assertThat(key.getReleaseVer().getReleaseVer()).isEqualTo("release2");

        List<ActivationKeyDTO> result = ownerResource.ownerActivationKeys(owner.getKey(), "dd").toList();
        assertThat(result).isNotNull();
        assertThat(result).hasSize(1);

        result = ownerResource.ownerActivationKeys(owner.getKey(), null).toList();
        assertThat(result).isNotNull();
        assertThat(result).hasSize(2);
    }

    @Test
    void activationKeyRequiresName() {
        OwnerCurator oc = mock(OwnerCurator.class);
        Owner o = new Owner();
        o.setKey("owner-key");
        o.setKey("owner-key");

        when(this.mockOwnerCurator.getByKey(anyString())).thenReturn(o);

        OwnerResource resource = this.buildOwnerResource();

        ActivationKeyDTO key = new ActivationKeyDTO();
        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> resource.createActivationKey(owner.getKey(), key));
    }

    @Test
    void activationKeyTooLongRelease() {
        Owner o = new Owner();
        o.setKey("owner-key");
        o.setKey("owner-key");

        when(this.mockOwnerCurator.getByKey(anyString())).thenReturn(o);

        OwnerResource resource = this.buildOwnerResource();

        ActivationKeyDTO key = new ActivationKeyDTO();
        key.releaseVer(new ReleaseVerDTO().releaseVer(TestUtil.getStringOfSize(256)));

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> resource.createActivationKey(owner.getKey(), key));
    }

    @Test
    void validationCreateActivationKeyWithEmptyProductId() {
        NestedOwnerDTO nestedOwnerDTO = new NestedOwnerDTO();
        nestedOwnerDTO.key(owner.getKey());

        ActivationKeyDTO key = new ActivationKeyDTO()
            .owner(nestedOwnerDTO)
            .name("dd");

        Set<ActivationKeyProductDTO> products = new HashSet<>();
        products.add(new ActivationKeyProductDTO().productId(""));
        key.products(products);

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> this.ownerResource.createActivationKey(owner.getKey(), key));
    }

    @Test
    void validationCreateActivationKeyWithNullProduct() {
        NestedOwnerDTO nestedOwnerDTO = new NestedOwnerDTO();
        nestedOwnerDTO.key(owner.getKey());

        ActivationKeyDTO key = new ActivationKeyDTO()
            .owner(nestedOwnerDTO)
            .name("dd");

        Set<ActivationKeyProductDTO> products = new HashSet<>();
        products.add(null);
        key.products(products);

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> this.ownerResource.createActivationKey(owner.getKey(), key));
    }

    @Test
    void validationCreateActivationKeyWithNullPoolId() {
        NestedOwnerDTO nestedOwnerDTO = new NestedOwnerDTO();
        nestedOwnerDTO.key(owner.getKey());

        ActivationKeyDTO key = new ActivationKeyDTO()
            .owner(nestedOwnerDTO)
            .name("dd");

        Set<ActivationKeyPoolDTO> pools = new HashSet<>();
        pools.add(new ActivationKeyPoolDTO().poolId(null));
        key.pools(pools);

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> this.ownerResource.createActivationKey(owner.getKey(), key));
    }

    @Test
    void validationCreateActivationKeyWithEmptyPoolId() {
        NestedOwnerDTO nestedOwnerDTO = new NestedOwnerDTO();
        nestedOwnerDTO.key(owner.getKey());

        ActivationKeyDTO key = new ActivationKeyDTO()
            .owner(nestedOwnerDTO)
            .name("dd");

        Set<ActivationKeyPoolDTO> pools = new HashSet<>();
        pools.add(new ActivationKeyPoolDTO().poolId(""));
        key.pools(pools);

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> this.ownerResource.createActivationKey(owner.getKey(), key));
    }

    @Test
    void validationCreateActivationKeyWithNullPool() {
        NestedOwnerDTO nestedOwnerDTO = new NestedOwnerDTO();
        nestedOwnerDTO.key(owner.getKey());

        ActivationKeyDTO key = new ActivationKeyDTO()
            .owner(nestedOwnerDTO)
            .name("dd");

        Set<ActivationKeyPoolDTO> pools = new HashSet<>();
        pools.add(null);
        key.pools(pools);

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> this.ownerResource.createActivationKey(owner.getKey(), key));
    }

    @Test
    void validationCreateActivationKeyWithNullContentOverrideName() {
        NestedOwnerDTO nestedOwnerDTO = new NestedOwnerDTO();
        nestedOwnerDTO.key(owner.getKey());

        ActivationKeyDTO key = new ActivationKeyDTO()
            .owner(nestedOwnerDTO)
            .name("dd");

        Set<ContentOverrideDTO> contentOverrideDTOS = new HashSet<>();
        contentOverrideDTOS.add(new ContentOverrideDTO().name(null).contentLabel("a label"));
        key.contentOverrides(contentOverrideDTOS);

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> this.ownerResource.createActivationKey(owner.getKey(), key));
    }

    @Test
    void validationCreateActivationKeyWithEmptyContentOverrideName() {
        NestedOwnerDTO nestedOwnerDTO = new NestedOwnerDTO();
        nestedOwnerDTO.key(owner.getKey());

        ActivationKeyDTO key = new ActivationKeyDTO()
            .owner(nestedOwnerDTO)
            .name("dd");

        Set<ContentOverrideDTO> contentOverrideDTOS = new HashSet<>();
        contentOverrideDTOS.add(new ContentOverrideDTO().name("").contentLabel("a label"));
        key.contentOverrides(contentOverrideDTOS);

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> this.ownerResource.createActivationKey(owner.getKey(), key));
    }

    @Test
    void validationCreateActivationKeyWithNullContentOverrideLabel() {
        NestedOwnerDTO nestedOwnerDTO = new NestedOwnerDTO();
        nestedOwnerDTO.key(owner.getKey());

        ActivationKeyDTO key = new ActivationKeyDTO()
            .owner(nestedOwnerDTO)
            .name("dd");

        Set<ContentOverrideDTO> contentOverrideDTOS = new HashSet<>();
        contentOverrideDTOS.add(new ContentOverrideDTO().name("a name").contentLabel(null));
        key.contentOverrides(contentOverrideDTOS);

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> this.ownerResource.createActivationKey(owner.getKey(), key));
    }

    @Test
    void validationCreateActivationKeyWithEmptyContentOverrideLabel() {
        NestedOwnerDTO nestedOwnerDTO = new NestedOwnerDTO();
        nestedOwnerDTO.key(owner.getKey());

        ActivationKeyDTO key = new ActivationKeyDTO()
            .owner(nestedOwnerDTO)
            .name("dd");

        Set<ContentOverrideDTO> contentOverrideDTOS = new HashSet<>();
        contentOverrideDTOS.add(new ContentOverrideDTO().name("a name").contentLabel(""));
        key.contentOverrides(contentOverrideDTOS);

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> this.ownerResource.createActivationKey(owner.getKey(), key));
    }

    @Test
    void validationCreateActivationKeyWithNullContentOverride() {
        NestedOwnerDTO nestedOwnerDTO = new NestedOwnerDTO();
        nestedOwnerDTO.key(owner.getKey());

        ActivationKeyDTO key = new ActivationKeyDTO()
            .owner(nestedOwnerDTO)
            .name("dd");

        Set<ContentOverrideDTO> contentOverrideDTOS = new HashSet<>();
        contentOverrideDTOS.add(null);
        key.contentOverrides(contentOverrideDTOS);

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> this.ownerResource.createActivationKey(owner.getKey(), key));
    }

    @Test
    void ownerWithParentOwnerCanBeCreated() {
        OwnerDTO parent = new OwnerDTO();
        parent.setKey("parent");
        parent.setDisplayName("parent");

        OwnerDTO child = new OwnerDTO();
        child.setKey("child");
        child.setDisplayName("child");
        child.setParentOwner(new NestedOwnerDTO().id(parent.getId()).key(parent.getKey())
            .displayName(parent.getDisplayName()));

        OwnerDTO pout = this.ownerResource.createOwner(parent);

        assertThat(pout).isNotNull();
        assertThat(pout.getId()).isNotNull();
        assertThat(this.ownerCurator.get(pout.getId())).isNotNull();

        OwnerDTO cout = this.ownerResource.createOwner(child);

        assertThat(cout).isNotNull();
        assertThat(cout.getId()).isNotNull();

        Owner owner = this.ownerCurator.get(cout.getId());

        assertThat(owner).isNotNull();
        assertThat(owner.getParentOwner()).isNotNull();

        assertThat(owner.getParentOwner().getId()).isEqualTo(pout.getId());
    }

    @Test
    void ownerWithInvalidParentIdCannotBeCreated() {
        OwnerDTO child = new OwnerDTO();
        child.setKey("child");
        child.setDisplayName("child");

        NestedOwnerDTO parent = new NestedOwnerDTO();
        parent.setId("parent");
        parent.setDisplayName("parent");

        child.setParentOwner(parent);

        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> this.ownerResource.createOwner(child));
    }

    @Test
    void ownerWithInvalidParentKeyCannotBeCreated() {
        OwnerDTO child = new OwnerDTO();
        child.setKey("child");
        child.setDisplayName("child");

        NestedOwnerDTO parent = new NestedOwnerDTO();
        parent.setKey("parent");
        parent.setDisplayName("parent");

        child.setParentOwner(parent);

        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> this.ownerResource.createOwner(child));
    }

    @Test
    void ownerWithInvalidParentWhoseIdAndKeyIsNullCannotBeCreated() {
        OwnerDTO child = new OwnerDTO();
        child.setKey("child");
        child.setDisplayName("child");

        NestedOwnerDTO parent = new NestedOwnerDTO();
        parent.setDisplayName("parent");

        child.setParentOwner(parent);

        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> this.ownerResource.createOwner(child));
    }

    @Test
    void cleanupWithOutstandingPermissions() {
        PermissionBlueprint p = new PermissionBlueprint(PermissionType.OWNER, owner, Access.ALL);
        Role r = new Role("rolename");
        r.addPermission(p);
        roleCurator.create(r);
        ownerResource.deleteOwner(owner.getKey(), false, false);
    }

    @Test
    void undoImportforOwnerWithNoImports() {
        OwnerDTO dto = new OwnerDTO();
        dto.setKey("owner-with-no-imports");
        dto.setDisplayName("foo");

        dto = ownerResource.createOwner(dto);
        OwnerDTO finalDto = dto;
        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> ownerResource.undoImports(finalDto.getKey()));
    }

    @Test
    void conflictOnDelete() {
        Owner o = mock(Owner.class);

        when(this.mockOwnerCurator.getByKey("testOwner")).thenReturn(o);
        ConstraintViolationException ce = new ConstraintViolationException(null, null, null);
        PersistenceException pe = new PersistenceException(ce);
        Mockito.doThrow(pe).when(this.ownerManager).cleanupAndDelete(o, true);

        OwnerResource resource = this.buildOwnerResource();

        assertThatExceptionOfType(ConflictException.class).isThrownBy(() -> resource.deleteOwner("testOwner",
            true, true));
    }

    @Test
    void activationKeyNameUnique() {
        ActivationKeyDTO ak = mock(ActivationKeyDTO.class);
        ActivationKey akOld = mock(ActivationKey.class);
        Owner o = mock(Owner.class);

        when(ak.getName()).thenReturn("testKey");
        when(this.mockActivationKeyCurator.getByKeyName(o, "testKey")).thenReturn(akOld);
        when(this.mockOwnerCurator.getByKey("testOwner")).thenReturn(o);

        OwnerResource resource = this.buildOwnerResource();

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> resource.createActivationKey("testOwner", ak));
    }

    @Test
    void updateOwner() {
        config.setProperty(ConfigProperties.STANDALONE, "false");
        Owner owner = new Owner()
            .setKey("Test Owner")
            .setKey("Test Owner")
            .setDisplayName("test");
        ownerCurator.create(owner);

        Product prod1 = TestUtil.createProduct()
            .setAttribute(Product.Attributes.SUPPORT_LEVEL, "premium");

        Product prod2 = TestUtil.createProduct()
            .setAttribute(Product.Attributes.SUPPORT_LEVEL, "standard");

        this.createProduct(prod1);
        this.createProduct(prod2);

        Pool pool1 = TestUtil.createPool(owner, prod1)
            .setQuantity(2000L)
            .setStartDate(TestUtil.createDateOffset(-2, 0, 0))
            .setEndDate(TestUtil.createDateOffset(2, 0, 0));

        Pool pool2 = TestUtil.createPool(owner, prod2)
            .setQuantity(2000L)
            .setStartDate(TestUtil.createDateOffset(-2, 0, 0))
            .setEndDate(TestUtil.createDateOffset(2, 0, 0));

        this.poolCurator.create(pool1);
        this.poolCurator.create(pool2);
        this.poolCurator.flush();

        owner.setDefaultServiceLevel("premium");
        Owner parentOwner1 = ownerCurator.create(new Owner()
            .setKey("Paren Owner 1")
            .setDisplayName("parentTest1"));
        Owner parentOwner2 = ownerCurator.create(new Owner()
            .setKey("Paren Owner 2")
            .setDisplayName("parentTest2"));
        owner.setParentOwner(parentOwner1);

        ownerCurator.merge(owner);
        ownerCurator.flush();

        // Update with Display Name Only
        OwnerDTO dto = new OwnerDTO();
        dto.setDisplayName("New Name");

        ownerResource.updateOwner(owner.getKey(), dto);
        assertThat(owner.getDisplayName()).isEqualTo("New Name");
        assertThat(owner.getParentOwner()).isEqualTo(parentOwner1);
        assertThat(owner.getDefaultServiceLevel()).isEqualTo("premium");
        assertThat(owner.isAutobindDisabled()).isFalse();

        // Update with Default Service Level only
        dto = new OwnerDTO();
        dto.setDefaultServiceLevel("standard");

        ownerResource.updateOwner(owner.getKey(), dto);
        assertThat(owner.getDefaultServiceLevel()).isEqualTo("standard");
        assertThat(owner.getDisplayName()).isEqualTo("New Name");
        assertThat(owner.getParentOwner()).isEqualTo(parentOwner1);
        assertThat(owner.isAutobindDisabled()).isFalse();

        // Update with Parent Owner only
        NestedOwnerDTO parentDto = new NestedOwnerDTO();
        parentDto.setId(parentOwner2.getId());

        dto = new OwnerDTO();
        dto.setParentOwner(parentDto);

        ownerResource.updateOwner(owner.getKey(), dto);
        assertThat(owner.getParentOwner()).isEqualTo(parentOwner2);
        assertThat(owner.getDefaultServiceLevel()).isEqualTo("standard");
        assertThat(owner.getDisplayName()).isEqualTo("New Name");
        assertThat(owner.isAutobindDisabled()).isFalse();

        // Update with empty Service Level only
        dto = new OwnerDTO();
        dto.setDefaultServiceLevel("");

        ownerResource.updateOwner(owner.getKey(), dto);
        assertThat(owner.getDefaultServiceLevel()).isNull();
        assertThat(owner.getDisplayName()).isEqualTo("New Name");
        assertThat(owner.getParentOwner()).isEqualTo(parentOwner2);
        assertThat(owner.isAutobindDisabled()).isFalse();

        // Update autobind with disabled value.
        dto = new OwnerDTO();
        dto.setAutobindDisabled(true);

        ownerResource.updateOwner(owner.getKey(), dto);
        assertThat(owner.getDefaultServiceLevel()).isNull();
        assertThat(owner.getDisplayName()).isEqualTo("New Name");
        assertThat(owner.getParentOwner()).isEqualTo(parentOwner2);
        assertThat(owner.isAutobindDisabled()).isTrue();

        // Update autobind with enabled value.
        dto = new OwnerDTO();
        dto.setAutobindDisabled(false);

        ownerResource.updateOwner(owner.getKey(), dto);
        assertThat(owner.getDefaultServiceLevel()).isNull();
        assertThat(owner.getDisplayName()).isEqualTo("New Name");
        assertThat(owner.getParentOwner()).isEqualTo(parentOwner2);
        assertThat(owner.isAutobindDisabled()).isFalse();

        // Unset autobindDisabled results in no update.
        dto = new OwnerDTO();
        dto.setAutobindDisabled(null);

        ownerResource.updateOwner(owner.getKey(), dto);
        assertThat(owner.getDefaultServiceLevel()).isNull();
        assertThat(owner.getDisplayName()).isEqualTo("New Name");
        assertThat(owner.getParentOwner()).isEqualTo(parentOwner2);
        assertThat(owner.isAutobindDisabled()).isFalse();
    }

    private Entitlement buildEntitlementForOwner(Owner owner) {
        Product product = this.createProduct();
        Pool pool = this.createPool(owner, product);

        Consumer consumer = this.createConsumer(owner);

        return this.createEntitlement(owner, consumer, pool);
    }

    @Test
    void updateOwnerWithContentPrefixChangeTriggersEntitlementRegeneration() {
        Owner owner = new Owner()
            .setKey("test_org")
            .setDisplayName("test org")
            .setContentPrefix("prefix");

        this.ownerCurator.create(owner);

        Entitlement ent1 = this.buildEntitlementForOwner(owner);
        Entitlement ent2 = this.buildEntitlementForOwner(owner);
        Entitlement ent3 = this.buildEntitlementForOwner(owner);

        OwnerDTO update = new OwnerDTO()
            .contentPrefix("updated_prefix");

        this.ownerResource.updateOwner(owner.getKey(), update);

        this.entitlementCurator.clear();

        assertThat(owner.getContentPrefix()).isEqualTo(update.getContentPrefix());

        for (Entitlement entitlement : this.entitlementCurator.listByOwner(owner)) {
            assertThat(entitlement).isNotNull();
            assertThat(entitlement.isDirty()).isTrue();
        }
    }

    @Test
    void updateOwnerWithContentPrefixChangeTriggersLastContentUpdateSync() throws Exception {
        Owner owner = new Owner()
            .setKey("test_org")
            .setDisplayName("test org")
            .setContentPrefix("prefix");

        this.ownerCurator.create(owner);

        Date initialContentUpdate = owner.getLastContentUpdate();

        // Delay a moment so we actually end up with a different timestamp
        Thread.sleep(1000);

        OwnerDTO update = new OwnerDTO()
            .contentPrefix("updated_prefix");

        this.ownerResource.updateOwner(owner.getKey(), update);

        assertThat(owner.getLastContentUpdate()).isNotEqualTo(initialContentUpdate);
    }

    @Test
    void updateOwnerWithoutContentPrefixChangeDoesNotTriggerEntitlementRegeneration() {
        Owner owner = new Owner()
            .setKey("test_org")
            .setDisplayName("test org")
            .setContentPrefix("prefix");

        this.ownerCurator.create(owner);

        Entitlement ent1 = this.buildEntitlementForOwner(owner);
        Entitlement ent2 = this.buildEntitlementForOwner(owner);
        Entitlement ent3 = this.buildEntitlementForOwner(owner);

        OwnerDTO update = new OwnerDTO()
            .displayName("updated org name");

        this.ownerResource.updateOwner(owner.getKey(), update);

        assertThat(owner.getDisplayName()).isEqualTo(update.getDisplayName());

        for (Entitlement entitlement : this.entitlementCurator.listByOwner(owner)) {
            assertThat(entitlement).isNotNull();
            assertThat(entitlement.isDirty()).isFalse();
        }
    }

    @Test
    void updateOwnerWithContentPrefixChangeDoesNotTriggerLastContentUpdateSync() {
        Owner owner = new Owner()
            .setKey("test_org")
            .setDisplayName("test org")
            .setContentPrefix("prefix");

        this.ownerCurator.create(owner);

        Date initialContentUpdate = owner.getLastContentUpdate();

        OwnerDTO update = new OwnerDTO()
            .displayName("updated org name");

        this.ownerResource.updateOwner(owner.getKey(), update);

        assertThat(owner.getDisplayName()).isEqualTo(update.getDisplayName());

        assertThat(owner.getLastContentUpdate()).isEqualTo(initialContentUpdate);
    }

    @Test
    void importManifestAsyncSuccess() throws Exception {
        OwnerResource thisOwnerResource = new OwnerResource(
            this.mockOwnerCurator, this.activationKeyCurator, this.consumerCurator, this.mockConsumerManager,
            this.i18n, this.mockEventSink, this.mockEventFactory, this.contentAccessManager,
            this.mockManifestManager, this.poolManager, this.poolService, this.mockPoolCurator,
            this.ownerManager, this.mockExportCurator, this.ownerInfoCurator, this.importRecordCurator,
            this.entitlementCurator, this.ueberCertificateCurator, this.ueberCertGenerator,
            this.environmentCurator, this.calculatedAttributesUtil, this.contentOverrideValidator,
            this.serviceLevelValidator, this.ownerServiceAdapter, this.config, this.consumerTypeValidator,
            this.mockProductCurator, this.modelTranslator, this.mockJobManager, this.dtoValidator,
            this.principalProvider, this.pagingUtilFactory, this.cryptoManager, this.oidUtil);

        MultipartInput input = mock(MultipartInput.class);
        InputPart part = mock(InputPart.class);
        File archive = mock(File.class);
        List<InputPart> parts = new ArrayList<>();
        parts.add(part);
        MultivaluedMap<String, String> mm = new MultivaluedMapImpl<>();
        List<String> contDis = new ArrayList<>();
        contDis.add("form-data; name=\"upload\"; filename=\"test_file.zip\"");
        mm.put("Content-Disposition", contDis);

        Owner owner = new Owner()
            .setKey("random-owner-key");

        AsyncJobStatus asyncJobStatus = new AsyncJobStatus();
        asyncJobStatus.setName(ImportJob.JOB_NAME);

        JobConfig job = new JobConfig();
        job.setJobName(ImportJob.JOB_NAME);

        when(input.getParts()).thenReturn(parts);
        when(part.getHeaders()).thenReturn(mm);
        when(part.getBody(any(GenericType.class))).thenReturn(archive);
        when(this.mockManifestManager.importManifestAsync(eq(owner), any(File.class), eq("test_file.zip"),
            any(ConflictOverrides.class))).thenReturn(job);
        when(this.mockOwnerCurator.getByKey(anyString())).thenReturn(owner);
        when(this.mockJobManager.queueJob(job)).thenReturn(asyncJobStatus);

        AsyncJobStatusDTO dto = thisOwnerResource
            .importManifestAsync(owner.getKey(), new ArrayList<>(), input);
        assertThat(dto).isNotNull();
        assertThat(dto.getName()).isEqualTo(job.getJobName());

        verify(this.mockManifestManager, never()).importManifest(eq(owner), any(File.class),
            any(String.class), any(ConflictOverrides.class));
    }

    @Test
    void upstreamConsumers() {
        Owner owner = mock(Owner.class);
        Principal p = mock(Principal.class);
        UpstreamConsumer upstream = mock(UpstreamConsumer.class);

        OwnerResource resource = this.buildOwnerResource();

        when(this.mockOwnerCurator.getByKey("admin")).thenReturn(owner);
        when(owner.getUpstreamConsumer()).thenReturn(upstream);
        when(this.principalProvider.get()).thenReturn(p);
        List<UpstreamConsumerDTOArrayElement> results = resource.getUpstreamConsumers("admin");

        assertThat(results).isNotNull();
        assertThat(results).hasSize(1);
    }

    @Test
    void shouldGetOwnerHypervisors() {
        Owner owner = createOwner();
        Consumer hypervisor1 = createHypervisor(owner);
        Consumer hypervisor2 = createHypervisor(owner);
        Consumer hypervisor3 = createHypervisor(owner);
        PageRequest pageRequest = new PageRequest().setPage(1).setPerPage(2);
        ResteasyContext.pushContext(PageRequest.class, pageRequest);

        List<ConsumerDTOArrayElement> results = this.ownerResource
            .getHypervisors(owner.getKey(), null, null, null, null, null)
            .toList();

        assertThat(results).isNotNull();
        assertThat(results).hasSize(2);
        assertThat(results)
            .map(ConsumerDTOArrayElement::getHypervisorId)
            .map(HypervisorIdDTO::getHypervisorId)
            .containsExactlyInAnyOrder(
                hypervisor1.getHypervisorId().getHypervisorId(),
                hypervisor2.getHypervisorId().getHypervisorId()
            );
    }

    @Test
    void shouldGetHypervisorsById() {
        Owner owner = createOwner();
        Consumer hypervisor1 = createHypervisor(owner);
        Consumer hypervisor2 = createHypervisor(owner);
        Consumer hypervisor3 = createHypervisor(owner);
        PageRequest pageRequest = new PageRequest().setPage(1).setPerPage(2);
        ResteasyContext.pushContext(PageRequest.class, pageRequest);

        Stream<ConsumerDTOArrayElement> results = this.ownerResource
            .getHypervisors(owner.getKey(), List.of(
                hypervisor1.getHypervisorId().getHypervisorId(),
                hypervisor2.getHypervisorId().getHypervisorId(),
                hypervisor3.getHypervisorId().getHypervisorId()
            ), null, null, null, null);

        assertThat(results).isNotNull();
        assertThat(results.toList()).hasSize(2);
    }

    private Consumer createHypervisor(Owner owner) {
        HypervisorId hypervisor = new HypervisorId()
            .setOwner(owner)
            .setHypervisorId(TestUtil.randomString("hypervisor"));
        return createConsumer(owner)
            .setHypervisorId(hypervisor);
    }

    @Test
    void setAndDeleteOwnerLogLevel() {
        Owner owner = new Owner()
            .setKey("Test Owner")
            .setKey("Test Owner")
            .setDisplayName("test");
        ownerCurator.create(owner);
        ownerResource.setLogLevel(owner.getKey(), "ALL");

        owner = ownerCurator.getByKey(owner.getKey());
        assertThat(owner.getLogLevel()).isEqualTo("ALL");

        ownerResource.deleteLogLevel(owner.getKey());
        owner = ownerCurator.getByKey(owner.getKey());
        assertThat(owner.getLogLevel()).isNull();
    }

    @Test
    void setBadLogLevel() {
        Owner owner = new Owner()
            .setKey("Test Owner")
            .setKey("Test Owner")
            .setDisplayName("test");
        ownerCurator.create(owner);
        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> ownerResource.setLogLevel(owner.getKey(), "THISLEVELISBAD"));
    }

    @Test
    void createPool() {
        Product prod = TestUtil.createProduct()
            .setNamespace(owner.getKey());
        this.createProduct(prod);

        Pool pool = TestUtil.createPool(owner, prod);
        PoolDTO poolDto = this.modelTranslator.translate(pool, PoolDTO.class);

        assertThat(poolCurator.listByOwner(owner)).hasSize(0);

        PoolDTO createdPoolDto = ownerResource.createPool(owner.getKey(), poolDto);
        assertThat(poolCurator.listByOwner(owner)).hasSize(1);
        assertThat(createdPoolDto.getId()).isNotNull();
    }

    @Test
    void createPoolRequiresExistingProduct() {
        Pool pool = TestUtil.createPool(owner);
        PoolDTO poolDto = this.modelTranslator.translate(pool, PoolDTO.class)
            .productId("invalid_product_id");

        assertThat(poolCurator.listByOwner(owner)).hasSize(0);

        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> ownerResource.createPool(owner.getKey(), poolDto));
    }

    @Test
    void createPoolIsLimitedToNamespacedProducts() {
        Product prod = this.createProduct();
        Pool pool = TestUtil.createPool(owner, prod);
        PoolDTO poolDto = this.modelTranslator.translate(pool, PoolDTO.class);

        assertThat(poolCurator.listByOwner(owner)).hasSize(0);

        assertThatExceptionOfType(ForbiddenException.class).isThrownBy(() -> ownerResource.createPool(owner.getKey(), poolDto));
    }

    @Test
    void updatePool() {
        Product prod = TestUtil.createProduct()
            .setNamespace(owner.getKey());
        this.createProduct(prod);

        Pool pool = TestUtil.createPool(owner, prod);
        pool.setSubscriptionSubKey(PRIMARY_POOL_SUB_KEY);
        PoolDTO poolDto = this.modelTranslator.translate(pool, PoolDTO.class);

        poolDto = ownerResource.createPool(owner.getKey(), poolDto);
        List<Pool> createdPools = poolCurator.listByOwner(owner);
        assertThat(createdPools).hasSize(1);
        assertThat(createdPools.get(0).getQuantity()).isEqualTo(pool.getQuantity());

        poolDto.setQuantity(10L);
        ownerResource.updatePool(owner.getKey(), poolDto);
        List<Pool> updatedPools = poolCurator.listByOwner(owner);
        assertThat(updatedPools).hasSize(1);
        assertThat(updatedPools.get(0).getQuantity().longValue()).isEqualTo(10L);
    }

    // TODO: FIXME: Apparently we don't permit updating the product on a pool? The code has comments
    // that imply this is allowed, but it looks broken. Fix the bug and uncomment this test if that
    // is intended to be a feature.

    // @Test
    // public void testUpdatePoolDisallowsChangingToProductsOutsideNamespace() {
    //     Product prod = TestUtil.createProduct()
    //         .setNamespace(owner.getKey());
    //     this.createProduct(prod);

    //     Pool pool = TestUtil.createPool(owner, prod);
    //     PoolDTO poolDto = this.modelTranslator.translate(pool, PoolDTO.class);
    //     PoolDTO createdPoolDto = this.ownerResource.createPool(owner.getKey(), poolDto);
    //     assertEquals(1, this.poolCurator.listByOwner(owner).list().size());

    //     Product globalProd = TestUtil.createProduct()
    //         .setNamespace((String) null); // global namespace
    //     this.createProduct(globalProd);

    //     ProductDTO globalProdDTO = this.modelTranslator.translate(globalProd, ProductDTO.class);
    //     poolDto.setProductId(globalProdDTO.getId());

    //     assertThrows(BadRequestException.class, () ->
    //         this.ownerResource.updatePool(owner.getKey(), createdPoolDto));

    //     Pool updated = this.poolCurator.get(createdPoolDto.getId());
    //     assertEquals(prod, updated.getProduct());
    // }

    @Test
    void createBonusPool() {
        Product prod = TestUtil.createProduct()
            .setNamespace(owner.getKey())
            .setAttribute(Product.Attributes.VIRT_LIMIT, "2");
        this.createProduct(prod);

        Pool pool = TestUtil.createPool(owner, prod);
        pool.setUpstreamPoolId("upstream-" + pool.getId());
        assertThat(poolCurator.listByOwner(owner)).hasSize(0);

        PoolDTO poolDto = this.modelTranslator.translate(pool, PoolDTO.class);
        ownerResource.createPool(owner.getKey(), poolDto);

        List<Pool> pools = poolCurator.listByOwner(owner);
        assertThat(pools).hasSize(2);
        assertThat(pools.get(0).getSubscriptionSubKey().startsWith(PRIMARY_POOL_SUB_KEY) ||
            pools.get(1).getSubscriptionSubKey().startsWith(PRIMARY_POOL_SUB_KEY)).isTrue();
        assertThat(pools.get(0).getSubscriptionSubKey().equals(DERIVED_POOL_SUB_KEY) ||
            pools.get(1).getSubscriptionSubKey().equals(DERIVED_POOL_SUB_KEY)).isTrue();
    }

    @Test
    void createBonusPoolForUpdate() {
        Product prod = TestUtil.createProduct()
            .setNamespace(owner.getKey())
            .setAttribute(Product.Attributes.VIRT_LIMIT, "3");
        this.createProduct(prod);

        Pool pool = TestUtil.createPool(owner, prod);
        pool.setUpstreamPoolId("upstream-" + pool.getId());
        pool.setSubscriptionSubKey(PRIMARY_POOL_SUB_KEY);
        PoolDTO poolDto = this.modelTranslator.translate(pool, PoolDTO.class);
        poolDto = ownerResource.createPool(owner.getKey(), poolDto);

        poolDto.setQuantity(100L);
        ownerResource.updatePool(owner.getKey(), poolDto);

        List<Pool> pools = poolCurator.listByOwner(owner);
        assertThat(pools).hasSize(2);
        assertThat(pools.get(0).getSubscriptionSubKey().startsWith(PRIMARY_POOL_SUB_KEY) ||
            pools.get(1).getSubscriptionSubKey().startsWith(PRIMARY_POOL_SUB_KEY)).isTrue();
        assertThat(pools.get(0).getSubscriptionSubKey().equals(DERIVED_POOL_SUB_KEY) ||
            pools.get(1).getSubscriptionSubKey().equals(DERIVED_POOL_SUB_KEY)).isTrue();
        assertThat(pools.get(0).getQuantity().longValue()).isEqualTo(100L);
        assertThat(pools.get(1).getQuantity().longValue()).isEqualTo(300L);
    }

    @Test
    void removePoolsForExpiredUpdate() {
        Product prod = new Product("foo", "bar")
            .setNamespace(owner.getKey())
            .setAttribute(Product.Attributes.VIRT_LIMIT, "3");
        this.createProduct(prod);

        Pool pool = TestUtil.createPool(owner, prod);
        pool.setUpstreamPoolId("upstream-" + pool.getId());
        pool.setSubscriptionSubKey(PRIMARY_POOL_SUB_KEY);
        PoolDTO poolDto = this.modelTranslator.translate(pool, PoolDTO.class);
        poolDto = ownerResource.createPool(owner.getKey(), poolDto);

        List<Pool> pools = poolCurator.listByOwner(owner);
        assertThat(pools).hasSize(2);

        poolDto.setStartDate(Util.toDateTime(new Date(System.currentTimeMillis() - 5 * 24 * 60 * 60 * 1000)));
        poolDto.setEndDate(Util.toDateTime(new Date(System.currentTimeMillis() - 3 * 24 * 60 * 60 * 1000)));
        ownerResource.updatePool(owner.getKey(), poolDto);
        pools = poolCurator.listByOwner(owner);
        assertThat(pools).hasSize(0);
    }

    @Test
    void cantUpdateBonusPool() {
        Product prod = TestUtil.createProduct()
            .setNamespace(owner.getKey())
            .setAttribute(Product.Attributes.VIRT_LIMIT, "3");
        this.createProduct(prod);

        Pool pool = TestUtil.createPool(owner, prod);
        pool.setUpstreamPoolId("upstream-" + pool.getId());
        pool.setSubscriptionSubKey(PRIMARY_POOL_SUB_KEY);
        PoolDTO poolDto = this.modelTranslator.translate(pool, PoolDTO.class);
        ownerResource.createPool(owner.getKey(), poolDto);

        List<Pool> pools = poolCurator.listByOwner(owner);

        Pool bonusPool = null;
        for (Pool p : pools) {
            if (p.getSubscriptionSubKey().contentEquals(DERIVED_POOL_SUB_KEY)) {
                bonusPool = p;
                break;
            }
        }
        assertThat(bonusPool).isNotNull();

        poolDto = this.modelTranslator.translate(bonusPool, PoolDTO.class);
        PoolDTO finalPoolDto = poolDto;
        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> ownerResource.updatePool(owner.getKey(), finalPoolDto));
    }

    @Test
    void enrichPool() {
        Product prod = TestUtil.createProduct()
            .setNamespace(owner.getKey())
            .setAttribute(Product.Attributes.VIRT_ONLY, "true")
            .setMultiplier(2L);
        this.createProduct(prod);

        Pool pool = TestUtil.createPool(owner, prod);
        pool.setQuantity(100L);
        assertThat(poolCurator.listByOwner(owner)).hasSize(0);

        PoolDTO poolDto = this.modelTranslator.translate(pool, PoolDTO.class);
        ownerResource.createPool(owner.getKey(), poolDto);
        List<Pool> pools = poolCurator.listByOwner(owner);
        assertThat(pools).hasSize(1);
        assertThat(Boolean.parseBoolean(pools.get(0).getAttributeValue(Product.Attributes.VIRT_ONLY))).isTrue();
        assertThat(pools.get(0).getQuantity().intValue()).isEqualTo(200L);
    }

    @Test
    void getAllEntitlementsForOwner() {
        PageRequest req = new PageRequest();
        req.setPage(1);
        req.setPerPage(10);

        Owner owner = this.createOwner();
        Consumer consumer = this.createConsumer(owner);
        Pool pool = this.createPool(owner, this.createProduct());
        Entitlement e = this.createEntitlement(owner, consumer, pool, null);

        List<Entitlement> entitlements = new ArrayList<>();
        entitlements.add(e);
        Page<List<Entitlement>> page = new Page<>();
        page.setPageData(entitlements);

        ResteasyContext.pushContext(PageRequest.class, req);

        List<EntitlementDTO> result = this.ownerResource
            .ownerEntitlements(owner.getKey(), null, null, null, null, null, null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getId()).isEqualTo(e.getId());
    }

    @Test
    void getEntitlementsForNonExistantOwner() {
        PageRequest req = new PageRequest();
        req.setPage(1);
        req.setPerPage(10);

        ResteasyContext.pushContext(PageRequest.class, req);

        OwnerResource resource = this.buildOwnerResource();

        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> resource.ownerEntitlements("Taylor Swift", null, null, null, null, null, null));
    }

    @Test
    void returnProductSysPurposeValuesForOwner() {
        Owner owner = TestUtil.createOwner();

        OwnerResource resource = this.buildOwnerResource();

        when(this.mockOwnerCurator.getByKey(owner.getKey()))
            .thenReturn(owner);

        Map<String, Set<String>> mockMap = new HashMap<>();
        when(this.mockPoolCurator.getSyspurposeAttributesByOwner(owner))
            .thenReturn(mockMap);

        Set<String> mockAddons = new HashSet<>();
        mockAddons.add("hello");
        mockAddons.add("world");
        mockAddons.add("earth");
        mockMap.put(SystemPurposeAttributeType.ADDONS.toString(), mockAddons);

        Set<String> mockUsage = new HashSet<>();
        mockUsage.add("production");
        mockUsage.add("production");
        mockUsage.add("development");
        mockMap.put(SystemPurposeAttributeType.USAGE.toString(), mockUsage);

        SystemPurposeAttributesDTO result = resource.getSyspurpose(owner.getKey());

        assertThat(result.getOwner()).isEqualTo(modelTranslator.translate(owner, NestedOwnerDTO.class));
        Set<String> addons = result.getSystemPurposeAttributes()
            .get(SystemPurposeAttributeType.ADDONS.toString());
        Set<String> expectedAddOns = new HashSet<>(Arrays.asList("hello", "earth", "world"));
        assertThat(addons).isEqualTo(expectedAddOns);

        Set<String> usage = result.getSystemPurposeAttributes()
            .get(SystemPurposeAttributeType.USAGE.toString());
        Set<String> expectedUsage = new HashSet<>(Arrays.asList("production", "development"));
        assertThat(usage).isEqualTo(expectedUsage);
    }

    @Test
    void returnNoProductSysPurposeValuesForOwner() {
        Owner owner = TestUtil.createOwner();
        OwnerResource resource = this.buildOwnerResource();
        when(this.mockOwnerCurator.getByKey(owner.getKey()))
            .thenReturn(owner);

        Map<String, Set<String>> mockMap = new HashMap<>();
        when(this.mockPoolCurator.getSyspurposeAttributesByOwner(owner))
            .thenReturn(mockMap);
        SystemPurposeAttributesDTO result = resource.getSyspurpose(owner.getKey());
        Map<String, Set<String>> returned = result.getSystemPurposeAttributes();
        assertThat(new HashMap<>()).containsExactlyInAnyOrderEntriesOf(returned);
    }

    @Test
    void returnProductSysPurposeValuesForNoOwnerForId() {
        OwnerResource resource = this.buildOwnerResource();
        when(this.mockOwnerCurator.getByKey(any(String.class))).thenReturn(null);
        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> resource.getSyspurpose(owner.getKey()));
    }

    @Test
    void returnProductSysPurposeValuesForNoOwnerId() {
        OwnerResource resource = this.buildOwnerResource();
        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> resource.getSyspurpose(""));
    }

    @Test
    void returnConsumerSysPurposeValuesForOwner() {
        Owner owner = TestUtil.createOwner();

        when(this.mockOwnerCurator.getByKey(owner.getKey()))
            .thenReturn(owner);

        List<String> mockRoles = new ArrayList<>();
        mockRoles.add("role1");
        mockRoles.add("role2");
        mockRoles.add("role3");

        List<String> mockUsages = new ArrayList<>();
        mockUsages.add("usage1");
        mockUsages.add("usage2");
        mockUsages.add("usage3");

        List<String> mockSLAs = new ArrayList<>();
        mockSLAs.add("sla1");
        mockSLAs.add("sla2");
        mockSLAs.add("sla3");

        List<String> mockAddons = new ArrayList<>();
        mockAddons.add("addon1");
        mockAddons.add("addon2");
        mockAddons.add("addon3");

        List<String> mockServiceType = new ArrayList<>();
        mockServiceType.add("serviceType1");
        mockServiceType.add("serviceType2");
        mockServiceType.add("serviceType3");

        when(this.mockConsumerCurator.getDistinctSyspurposeValuesByOwner(owner,
            SystemPurposeAttributeType.ROLES)).thenReturn(mockRoles);
        when(this.mockConsumerCurator.getDistinctSyspurposeValuesByOwner(owner,
            SystemPurposeAttributeType.SERVICE_LEVEL)).thenReturn(mockSLAs);
        when(this.mockConsumerCurator.getDistinctSyspurposeValuesByOwner(owner,
            SystemPurposeAttributeType.USAGE)).thenReturn(mockUsages);
        when(this.mockConsumerCurator.getDistinctSyspurposeAddonsByOwner(owner))
            .thenReturn(mockAddons);
        when(this.mockConsumerCurator.getDistinctSyspurposeValuesByOwner(owner,
            SystemPurposeAttributeType.SERVICE_TYPE)).thenReturn(mockServiceType);

        OwnerResource resource = this.buildOwnerResource();

        SystemPurposeAttributesDTO result = resource.getConsumersSyspurpose(owner.getKey());

        assertThat(result.getOwner()).isEqualTo(modelTranslator.translate(owner, NestedOwnerDTO.class));
        Set<String> addons = result.getSystemPurposeAttributes()
            .get(SystemPurposeAttributeType.ADDONS.toString());
        Set<String> expectedAddOns = new HashSet<>(Arrays.asList("addon1", "addon2", "addon3"));
        assertThat(addons).isEqualTo(expectedAddOns);

        Set<String> usage = result.getSystemPurposeAttributes()
            .get(SystemPurposeAttributeType.USAGE.toString());

        Set<String> expectedUsage = new HashSet<>(Arrays.asList("usage1", "usage2", "usage3"));
        assertThat(usage).isEqualTo(expectedUsage);

        Set<String> roles = result.getSystemPurposeAttributes()
            .get(SystemPurposeAttributeType.ROLES.toString());
        Set<String> expectedRoles = new HashSet<>(Arrays.asList("role1", "role2", "role3"));
        assertThat(roles).isEqualTo(expectedRoles);

        Set<String> serviceLevelAgreements = result.getSystemPurposeAttributes()
            .get(SystemPurposeAttributeType.SERVICE_LEVEL.toString());
        Set<String> expectedSLAs = new HashSet<>(Arrays.asList("sla1", "sla2", "sla3"));
        assertThat(serviceLevelAgreements).isEqualTo(expectedSLAs);

        Set<String> serviceType = result.getSystemPurposeAttributes()
            .get(SystemPurposeAttributeType.SERVICE_TYPE.toString());

        Set<String> expectedServiceType = Util.asSet("serviceType1",
            "serviceType2", "serviceType3");
        assertThat(serviceType).isEqualTo(expectedServiceType);
    }

    @Test
    void createOwnerSetContentAccessListAndMode() {
        String entitlementMode = ContentAccessMode.ENTITLEMENT.toDatabaseValue();
        String orgEnvMode = ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue();

        OwnerDTO changes = new OwnerDTO()
            .key("test_owner")
            .displayName("test_owner")
            .contentAccessModeList(entitlementMode + "," + orgEnvMode)
            .contentAccessMode(orgEnvMode);

        OwnerDTO output = this.ownerResource.createOwner(changes);

        assertThat(output).isNotNull();

        assertThat(output.getContentAccessModeList()).isEqualTo(entitlementMode + "," + orgEnvMode);
        assertThat(output.getContentAccessMode()).isEqualTo(orgEnvMode);
    }

    @Test
    void createOwnerSetContentAccessList() {
        String entitlementMode = ContentAccessMode.ENTITLEMENT.toDatabaseValue();
        String orgEnvMode = ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue();

        OwnerDTO changes = new OwnerDTO()
            .key("test_owner")
            .displayName("test_owner")
            .contentAccessModeList(entitlementMode + "," + orgEnvMode);

        OwnerDTO output = this.ownerResource.createOwner(changes);

        assertThat(output).isNotNull();
        assertThat(output.getContentAccessModeList()).isEqualTo(entitlementMode + "," + orgEnvMode);
        assertThat(output.getContentAccessMode()).isEqualTo(orgEnvMode);
    }

    @Test
    void createOwnerSetContentAccessModeCannotUseInvalidModeInList() {
        String entitlementMode = ContentAccessMode.ENTITLEMENT.toDatabaseValue();

        OwnerDTO changes = new OwnerDTO()
            .key("test_owner")
            .displayName("test_owner")
            .contentAccessModeList(entitlementMode + ",unsupported_mode");

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> ownerResource.createOwner(changes));
    }

    @Test
    void createOwnerSetContentAccessModeCannotUseInvalidMode() {
        String entitlementMode = ContentAccessMode.ENTITLEMENT.toDatabaseValue();
        String orgEnvMode = ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue();

        OwnerDTO changes = new OwnerDTO()
            .key("test_owner")
            .displayName("test_owner")
            .contentAccessModeList(entitlementMode)
            .contentAccessMode(orgEnvMode);

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> ownerResource.createOwner(changes));
    }

    @Test
    void createOwnerSetContentAccessModeCannotUseImpliedDefault() {
        String entitlementMode = ContentAccessMode.ENTITLEMENT.toDatabaseValue();
        String orgEnvMode = ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue();

        OwnerDTO changes = new OwnerDTO()
            .key("test_owner")
            .displayName("test_owner")
            .contentAccessModeList(entitlementMode);

        // This should fail since creation requires that we specify the values, even if those
        // values are defaults. As such, the default value of entitlement should not be allowed
        // at this point.

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> ownerResource.createOwner(changes));
    }

    @Test
    void createOwnerCanUseNonDefaultContentAccessMode() {
        String entitlementMode = ContentAccessMode.ENTITLEMENT.toDatabaseValue();

        OwnerDTO changes = new OwnerDTO()
            .key("test_owner")
            .displayName("test_owner")
            .contentAccessModeList(entitlementMode)
            .contentAccessMode(entitlementMode);

        OwnerDTO output = ownerResource.createOwner(changes);
        assertThat(output).isNotNull();
    }

    @Test
    void createOwnerCanSetNonDefaultContentAccessModeList() {
        String entitlementMode = ContentAccessMode.ENTITLEMENT.toDatabaseValue();
        String orgEnvMode = ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue();

        OwnerDTO changes = new OwnerDTO()
            .key("test_owner")
            .displayName("test_owner")
            .contentAccessModeList(entitlementMode + "," + orgEnvMode);

        OwnerDTO output = this.ownerResource.createOwner(changes);

        assertThat(output).isNotNull();

        assertThat(output.getContentAccessModeList()).isEqualTo(entitlementMode + "," + orgEnvMode);
        assertThat(output.getContentAccessMode()).isEqualTo(orgEnvMode);
    }

    @Test
    void setContentAccessModeList() {
        String entitlementMode = ContentAccessMode.ENTITLEMENT.toDatabaseValue();
        String orgEnvMode = ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue();

        Owner owner = this.ownerCurator.create(new Owner()
            .setKey("test_owner")
            .setDisplayName("test_owner")
            .setContentAccessModeList(entitlementMode)
            .setContentAccessMode(entitlementMode));

        OwnerDTO changes = new OwnerDTO()
            .contentAccessModeList(entitlementMode + "," + orgEnvMode);

        OwnerDTO output = this.ownerResource.updateOwner(owner.getKey(), changes);

        assertThat(output).isNotNull();

        assertThat(output.getContentAccessModeList()).isEqualTo(entitlementMode + "," + orgEnvMode);
        assertThat(output.getContentAccessMode()).isEqualTo(entitlementMode);
    }

    @Test
    void setContentAccessMode() {
        String entitlementMode = ContentAccessMode.ENTITLEMENT.toDatabaseValue();
        String orgEnvMode = ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue();

        Owner owner = this.ownerCurator.create(new Owner()
            .setKey("test_owner")
            .setDisplayName("test_owner")
            .setContentAccessModeList(entitlementMode + "," + orgEnvMode)
            .setContentAccessMode(entitlementMode));

        OwnerDTO changes = new OwnerDTO()
            .contentAccessMode(orgEnvMode);

        OwnerDTO output = this.ownerResource.updateOwner(owner.getKey(), changes);

        assertThat(output).isNotNull();

        assertThat(output.getContentAccessModeList()).isEqualTo(entitlementMode + "," + orgEnvMode);
        assertThat(output.getContentAccessMode()).isEqualTo(orgEnvMode);
    }

    @Test
    void setContentAccessModeListAndMode() {
        String entitlementMode = ContentAccessMode.ENTITLEMENT.toDatabaseValue();
        String orgEnvMode = ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue();

        Owner owner = this.ownerCurator.create(new Owner()
            .setKey("test_owner")
            .setDisplayName("test_owner")
            .setContentAccessModeList(entitlementMode)
            .setContentAccessMode(entitlementMode));

        OwnerDTO changes = new OwnerDTO()
            .contentAccessModeList(entitlementMode + "," + orgEnvMode)
            .contentAccessMode(orgEnvMode);

        OwnerDTO output = this.ownerResource.updateOwner(owner.getKey(), changes);

        assertThat(output).isNotNull();

        assertThat(output.getContentAccessModeList()).isEqualTo(entitlementMode + "," + orgEnvMode);
        assertThat(output.getContentAccessMode()).isEqualTo(orgEnvMode);
    }

    @Test
    void setContentAccessModeCannotUseInvalidModeInList() {
        String entitlementMode = ContentAccessMode.ENTITLEMENT.toDatabaseValue();
        String orgEnvMode = ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue();

        Owner owner = this.ownerCurator.create(new Owner()
            .setKey("test_owner")
            .setDisplayName("test_owner")
            .setContentAccessModeList(entitlementMode)
            .setContentAccessMode(entitlementMode));

        OwnerDTO changes = new OwnerDTO()
            .contentAccessModeList(entitlementMode + ",unsupported_mode");

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> ownerResource.updateOwner(owner.getKey(), changes));
    }

    @Test
    void setContentAccessModeCannotUseInvalidMode() {
        String entitlementMode = ContentAccessMode.ENTITLEMENT.toDatabaseValue();
        String orgEnvMode = ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue();

        Owner owner = this.ownerCurator.create(new Owner()
            .setKey("test_owner")
            .setDisplayName("test_owner")
            .setContentAccessModeList(entitlementMode)
            .setContentAccessMode(entitlementMode));

        OwnerDTO changes = new OwnerDTO()
            .contentAccessMode(orgEnvMode);

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> ownerResource.updateOwner(owner.getKey(), changes));
    }

    @Test
    void updateCannotChangeContentAccessModeIfNotPresentInContentAccessList() {
        String entitlementMode = ContentAccessMode.ENTITLEMENT.toDatabaseValue();
        String orgEnvMode = ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue();

        Owner owner = this.ownerCurator.create(new Owner()
            .setKey("test_owner")
            .setDisplayName("test_owner")
            .setContentAccessModeList(entitlementMode)
            .setContentAccessMode(entitlementMode));

        OwnerDTO changes = new OwnerDTO()
            .contentAccessMode(orgEnvMode);

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> ownerResource.updateOwner(owner.getKey(), changes));
    }

    @Test
    void shouldThrowWhenOwnerNotFound() {
        when(mockOwnerCurator.getOwnerContentAccess(anyString()))
            .thenThrow(OwnerNotFoundException.class);

        OwnerResource resource = this.buildOwnerResource();

        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> resource.getOwnerContentAccess("test_owner_key"));
    }

    @Test
    void usesOwnersCAModeWhenAvailable() {
        String ownerKey = "test-owner-key";
        String expectedMode = "owner-ca-mode";
        List<String> expectedModeList = Collections.singletonList(expectedMode);
        OwnerContentAccess access = new OwnerContentAccess(expectedMode, expectedMode);
        when(mockOwnerCurator.getOwnerContentAccess(ownerKey))
            .thenReturn(access);

        OwnerResource resource = this.buildOwnerResource();
        ContentAccessDTO contentAccess = resource.getOwnerContentAccess(ownerKey);

        assertThat(contentAccess.getContentAccessMode()).isEqualTo(expectedMode);
        assertThat(contentAccess.getContentAccessModeList()).containsExactlyElementsOf(expectedModeList);
    }

    @Test
    void usesDefaultWhenOwnerCANotAvailable() {
        String expectedMode = ContentAccessMode.getDefault().toDatabaseValue();
        List<String> expectedModeList = List.of(
            ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue());
        when(mockOwnerCurator.getOwnerContentAccess(anyString()))
            .thenReturn(new OwnerContentAccess(null, null));

        OwnerResource resource = this.buildOwnerResource();
        ContentAccessDTO contentAccess = resource.getOwnerContentAccess("test_owner_key");

        assertThat(contentAccess.getContentAccessMode()).isEqualTo(expectedMode);
        assertThat(contentAccess.getContentAccessModeList()).containsExactlyElementsOf(expectedModeList);
    }

    @Test
    void returns404WhenOwnerNotFound() {
        when(mockOwnerCurator.getOwnerContentAccess(anyString()))
            .thenThrow(OwnerNotFoundException.class);

        OwnerResource resource = this.buildOwnerResource();

        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> resource.getOwnerContentAccess("test_owner"));
    }

    @Test
    void refreshPoolsBadOwner() {
        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> ownerResource.refreshPools("This_key_does_not_exist", false));
    }

    @Test
    void createActivationKeyWithPoolsFailsInSCAMode() {
        Owner owner = new Owner()
            .setId("test_id")
            .setKey("test-org")
            .setContentAccessMode(ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue());

        Pool pool = new Pool();
        pool.setId("test-pool");

        doReturn(owner).when(this.mockOwnerCurator).getByKey(owner.getKey());
        doReturn(pool).when(this.mockPoolService).get(pool.getId());

        OwnerResource resource = this.buildOwnerResource();

        ActivationKey key = new ActivationKey("test-key", owner);
        key.addPool(pool, 1L);

        ActivationKeyDTO input = this.modelTranslator.translate(key, ActivationKeyDTO.class);

        BadRequestException exception = assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> resource.createActivationKey(owner.getKey(), input)).actual();

        assertThat(exception.getMessage()).contains("simple content access");
    }

    private SetConsumerEnvironmentsDTO createConsumerEnvsDTO(List<String> consumerUuids,
        List<String> envIds) {

        return new SetConsumerEnvironmentsDTO()
            .consumerUuids(consumerUuids == null ? null : new ArrayList<>(consumerUuids))
            .environmentIds(envIds == null ? null : new ArrayList<>(envIds));
    }

    @Test
    void setConsumersToEnvironmentsWithNullConsumerUuids() {
        OwnerResource ownerResource = buildOwnerResource();
        SetConsumerEnvironmentsDTO dto = createConsumerEnvsDTO(null, List.of("env-id"));

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> ownerResource.setConsumersToEnvironments("owner-key", dto));
    }

    @Test
    void setConsumersToEnvironmentsWithEmptyConsumerUuids() {
        OwnerResource ownerResource = buildOwnerResource();
        SetConsumerEnvironmentsDTO dto = createConsumerEnvsDTO(List.of(), List.of("env-id"));

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> ownerResource.setConsumersToEnvironments("owner-key", dto));
    }

    @Test
    void setConsumersToEnvironmentsWithNullEnvironmentIds() {
        OwnerResource ownerResource = buildOwnerResource();
        SetConsumerEnvironmentsDTO dto = createConsumerEnvsDTO(List.of("consumer-uuid"), null);

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> ownerResource.setConsumersToEnvironments("owner-key", dto));
    }

    @Test
    void setConsumersToEnvironmentsWithExceedingConsumerUuidsLimitSize() {
        List<String> consumerUuids = new ArrayList<>();
        for (int i = 0; i < TestConfig.BULK_SET_CONSUMER_ENV_MAX_CONSUMER_LIMIT + 1; i++) {
            consumerUuids.add("uuid-" + i);
        }
        SetConsumerEnvironmentsDTO dto = createConsumerEnvsDTO(consumerUuids, List.of("env-1"));
        OwnerResource ownerResource = buildOwnerResource();
        String ownerKey = TestUtil.randomString("owner-");
        String ownerId = TestUtil.randomString("owner-");
        Owner owner = new Owner()
            .setId(ownerId)
            .setKey(ownerKey)
            .setDisplayName(ownerId)
            .setContentAccessMode(ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue());
        doReturn(owner).when(this.mockOwnerCurator).getByKey(owner.getKey());

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> ownerResource.setConsumersToEnvironments(ownerKey, dto));
    }

    @Test
    void setConsumersToEnvironmentsWithExceedingEnvironmentIdsLimitSize() {
        List<String> envIds = new ArrayList<>();
        for (int i = 0; i < TestConfig.BULK_SET_CONSUMER_ENV_MAX_ENV_LIMIT + 1; i++) {
            envIds.add("env-id-" + i);
        }
        SetConsumerEnvironmentsDTO dto = createConsumerEnvsDTO(List.of("consumer-uuid"), envIds);
        OwnerResource ownerResource = buildOwnerResource();
        String ownerKey = TestUtil.randomString("owner-");
        String ownerId = TestUtil.randomString("owner-");
        Owner owner = new Owner()
            .setId(ownerId)
            .setKey(ownerKey)
            .setDisplayName(ownerId)
            .setContentAccessMode(ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue());
        doReturn(owner).when(this.mockOwnerCurator).getByKey(owner.getKey());

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> ownerResource.setConsumersToEnvironments(ownerKey, dto));
    }

    @Test
    void setConsumersToEnvironmentsWithNonSCAOwner() {
        String ownerKey = TestUtil.randomString("owner-");
        String ownerId = TestUtil.randomString("owner-");
        Owner owner = new Owner()
            .setId(ownerId)
            .setKey(ownerKey)
            .setDisplayName(ownerId)
            .setContentAccessMode(ContentAccessMode.ENTITLEMENT.toDatabaseValue());
        doReturn(owner).when(this.mockOwnerCurator).getByKey(owner.getKey());

        List<String> envIds = new ArrayList<>();
        envIds.add(TestUtil.randomString("env-"));

        doReturn(Set.of())
            .when(mockConsumerCurator)
            .getNonExistentConsumerUuids(eq(ownerKey), any(Collection.class));

        doReturn(Set.of())
            .when(mockEnvironmentCurator)
            .getNonExistentEnvironmentIds(eq(owner), any(Collection.class));

        String consumerUuid = TestUtil.randomString("consumer-");
        OwnerResource ownerResource = buildOwnerResource();
        SetConsumerEnvironmentsDTO dto =
            createConsumerEnvsDTO(List.of(consumerUuid), envIds);

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> ownerResource.setConsumersToEnvironments(ownerKey, dto));
    }

    @Test
    void setConsumersToEnvironmentsWithUnknownConsumerUuids() {
        String ownerKey = TestUtil.randomString("owner-");
        String ownerId = TestUtil.randomString("owner-");
        Owner owner = new Owner()
            .setId(ownerId)
            .setKey(ownerKey)
            .setDisplayName(ownerId)
            .setContentAccessMode(ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue());
        doReturn(owner).when(this.mockOwnerCurator).getByKey(owner.getKey());

        String consumerUuid = TestUtil.randomString("consumer-");

        List<String> envIds = new ArrayList<>();
        envIds.add(TestUtil.randomString("env-"));

        doReturn(Set.of(consumerUuid))
            .when(mockConsumerCurator)
            .getNonExistentConsumerUuids(eq(ownerKey), any(Collection.class));

        doReturn(Set.of())
            .when(mockEnvironmentCurator)
            .getNonExistentEnvironmentIds(eq(owner), any(Collection.class));

        OwnerResource ownerResource = buildOwnerResource();
        SetConsumerEnvironmentsDTO dto =
            createConsumerEnvsDTO(List.of(consumerUuid), envIds);

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> ownerResource.setConsumersToEnvironments(ownerKey, dto));
    }

    @Test
    void setConsumersToEnvironmentsWithUnknownEnvIds() {
        String ownerKey = TestUtil.randomString("owner-");
        String ownerId = TestUtil.randomString("owner-");
        Owner owner = new Owner()
            .setId(ownerId)
            .setKey(ownerKey)
            .setDisplayName(ownerId)
            .setContentAccessMode(ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue());
        doReturn(owner).when(this.mockOwnerCurator).getByKey(owner.getKey());

        List<String> envIds = new ArrayList<>();
        envIds.add(TestUtil.randomString("env-"));

        doReturn(Set.of())
            .when(mockConsumerCurator)
            .getNonExistentConsumerUuids(eq(ownerKey), any(Collection.class));

        doReturn(Set.of(envIds.get(0)))
            .when(mockEnvironmentCurator)
            .getNonExistentEnvironmentIds(eq(owner), any(Collection.class));

        String consumerUuid = TestUtil.randomString("consumer-");
        OwnerResource ownerResource = buildOwnerResource();
        SetConsumerEnvironmentsDTO dto =
            createConsumerEnvsDTO(List.of(consumerUuid), envIds);

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> ownerResource.setConsumersToEnvironments(ownerKey, dto));
    }

    @Test
    void setConsumersToEnvironmentsWithDuplicateEnvId() {
        String ownerKey = TestUtil.randomString("owner-");
        String ownerId = TestUtil.randomString("owner-");
        Owner owner = new Owner()
            .setId(ownerId)
            .setKey(ownerKey)
            .setDisplayName(ownerId)
            .setContentAccessMode(ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue());
        doReturn(owner).when(this.mockOwnerCurator).getByKey(owner.getKey());

        String envId = TestUtil.randomString("env-");
        List<String> envIds = new ArrayList<>();
        envIds.add(envId);
        envIds.add(envId);

        doReturn(Set.of())
            .when(mockConsumerCurator)
            .getNonExistentConsumerUuids(eq(ownerKey), any(Collection.class));

        doReturn(Set.of())
            .when(mockEnvironmentCurator)
            .getNonExistentEnvironmentIds(eq(owner), any(Collection.class));

        String consumerUuid = TestUtil.randomString("consumer-");
        OwnerResource ownerResource = buildOwnerResource();
        SetConsumerEnvironmentsDTO dto =
            createConsumerEnvsDTO(List.of(consumerUuid), envIds);

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> ownerResource.setConsumersToEnvironments(ownerKey, dto));
    }

    @Test
    void setConsumersToEnvironmentsWithNullEnvId() {
        String ownerKey = TestUtil.randomString("owner-");
        String ownerId = TestUtil.randomString("owner-");
        Owner owner = new Owner()
            .setId(ownerId)
            .setKey(ownerKey)
            .setDisplayName(ownerId)
            .setContentAccessMode(ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue());
        doReturn(owner).when(this.mockOwnerCurator).getByKey(owner.getKey());

        String envId = TestUtil.randomString("env-");
        List<String> envIds = new ArrayList<>();
        envIds.add(envId);
        envIds.add(null);

        doReturn(Set.of())
            .when(mockConsumerCurator)
            .getNonExistentConsumerUuids(eq(ownerKey), any(Collection.class));

        doReturn(Set.of())
            .when(mockEnvironmentCurator)
            .getNonExistentEnvironmentIds(eq(owner), any(Collection.class));

        String consumerUuid = TestUtil.randomString("consumer-");
        OwnerResource ownerResource = buildOwnerResource();
        SetConsumerEnvironmentsDTO dto =
            createConsumerEnvsDTO(List.of(consumerUuid), envIds);

        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> ownerResource.setConsumersToEnvironments(ownerKey, dto));
    }

    @Test
    void setConsumersToEnvironmentsWithEmptyEnvironmentIds() {
        String ownerKey = TestUtil.randomString("owner-");
        String ownerId = TestUtil.randomString("owner-");
        Owner owner = new Owner()
            .setId(ownerId)
            .setKey(ownerKey)
            .setDisplayName(ownerId)
            .setContentAccessMode(ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue());
        doReturn(owner).when(this.mockOwnerCurator).getByKey(owner.getKey());

        String consumerUuid = TestUtil.randomString("consumer-");

        doReturn(Set.of())
            .when(mockConsumerCurator)
            .getNonExistentConsumerUuids(eq(ownerKey), any(Collection.class));

        doReturn(Set.of())
            .when(mockEnvironmentCurator)
            .getNonExistentEnvironmentIds(eq(owner), any(Collection.class));

        OwnerResource ownerResource = buildOwnerResource();
        SetConsumerEnvironmentsDTO dto =
            createConsumerEnvsDTO(List.of(consumerUuid), new ArrayList<>());

        ownerResource.setConsumersToEnvironments(ownerKey, dto);

        NonNullLinkedHashSet<String> envIdsSet = new NonNullLinkedHashSet<>();
        verify(mockConsumerManager).setConsumersEnvironments(owner, List.of(consumerUuid), envIdsSet);
    }

    @Test
    void setConsumersToEnvironments() {
        String ownerKey = TestUtil.randomString("owner-");
        String ownerId = TestUtil.randomString("owner-");
        Owner owner = new Owner()
            .setId(ownerId)
            .setKey(ownerKey)
            .setDisplayName(ownerId)
            .setContentAccessMode(ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue());
        doReturn(owner).when(this.mockOwnerCurator).getByKey(owner.getKey());

        String consumerUuid = TestUtil.randomString("consumer-");

        List<String> envIds = new ArrayList<>();
        envIds.add(TestUtil.randomString("env-"));

        doReturn(Set.of())
            .when(mockConsumerCurator)
            .getNonExistentConsumerUuids(eq(ownerKey), any(Collection.class));

        doReturn(Set.of())
            .when(mockEnvironmentCurator)
            .getNonExistentEnvironmentIds(eq(owner), any(Collection.class));

        OwnerResource ownerResource = buildOwnerResource();
        SetConsumerEnvironmentsDTO dto =
            createConsumerEnvsDTO(List.of(consumerUuid), envIds);

        ownerResource.setConsumersToEnvironments(ownerKey, dto);

        NonNullLinkedHashSet<String> envIdsSet = new NonNullLinkedHashSet<>();
        envIdsSet.addAll(envIds);

        verify(mockConsumerManager).setConsumersEnvironments(owner, List.of(consumerUuid), envIdsSet);
    }

    @Test
    void setConsumersToEnvironmentsEmitsBulkEnvironmentEvents() {
        String ownerKey = TestUtil.randomString("owner-");
        String ownerId = TestUtil.randomString("owner-");
        Owner owner = new Owner()
            .setId(ownerId)
            .setKey(ownerKey)
            .setDisplayName(ownerId)
            .setContentAccessMode(ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue())
            .setAnonymous(false);
        doReturn(owner).when(this.mockOwnerCurator).getByKey(owner.getKey());

        String envId = TestUtil.randomString("env-");
        List<String> consumerUuids = List.of("consumer-1", "consumer-2", "consumer-3");

        doReturn(Set.of())
            .when(mockConsumerCurator)
            .getNonExistentConsumerUuids(eq(ownerKey), any(Collection.class));

        doReturn(Set.of())
            .when(mockEnvironmentCurator)
            .getNonExistentEnvironmentIds(eq(owner), any(Collection.class));

        Set<String> updatedConsumers = new HashSet<>(Set.of("consumer-2", "consumer-3"));
        doReturn(updatedConsumers)
            .when(mockConsumerManager)
            .setConsumersEnvironments(eq(owner), eq(consumerUuids), any(NonNullLinkedHashSet.class));

        OwnerResource ownerResource = buildOwnerResource();
        SetConsumerEnvironmentsDTO dto = createConsumerEnvsDTO(consumerUuids, List.of(envId));

        Event event = mock(Event.class);
        ArgumentCaptor<Collection<String>> eventConsumersCaptor = ArgumentCaptor.forClass(Collection.class);
        when(mockEventFactory.bulkConsumerModified(eq(owner), eventConsumersCaptor.capture()))
            .thenReturn(event);

        ownerResource.setConsumersToEnvironments(ownerKey, dto);

        List<Collection<String>> capturedBatches = eventConsumersCaptor.getAllValues();
        assertThat(capturedBatches)
            .hasSize(1);
        assertThat(capturedBatches.get(0))
            .containsExactlyInAnyOrder("consumer-2", "consumer-3");

        verify(mockEventSink).queueEvent(event);
    }

    @Test
    void setConsumersToEnvironmentsDeduplicatesEventPayload() {
        String ownerKey = TestUtil.randomString("owner-");
        String ownerId = TestUtil.randomString("owner-");
        Owner owner = new Owner()
            .setId(ownerId)
            .setKey(ownerKey)
            .setDisplayName(ownerId)
            .setContentAccessMode(ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue())
            .setAnonymous(false);
        doReturn(owner).when(this.mockOwnerCurator).getByKey(owner.getKey());

        List<String> consumerUuids =
            List.of("consumer-1", "consumer-2", "consumer-2", "consumer-3", "consumer-3");

        doReturn(Set.of())
            .when(mockConsumerCurator)
            .getNonExistentConsumerUuids(eq(ownerKey), any(Collection.class));

        doReturn(Set.of())
            .when(mockEnvironmentCurator)
            .getNonExistentEnvironmentIds(eq(owner), any(Collection.class));

        Set<String> updatedConsumers = new HashSet<>(Set.of("consumer-2", "consumer-3"));
        doReturn(updatedConsumers)
            .when(mockConsumerManager)
            .setConsumersEnvironments(eq(owner), eq(consumerUuids), any(NonNullLinkedHashSet.class));

        OwnerResource ownerResource = buildOwnerResource();
        SetConsumerEnvironmentsDTO dto =
            createConsumerEnvsDTO(consumerUuids, List.of(TestUtil.randomString("env-")));

        Event event = mock(Event.class);
        ArgumentCaptor<Collection<String>> eventConsumersCaptor = ArgumentCaptor.forClass(Collection.class);
        when(mockEventFactory.bulkConsumerModified(eq(owner), eventConsumersCaptor.capture()))
            .thenReturn(event);

        ownerResource.setConsumersToEnvironments(ownerKey, dto);

        List<Collection<String>> capturedConsumers = eventConsumersCaptor.getAllValues();
        assertThat(capturedConsumers)
            .hasSize(1);
        assertThat(capturedConsumers.get(0))
            .containsExactlyInAnyOrder("consumer-2", "consumer-3");

        verify(mockEventSink).queueEvent(event);
    }

    @Test
    void setConsumersToEnvironmentsSkipsEventsWhenNoConsumersUpdated() {
        String ownerKey = TestUtil.randomString("owner-");
        String ownerId = TestUtil.randomString("owner-");
        Owner owner = new Owner()
            .setId(ownerId)
            .setKey(ownerKey)
            .setDisplayName(ownerId)
            .setContentAccessMode(ContentAccessMode.ORG_ENVIRONMENT.toDatabaseValue())
            .setAnonymous(false);
        doReturn(owner).when(this.mockOwnerCurator).getByKey(owner.getKey());

        doReturn(Set.of())
            .when(mockConsumerCurator)
            .getNonExistentConsumerUuids(eq(ownerKey), any(Collection.class));

        doReturn(Set.of())
            .when(mockEnvironmentCurator)
            .getNonExistentEnvironmentIds(eq(owner), any(Collection.class));

        doReturn(new HashSet<>())
            .when(mockConsumerManager)
            .setConsumersEnvironments(eq(owner), any(List.class), any(NonNullLinkedHashSet.class));

        OwnerResource ownerResource = buildOwnerResource();
        SetConsumerEnvironmentsDTO dto =
            createConsumerEnvsDTO(
                List.of(TestUtil.randomString("consumer-")), List.of(TestUtil.randomString("env-")));

        ownerResource.setConsumersToEnvironments(ownerKey, dto);

        verify(mockEventFactory, never()).bulkConsumerModified(any(Owner.class), anyList());
        verify(mockEventSink, never()).queueEvent(any(Event.class));
    }

}
