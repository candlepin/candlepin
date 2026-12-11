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
import static org.mockito.Mockito.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.candlepin.auth.permissions.OwnerPermission;
import org.candlepin.auth.permissions.PermissionFactory;
import org.candlepin.exceptions.CandlepinException;
import org.candlepin.exceptions.ExceptionMessage;
import org.candlepin.exceptions.NotAuthorizedException;
import org.candlepin.exceptions.mappers.RuntimeExceptionMapper;
import org.candlepin.model.Owner;
import org.candlepin.model.User;
import org.candlepin.service.UserServiceAdapter;
import org.candlepin.service.exception.user.UserDisabledException;
import org.candlepin.service.exception.user.UserInvalidException;
import org.candlepin.service.exception.user.UserServiceException;
import org.candlepin.service.exception.user.UserUnacceptedTermsException;
import org.candlepin.service.exception.user.UserUnauthorizedException;
import org.candlepin.test.TestLogCapture;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;

import org.apache.commons.codec.binary.Base64;
import org.jboss.resteasy.specimpl.MultivaluedMapImpl;
import org.jboss.resteasy.spi.HttpRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.mockito.stubbing.Answer;
import org.xnap.commons.i18n.I18n;
import org.xnap.commons.i18n.I18nFactory;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

import jakarta.inject.Provider;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Response.Status;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BasicAuthViaUserServiceTest {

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
    private BasicAuth auth;

    @BeforeEach
    void setUp() {
        headerMap = new MultivaluedMapImpl<>();
        when(mockHeaders.getRequestHeaders()).thenReturn(headerMap);
        when(request.getHttpHeaders()).thenReturn(mockHeaders);
        when(mockHeaders.getRequestHeader(anyString())).then((Answer<List<String>>) invocation -> {
            Object[] args = invocation.getArguments();
            return headerMap.get(args[0]);
        });

        I18n i18n = I18nFactory.getI18n(getClass(), Locale.US, I18nFactory.FALLBACK);
        when(mockI18n.get()).thenReturn(i18n);

        this.auth = new BasicAuth(userService, mockI18n, mockPermissionFactory);
    }

    /**
     * No authentication header is defined.
     *
     */
    @Test
    void noAuth() {
        assertThat(this.auth.getPrincipal(request)).isNull();
    }

    /**
     * Authentication head is not BASIC
     *
     */
    @Test
    void notBasicAuth() {
        headerMap.add("Authorization", "DIGEST username=billy");
        assertThat(this.auth.getPrincipal(request)).isNull();
    }

    /**
     * The user service indicates that the given credentials are invalid
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "madison")
    void invalidUserPassword(String password) {
        if (password == null) {
            this.setUserNoPassword("billy");
        }
        else {
            this.setUserAndPassword("billy", password);
        }
        when(this.userService.validateUser("billy", password)).thenReturn(false);

        NotAuthorizedException result = assertThatExceptionOfType(NotAuthorizedException.class).isThrownBy(() -> this.auth.getPrincipal(request)).actual();

        assertThat(result.httpReturnCode()).isEqualTo(Status.UNAUTHORIZED);
        assertThat(result.getMessage()).isEqualTo("Invalid Credentials");
        assertThat(result.headers()).containsEntry("WWW-Authenticate", "Basic Realm=candlepin");
        verify(this.userService, never()).findByLogin(anyString());
    }

    /**
     * Valid credentials are given - checks if the correct principal is created.
     */
    @Test
    void correctPrincipal() {
        Owner owner = new Owner()
            .setKey("user")
            .setDisplayName("user");

        setUserAndPassword("user", "redhat");
        when(userService.validateUser("user", "redhat")).thenReturn(true);
        // TODO: test will fail, need to mock the permissions setup

        Set<OwnerPermission> permissions = new HashSet<>();
        permissions.add(new OwnerPermission(owner, Access.ALL));

        when(userService.findByLogin("user")).thenReturn(new User());

        UserPrincipal expected = new UserPrincipal("user", new ArrayList<>(permissions), false);
        assertThat(this.auth.getPrincipal(request)).isEqualTo(expected);
    }

    @Test
    void correctPrincipalColonPassword() {
        Owner owner = new Owner()
            .setKey("user")
            .setDisplayName("user");

        setUserAndPassword("user", "1:2");
        when(userService.validateUser("user", "1:2")).thenReturn(true);

        Set<OwnerPermission> permissions = new HashSet<>();
        permissions.add(new OwnerPermission(owner, Access.ALL));

        when(userService.findByLogin("user")).thenReturn(new User());

        UserPrincipal expected = new UserPrincipal("user", new ArrayList<>(permissions), false);
        assertThat(this.auth.getPrincipal(request)).isEqualTo(expected);
    }

    @Test
    void correctPrincipalNoPassword() {
        Owner owner = new Owner()
            .setKey("user")
            .setDisplayName("user");

        setUserNoPassword("user");
        when(userService.validateUser("user", null)).thenReturn(true);


        Set<OwnerPermission> permissions = new HashSet<>();
        permissions.add(new OwnerPermission(owner, Access.ALL));

        when(userService.findByLogin("user")).thenReturn(new User());

        UserPrincipal expected = new UserPrincipal("user", new ArrayList<>(permissions), false);
        assertThat(this.auth.getPrincipal(request)).isEqualTo(expected);
    }

    private static Stream<Arguments> expectedAuthenticationFailures() {
        return Stream.of(false, true).flatMap(lookup -> Stream.of(
            Arguments.of(lookup, new UserInvalidException("alice", "backend-secret"),
                "User \"alice\" is not valid.", "User \"alice\" is not valid."),
            Arguments.of(lookup, new UserDisabledException("alice", "backend-secret"),
                "The user \"alice\" has been disabled, if this is a mistake, please contact customer service.",
                "has been disabled"),
            Arguments.of(lookup, new UserUnacceptedTermsException("alice", "backend-secret"),
                "You must first accept Red Hat's Terms and conditions. Please visit https://www.redhat.com/wapps/ugc " +
                ". You may have to log out of and back into the  Customer Portal in order to see the terms.",
                "accept Red Hat's Terms and conditions"),
            Arguments.of(lookup, new UserUnauthorizedException("alice", "backend-secret"),
                "Invalid username or password. To create a login, please visit" +
                    " https://www.redhat.com/wapps/ugc/register.html", "Invalid username or password.")));
    }

    @ParameterizedTest
    @MethodSource("expectedAuthenticationFailures")
    void expectedFailuresReturnAppropriateMessages(boolean lookup, UserServiceException failure,
        String responseMessage, String logDetail) {

        setUserAndPassword("alice", "password");
        if (lookup) {
            when(userService.validateUser("alice", "password")).thenReturn(true);
            when(userService.findByLogin("alice")).thenThrow(failure);
        }
        else {
            when(userService.validateUser("alice", "password")).thenThrow(failure);
        }

        try (TestLogCapture authLogs = new TestLogCapture(BasicAuth.class);
            TestLogCapture lookupLogs = new TestLogCapture(UserAuth.class)) {

            CandlepinException result = assertThatExceptionOfType(CandlepinException.class).isThrownBy(() -> this.auth.getPrincipal(request)).actual();

            assertThat(result)
                .returns(Status.UNAUTHORIZED, CandlepinException::httpReturnCode)
                .returns(responseMessage, exception -> exception.message().getDisplayMessage())
                .satisfies(exception ->
                    assertThat(exception.headers()).containsEntry("WWW-Authenticate", "Basic Realm=candlepin"))
                .returns(false, CandlepinException::isLogException)
                .returns(null, CandlepinException::getCause);

            RuntimeExceptionMapper mapper = spy(new RuntimeExceptionMapper());
            doReturn(MediaType.APPLICATION_JSON_TYPE).when(mapper).determineBestMediaType();
            try (Response response = mapper.toResponse(result)) {
                assertThat(response.getStatus()).isEqualTo(401);
                assertThat(((ExceptionMessage) response.getEntity()).getDisplayMessage()).isEqualTo(responseMessage);
                assertThat(response.getHeaderString("WWW-Authenticate")).isEqualTo("Basic Realm=candlepin");
            }

            List<ILoggingEvent> events = Stream.concat(
                authLogs.getEvents(Level.WARN).stream(),
                lookupLogs.getEvents(Level.WARN).stream())
                .toList();
            assertThat(events)
                .singleElement()
                .satisfies(event -> {
                    assertThat(event.getLevel()).isEqualTo(Level.WARN);
                    assertThat(event.getFormattedMessage()).contains(logDetail);
                    assertThat(event.getThrowableProxy()).isNull();
                });
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = { false, true })
    void preservesAlreadyTranslatedAuthenticationFailures(boolean lookup) {
        this.setUserAndPassword("alice", "password");
        NotAuthorizedException failure = new NotAuthorizedException("Account requires attention", false);
        if (lookup) {
            when(this.userService.validateUser("alice", "password")).thenReturn(true);
            when(this.userService.findByLogin("alice")).thenThrow(failure);
        }
        else {
            when(this.userService.validateUser("alice", "password")).thenThrow(failure);
        }

        NotAuthorizedException result = assertThatExceptionOfType(NotAuthorizedException.class).isThrownBy(() -> this.auth.getPrincipal(this.request)).actual();

        assertThat(result).isSameAs(failure);
    }

    @Test
    void unexpectedCredentialValidationFailureReturnsServiceUnavailable() {
        setUserAndPassword("alice", "password");
        UserServiceException failure = new UserServiceException("unavailable");
        when(userService.validateUser("alice", "password")).thenThrow(failure);

        CandlepinException result = assertThatExceptionOfType(CandlepinException.class).isThrownBy(() -> this.auth.getPrincipal(request)).actual();

        assertThat(result.httpReturnCode()).isEqualTo(Status.SERVICE_UNAVAILABLE);
        assertThat(result.getMessage()).isEqualTo("Error contacting user service");
        assertThat(result.getCause()).isSameAs(failure);
    }

    @Test
    void retainsServiceUnavailableForUnexpectedUserLookupFailure() {
        setUserAndPassword("alice", "password");
        when(userService.validateUser("alice", "password")).thenReturn(true);
        UserServiceException failure = new UserServiceException("unavailable");
        when(userService.findByLogin("alice")).thenThrow(failure);

        CandlepinException result = assertThatExceptionOfType(CandlepinException.class).isThrownBy(() -> this.auth.getPrincipal(request)).actual();

        assertThat(result.httpReturnCode()).isEqualTo(Status.SERVICE_UNAVAILABLE);
        assertThat(result.getMessage()).isEqualTo("Error contacting user service");
        assertThat(result.getCause()).isSameAs(failure);
    }

    // TODO:  Add in owner creation/retrieval tests?

    private void setUserAndPassword(String username, String password) {
        headerMap.add("Authorization",
            "BASIC " + encodeUserAndPassword(username, password));
    }

    private void setUserNoPassword(String username) {
        headerMap.add("Authorization",
            "BASIC " + encodeUserNoPassword(username));
    }

    private String encodeUserNoPassword(String username) {
        String decoded = username;
        byte[] encoded = Base64.encodeBase64(decoded.getBytes());
        return new String(encoded);
    }

    private String encodeUserAndPassword(String username, String password) {
        String decoded = username + ":" + password;
        byte[] encoded = Base64.encodeBase64(decoded.getBytes());

        return new String(encoded);
    }
}
