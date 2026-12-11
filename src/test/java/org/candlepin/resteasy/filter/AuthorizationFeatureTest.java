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
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.candlepin.auth.SecurityHole;
import org.candlepin.auth.Verify;
import org.candlepin.model.Consumer;
import org.candlepin.resteasy.AnnotationLocator;
import org.candlepin.resteasy.MethodLocator;

import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.Module;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Method;

import jakarta.ws.rs.Path;
import jakarta.ws.rs.container.ResourceInfo;
import jakarta.ws.rs.core.FeatureContext;

@ExtendWith(MockitoExtension.class)
class AuthorizationFeatureTest {
    Injector injector;

    public static class FakeResource {
        @SecurityHole
        public void methodWithSecurityHole(String s) {

        }

        public void superAdminOnlyMethod(String s) {

        }

        public void methodWithVerify(@Verify(Consumer.class) String s) {

        }
    }

    @Path("/fake")
    public interface FakeApi {
        @Path("1")
        void methodWithSecurityHole(String s);

        @Path("2")
        void superAdminOnlyMethod(String s);

        @Path("3")
        void methodWithVerify(String s);
    }

    public static class FakeApiImpl implements FakeApi {

        @Override
        @SecurityHole
        public void methodWithSecurityHole(String s) {

        }

        @Override
        public void superAdminOnlyMethod(String s) {

        }

        @Override
        public void methodWithVerify(@Verify(Consumer.class) String s) {

        }
    }

    @Mock private VerifyAuthorizationFilter verifyFilter;
    @Mock private SuperAdminAuthorizationFilter superAdminFilter;
    @Mock private SecurityHoleAuthorizationFilter securityHoleFilter;

    @Mock private FeatureContext context;
    @Mock private ResourceInfo resourceInfo;

    private AuthorizationFeature authorizationFeature;

    @BeforeEach
    void setUp() throws Exception {
        injector = Guice.createInjector(getGuiceOverrideModule());
        MethodLocator methodLocator = new MethodLocator(injector);
        methodLocator.init();
        AnnotationLocator annotationLocator = new AnnotationLocator(methodLocator);
        this.authorizationFeature = new AuthorizationFeature(
            verifyFilter, superAdminFilter, securityHoleFilter, annotationLocator);
    }

    @Test
    void configureWithSecurityHole() throws Exception {
        Method m = FakeResource.class.getMethod("methodWithSecurityHole", String.class);

        when(resourceInfo.getResourceMethod()).thenReturn(m);
        authorizationFeature.configure(resourceInfo, context);

        verify(context).register(eq(securityHoleFilter));
    }

    @Test
    void configureWithSuperAdminMethod() throws Exception {
        Method m = FakeResource.class.getMethod("superAdminOnlyMethod", String.class);

        when(resourceInfo.getResourceMethod()).thenReturn(m);
        authorizationFeature.configure(resourceInfo, context);

        verify(context).register(eq(superAdminFilter));
    }

    @Test
    void configureWithVerifyAnnotation() throws Exception {
        Method m = FakeResource.class.getMethod("methodWithVerify", String.class);

        when(resourceInfo.getResourceMethod()).thenReturn(m);
        authorizationFeature.configure(resourceInfo, context);

        verify(context).register(eq(verifyFilter));
    }

    @Test
    void verifyIsNotSuperAdminOnly() throws Exception {
        Method m = FakeResource.class.getMethod("methodWithVerify", String.class);
        boolean isSuperAdminOnly = authorizationFeature.isSuperAdminOnly(m);

        assertThat(isSuperAdminOnly).isFalse();
    }

    @Test
    void isSuperAdminOnly() throws Exception {
        Method m = FakeResource.class.getMethod("superAdminOnlyMethod", String.class);
        boolean isSuperAdminOnly = authorizationFeature.isSuperAdminOnly(m);

        assertThat(isSuperAdminOnly).isTrue();
    }

    @Test
    void configureSpecFirstWithSecurityHole() throws Exception {
        Method m = FakeApi.class.getMethod("methodWithSecurityHole", String.class);

        when(resourceInfo.getResourceMethod()).thenReturn(m);
        authorizationFeature.configure(resourceInfo, context);

        verify(context).register(eq(securityHoleFilter));
    }

    @Test
    void configureSpecFirstWithSuperAdminMethod() throws Exception {
        Method m = FakeApi.class.getMethod("superAdminOnlyMethod", String.class);

        when(resourceInfo.getResourceMethod()).thenReturn(m);
        authorizationFeature.configure(resourceInfo, context);

        verify(context).register(eq(superAdminFilter));
    }

    @Test
    void configureSpecFirstWithVerifyAnnotation() throws Exception {
        Method m = FakeApi.class.getMethod("methodWithVerify", String.class);

        when(resourceInfo.getResourceMethod()).thenReturn(m);
        authorizationFeature.configure(resourceInfo, context);

        verify(context).register(eq(verifyFilter));
    }

    @Test
    void specFirstVerifyIsNotSuperAdminOnly() throws Exception {
        Method m = FakeApi.class.getMethod("methodWithVerify", String.class);
        boolean isSuperAdminOnly = authorizationFeature.isSuperAdminOnly(m);

        assertThat(isSuperAdminOnly).isFalse();
    }

    @Test
    void specFirstIsSuperAdminOnly() throws Exception {
        Method m = FakeApi.class.getMethod("superAdminOnlyMethod", String.class);
        boolean isSuperAdminOnly = authorizationFeature.isSuperAdminOnly(m);

        assertThat(isSuperAdminOnly).isTrue();
    }

    protected Module getGuiceOverrideModule() {
        return new AuthorizationFeatureTestModule();
    }

    private class AuthorizationFeatureTestModule extends AbstractModule {
        @Override
        protected void configure() {
            bind(FakeApiImpl.class);
            bind(FakeResource.class);
        }
    }
}
