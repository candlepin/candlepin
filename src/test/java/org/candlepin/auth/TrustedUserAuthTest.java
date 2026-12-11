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
package org.candlepin.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.anyString;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.candlepin.auth.permissions.PermissionFactory;
import org.candlepin.exceptions.CandlepinException;
import org.candlepin.model.User;
import org.candlepin.service.UserServiceAdapter;
import org.candlepin.service.exception.user.UserServiceException;
import org.candlepin.service.exception.user.UserUnauthorizedException;

import org.jboss.resteasy.specimpl.MultivaluedMapImpl;
import org.jboss.resteasy.spi.HttpRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.mockito.stubbing.Answer;
import org.xnap.commons.i18n.I18n;
import org.xnap.commons.i18n.I18nFactory;

import java.util.List;
import java.util.Locale;

import jakarta.inject.Provider;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.Response.Status;

class TrustedUserAuthTest {
    private AutoCloseable mocks;

    @Mock
    private HttpRequest request;
    private MultivaluedMapImpl<String, String> headerMap;
    @Mock
    private HttpHeaders mockHeaders;
    @Mock
    private UserServiceAdapter userService;
    @Mock
    private Provider<I18n> mockI18n;
    @Mock
    private PermissionFactory mockPermissionFactory;

    private TrustedUserAuth auth;

    private static final String USERNAME = "myusername";

    @BeforeEach
    void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        headerMap = new MultivaluedMapImpl<>();
        when(mockHeaders.getRequestHeaders()).thenReturn(headerMap);
        when(mockHeaders.getRequestHeader(anyString())).then((Answer<List<String>>) invocation -> {
            Object[] args = invocation.getArguments();
            return headerMap.get(args[0]);
        });

        when(request.getHttpHeaders()).thenReturn(mockHeaders);
        I18n i18n = I18nFactory.getI18n(getClass(), Locale.US, I18nFactory.FALLBACK);
        when(mockI18n.get()).thenReturn(i18n);

        this.auth = new TrustedUserAuth(userService, mockI18n, mockPermissionFactory);
    }

    @Test
    void missingUsernameHeader() {
        Principal p = auth.getPrincipal(request);
        assertThat(p).isNull();
    }

    @Test
    void normalTrustedAuth() throws Exception {
        User u = new User(USERNAME, "pass");
        when(userService.findByLogin(eq(USERNAME))).thenReturn(u);
        headerMap.add(TrustedUserAuth.USER_HEADER, USERNAME);
        TrustedUserPrincipal p = (TrustedUserPrincipal) auth.getPrincipal(request);
        verify(userService, never()).validateUser(any(String.class), any(String.class));
        assertThat(p.hasFullAccess()).isTrue();
    }

    @Test
    void trustedAuthWithPermissionsLookup() throws Exception {
        headerMap.add(TrustedUserAuth.USER_HEADER, USERNAME);

        // Adding this header should cause the user to be loaded from the adapter:
        headerMap.add(TrustedUserAuth.LOOKUP_PERMISSIONS_HEADER, "true");

        User u = new User(USERNAME, "pass");
        when(userService.findByLogin(eq(USERNAME))).thenReturn(u);

        UserPrincipal p = (UserPrincipal) auth.getPrincipal(request);

        // This shouldn't attempt to verify a password:
        verify(userService, never()).validateUser(any(String.class), any(String.class));

        // It *should* ask for a user object which carries roles and thus, permissions:
        verify(userService).findByLogin(eq(USERNAME));

        assertThat(p.hasFullAccess()).isFalse();
        assertThat(p.getUsername()).isEqualTo(USERNAME);
    }

    @Test
    void unexpectedPermissionsLookupFailureReturnsUnauthorized() {
        this.headerMap.add(TrustedUserAuth.USER_HEADER, USERNAME);
        this.headerMap.add(TrustedUserAuth.LOOKUP_PERMISSIONS_HEADER, "true");
        UserServiceException failure = new UserServiceException("unavailable");
        when(this.userService.findByLogin(USERNAME)).thenThrow(failure);

        CandlepinException result = assertThatExceptionOfType(CandlepinException.class).isThrownBy(() -> this.auth.getPrincipal(this.request)).actual();

        assertThat(result)
            .returns(Status.UNAUTHORIZED, CandlepinException::httpReturnCode)
            .returns("Error contacting user service", CandlepinException::getMessage);
        assertThat(result.getCause()).isSameAs(failure);
    }

    @Test
    void rejectedPermissionsLookupReturnsUnauthorized() {
        this.headerMap.add(TrustedUserAuth.USER_HEADER, USERNAME);
        this.headerMap.add(TrustedUserAuth.LOOKUP_PERMISSIONS_HEADER, "true");
        when(this.userService.findByLogin(USERNAME)).thenThrow(new UserUnauthorizedException(USERNAME));

        CandlepinException result = assertThatExceptionOfType(CandlepinException.class).isThrownBy(() -> this.auth.getPrincipal(this.request)).actual();

        assertThat(result.httpReturnCode()).isEqualTo(Status.UNAUTHORIZED);
        assertThat(result.getMessage()).isEqualTo("Invalid username or password. To create a login, please visit " +
            "https://www.redhat.com/wapps/ugc/register.html");
    }

    @AfterEach
    void tearDown() throws Exception {
        mocks.close();
    }
}
