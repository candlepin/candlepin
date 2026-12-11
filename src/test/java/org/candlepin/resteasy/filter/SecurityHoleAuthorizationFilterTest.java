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

package org.candlepin.resteasy.filter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.candlepin.auth.ActivationKeyPrincipal;
import org.candlepin.auth.AnonymousCloudConsumerPrincipal;
import org.candlepin.auth.CloudConsumerPrincipal;
import org.candlepin.auth.ConsumerPrincipal;
import org.candlepin.auth.Principal;
import org.candlepin.dto.api.server.v1.CloudRegistrationDTO;
import org.candlepin.dto.api.server.v1.ConsumerDTO;
import org.candlepin.exceptions.ForbiddenException;
import org.candlepin.exceptions.TooManyRequestsException;
import org.candlepin.junit.GuiceExtension;
import org.candlepin.model.AnonymousCloudConsumer;
import org.candlepin.model.Consumer;
import org.candlepin.model.Owner;
import org.candlepin.model.OwnerCurator;
import org.candlepin.model.PoolCurator;
import org.candlepin.resource.CloudRegistrationResource;
import org.candlepin.resource.ConsumerResource;
import org.candlepin.resteasy.AnnotationLocator;
import org.candlepin.resteasy.MethodLocator;
import org.candlepin.service.CloudRegistrationAdapter;
import org.candlepin.service.exception.cloudregistration.OrgForCloudAccountNotCreatedYetException;
import org.candlepin.service.exception.cloudregistration.OrgForCloudAccountNotEntitledYetException;
import org.candlepin.test.TestUtil;

import com.google.inject.Injector;

import org.jboss.resteasy.core.ResteasyContext;
import org.jboss.resteasy.core.interception.jaxrs.PostMatchContainerRequestContext;
import org.jboss.resteasy.mock.MockHttpRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.xnap.commons.i18n.I18n;
import org.xnap.commons.i18n.I18nFactory;

import java.lang.reflect.Method;
import java.net.URISyntaxException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ResourceInfo;
import jakarta.ws.rs.core.SecurityContext;

@ExtendWith({MockitoExtension.class, GuiceExtension.class})
@MockitoSettings(strictness = Strictness.LENIENT)
public class SecurityHoleAuthorizationFilterTest {

    @Mock
    private OwnerCurator mockOwnerCurator;
    @Mock
    private PoolCurator mockPoolCurator;
    @Mock
    private CloudRegistrationAdapter mockCloudAdapter;
    @Mock
    private SecurityContext mockSecurityContext;
    @Mock
    private ResourceInfo mockResourceInfo;
    private I18n i18n;

    private MockHttpRequest mockReq;
    private SecurityHoleAuthorizationFilter interceptor;

    @BeforeEach
    void setUp() throws URISyntaxException, NoSuchMethodException {
        Injector injector = GuiceExtension.getInjector();
        this.i18n = I18nFactory.getI18n(getClass(), Locale.US, I18nFactory.FALLBACK);

        MethodLocator methodLocator = new MethodLocator(injector);
        methodLocator.init();

        AnnotationLocator annotationLocator = new AnnotationLocator(methodLocator);
        interceptor = new SecurityHoleAuthorizationFilter(() -> this.i18n, annotationLocator,
            mockOwnerCurator, mockPoolCurator, mockCloudAdapter);
    }

    @AfterEach
    void tearDown() {
        ResteasyContext.clearContextData();
    }

    @Test
    void runFilterWithAnonymousCloudConsumerPrincipalAndOrgNotCreated() {
        setupAnonymousCloudConsumerPrincipal();
        when(mockCloudAdapter.checkCloudAccountOrgIsReady(anyString(), any(), anyString())).thenReturn(
            "owner_key");
        when(mockOwnerCurator.existsByKey(anyString())).thenReturn(false);

        ContainerRequestContext requestOpenToActivationKeyAndCloudPrincipals = requestOpenToActivationKeyAndCloudPrincipals();

        TooManyRequestsException thrown = assertThatExceptionOfType(TooManyRequestsException.class).isThrownBy(() ->
            interceptor.runFilter(requestOpenToActivationKeyAndCloudPrincipals)).actual();
        assertRetryAfterHeader(SecurityHoleAuthorizationFilter.ORG_NOT_CREATED_IN_CANDLEPIN, thrown);
    }

    @Test
    void runFilterWithAnonymousCloudConsumerPrincipalAndOrgDoesNotHavePools() {
        setupAnonymousCloudConsumerPrincipal();
        when(mockOwnerCurator.existsByKey(anyString())).thenReturn(true);
        when(mockCloudAdapter.checkCloudAccountOrgIsReady(anyString(), any(), anyString())).thenReturn(
            "owner_key");
        when(mockPoolCurator.hasPoolsForProducts(anyString(), any())).thenReturn(false);

        ContainerRequestContext requestOpenToActivationKeyAndCloudPrincipals = requestOpenToActivationKeyAndCloudPrincipals();

        TooManyRequestsException thrown = assertThatExceptionOfType(TooManyRequestsException.class).isThrownBy(() ->
            interceptor.runFilter(requestOpenToActivationKeyAndCloudPrincipals)).actual();
        assertRetryAfterHeader(SecurityHoleAuthorizationFilter.ORG_DOES_NOT_HAVE_POOLS, thrown);
    }

    @Test
    void runFilterWithAnonymousCloudConsumerPrincipalAndOrgDoesNotExistAtAll() {
        setupAnonymousCloudConsumerPrincipal();
        when(mockOwnerCurator.existsByKey(anyString())).thenReturn(true);
        when(mockCloudAdapter.checkCloudAccountOrgIsReady(anyString(), any(), anyString())).thenThrow(
            OrgForCloudAccountNotCreatedYetException.class);

        ContainerRequestContext requestOpenToActivationKeyAndCloudPrincipals = requestOpenToActivationKeyAndCloudPrincipals();

        TooManyRequestsException thrown = assertThatExceptionOfType(TooManyRequestsException.class).isThrownBy(() ->
            interceptor.runFilter(requestOpenToActivationKeyAndCloudPrincipals)).actual();
        assertRetryAfterHeader(SecurityHoleAuthorizationFilter.ORG_DOES_NOT_EXIST_AT_ALL, thrown);
    }

    @Test
    void runFilterWithAnonymousCloudConsumerPrincipalAndCloudAccountNotEntitledYet() {
        setupAnonymousCloudConsumerPrincipal();
        when(mockOwnerCurator.existsByKey(anyString())).thenReturn(true);
        when(mockCloudAdapter.checkCloudAccountOrgIsReady(anyString(), any(), anyString())).thenThrow(
            OrgForCloudAccountNotEntitledYetException.class);

        TooManyRequestsException thrown = assertThatExceptionOfType(TooManyRequestsException.class).isThrownBy(() -> interceptor.runFilter(requestOpenToActivationKeyAndCloudPrincipals())).actual();
        assertRetryAfterHeader(SecurityHoleAuthorizationFilter.ORG_IS_NOT_ENTITLED, thrown);
    }

    @Test
    void runFilterWithAnonymousCloudConsumerPrincipalThatShouldPass() {
        setupAnonymousCloudConsumerPrincipal();
        when(mockOwnerCurator.existsByKey(anyString())).thenReturn(true);
        when(mockCloudAdapter.checkCloudAccountOrgIsReady(anyString(), any(), anyString())).thenReturn(
            "owner_key");
        when(mockPoolCurator.hasPoolsForProducts(anyString(), any())).thenReturn(true);

        interceptor.runFilter(requestOpenToActivationKeyAndCloudPrincipals());
    }

    @Test
    void runFilterWithCloudConsumerPrincipalThatShouldPass() {
        setupCloudConsumerPrincipal();
        interceptor.runFilter(requestOpenToActivationKeyAndCloudPrincipals());
    }

    @Test
    void runFilterWithActivationKeyPrincipalThatShouldPass() {
        setupActivationKeyPrincipal();
        interceptor.runFilter(requestOpenToActivationKeyAndCloudPrincipals());
    }

    @Test
    void runFilterWithConsumerPrincipalThatShouldPass() {
        setupConsumerPrincipal();
        interceptor.runFilter(requestOpenToConsumerPrincipal());
    }

    @ParameterizedTest
    @MethodSource("principals")
    void shouldForbidAccessWithoutSecurityHole(Principal principal) {
        when(mockSecurityContext.getUserPrincipal()).thenReturn(principal);

        assertThatThrownBy(() -> interceptor.runFilter(requestClosedToSpecificPrincipals()))
            .isInstanceOf(ForbiddenException.class);
    }

    public static Stream<Arguments> principals() {
        return Stream.of(
            Arguments.of(new ActivationKeyPrincipal("keys")),
            Arguments.of(new AnonymousCloudConsumerPrincipal(mock(AnonymousCloudConsumer.class))),
            Arguments.of(new CloudConsumerPrincipal(new Owner())),
            Arguments.of(new ConsumerPrincipal(mock(Consumer.class), mock(Owner.class)))
        );
    }

    private void setupAnonymousCloudConsumerPrincipal() {
        AnonymousCloudConsumer anonymousCloudConsumer = new AnonymousCloudConsumer()
            .setCloudAccountId("account-id")
            .setCloudOfferingId("offering-id")
            .setCloudProviderShortName(TestUtil.randomString())
            .setProductIds(List.of("product-1"));
        AnonymousCloudConsumerPrincipal principal = new AnonymousCloudConsumerPrincipal(
            anonymousCloudConsumer);
        when(mockSecurityContext.getUserPrincipal()).thenReturn(principal);
    }

    private void setupCloudConsumerPrincipal() {
        Owner mockOwner = mock(Owner.class);
        CloudConsumerPrincipal principal = new CloudConsumerPrincipal(mockOwner, "random-name");
        when(mockSecurityContext.getUserPrincipal()).thenReturn(principal);
    }

    private void setupActivationKeyPrincipal() {
        ActivationKeyPrincipal principal = new ActivationKeyPrincipal("key1,key2");
        when(mockSecurityContext.getUserPrincipal()).thenReturn(principal);
    }

    private void setupConsumerPrincipal() {
        ConsumerPrincipal principal = new ConsumerPrincipal(mock(Consumer.class), mock(Owner.class));
        when(mockSecurityContext.getUserPrincipal()).thenReturn(principal);
    }

    private void assertRetryAfterHeader(int expectedTime, TooManyRequestsException exception) {
        assertThat(exception.getRetryAfterTime()).isEqualTo(expectedTime);
    }

    /**
     * Creates a request to an endpoint with @SecurityHole that is OPEN to {@link ActivationKeyPrincipal},
     * {@link CloudConsumerPrincipal} and {@link AnonymousCloudConsumerPrincipal}.
     *
     * @return mocked request
     */
    private ContainerRequestContext requestOpenToActivationKeyAndCloudPrincipals() {
        try {
            Class clazz = ConsumerResource.class;
            when(mockResourceInfo.getResourceClass()).thenReturn(clazz);

            mockReq = MockHttpRequest.create("POST", "http://localhost/candlepin/consumers");
            Method method = ConsumerResource.class.getMethod("createConsumer", ConsumerDTO.class,
                String.class, String.class, String.class, Boolean.class);
            when(mockResourceInfo.getResourceMethod()).thenReturn(method);

            ResteasyContext.pushContext(ResourceInfo.class, this.mockResourceInfo);
            ResteasyContext.pushContext(SecurityContext.class, this.mockSecurityContext);

            return new PostMatchContainerRequestContext(mockReq, null);
        }
        catch (URISyntaxException | NoSuchMethodException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * Creates a request to an endpoint with @SecurityHole that is OPEN to {@link ConsumerPrincipal}.
     *
     * @return mocked request
     */
    private ContainerRequestContext requestOpenToConsumerPrincipal() {
        try {
            Class clazz = ConsumerResource.class;
            when(mockResourceInfo.getResourceClass()).thenReturn(clazz);

            mockReq = MockHttpRequest.create("POST", "http://localhost/candlepin/fakeurl");
            Method method = ConsumerResource.class.getMethod("getComplianceStatus", String.class, OffsetDateTime.class);
            when(mockResourceInfo.getResourceMethod()).thenReturn(method);

            ResteasyContext.pushContext(ResourceInfo.class, this.mockResourceInfo);
            ResteasyContext.pushContext(SecurityContext.class, this.mockSecurityContext);

            return new PostMatchContainerRequestContext(mockReq, null);
        }
        catch (URISyntaxException | NoSuchMethodException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * Creates a request to an endpoint with @SecurityHole that is CLOSED to {@link ActivationKeyPrincipal},
     * {@link CloudConsumerPrincipal}, {@link AnonymousCloudConsumerPrincipal} and {@link ConsumerPrincipal}.
     *
     * @return mocked request
     */
    private ContainerRequestContext requestClosedToSpecificPrincipals() {
        try {
            Class clazz = CloudRegistrationResource.class;

            when(mockResourceInfo.getResourceClass()).thenReturn(clazz);

            mockReq = MockHttpRequest.create("POST", "http://localhost/candlepin/consumers");
            Method method = CloudRegistrationResource.class
                .getMethod("cloudAuthorize", CloudRegistrationDTO.class, Integer.class);
            when(mockResourceInfo.getResourceMethod()).thenReturn(method);

            ResteasyContext.pushContext(ResourceInfo.class, this.mockResourceInfo);
            ResteasyContext.pushContext(SecurityContext.class, this.mockSecurityContext);

            return new PostMatchContainerRequestContext(mockReq, null);
        }
        catch (URISyntaxException | NoSuchMethodException e) {
            throw new RuntimeException(e);
        }
    }
}
