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
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

import org.candlepin.config.ConfigProperties;
import org.candlepin.config.DevConfig;
import org.candlepin.config.TestConfig;
import org.candlepin.exceptions.BadRequestException;
import org.candlepin.guice.I18nProvider;
import org.candlepin.paging.PageRequest;

import org.jboss.resteasy.core.ResteasyContext;
import org.jboss.resteasy.mock.MockHttpRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.xnap.commons.i18n.I18n;

import java.net.URISyntaxException;

import jakarta.inject.Provider;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.container.ContainerRequestContext;


/**
 * PageRequestFilterTest
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PageRequestFilterTest {

    private DevConfig config;
    private Provider<I18n> i18nProvider;

    @BeforeEach
    void setUp() {
        this.config = TestConfig.defaults();

        HttpServletRequest mockServletRequest = mock(HttpServletRequest.class);
        this.i18nProvider = new I18nProvider(() -> mockServletRequest);
    }

    private PageRequestFilter buildPageRequestFilter() {
        return new PageRequestFilter(this.config, this.i18nProvider);
    }

    private ContainerRequestContext mockRequestContext(String method, String uri) throws URISyntaxException {
        MockHttpRequest mockRequest = MockHttpRequest.create(method, uri);

        ContainerRequestContext mockRequestContext = mock(ContainerRequestContext.class);
        doReturn(mockRequest.getUri()).when(mockRequestContext).getUriInfo();

        return mockRequestContext;
    }

    @Test
    void noAnything() throws Exception {
        ContainerRequestContext mockRequestContext = this.mockRequestContext("GET",
            "http://localhost/candlepin/status");

        PageRequestFilter interceptor = this.buildPageRequestFilter();
        interceptor.filter(mockRequestContext);

        PageRequest p = ResteasyContext.getContextData(PageRequest.class);
        assertThat(p).isNull();
    }

    @Test
    void bothLimitAndPage() throws Exception {
        ContainerRequestContext mockRequestContext = this.mockRequestContext("GET",
            "http://localhost/candlepin/status?per_page=10&page=4");

        PageRequestFilter interceptor = this.buildPageRequestFilter();
        interceptor.filter(mockRequestContext);

        PageRequest p = ResteasyContext.getContextData(PageRequest.class);
        assertThat(p.getPerPage()).isEqualTo(Integer.valueOf(10));
        assertThat(p.getPage()).isEqualTo(Integer.valueOf(4));
        assertThat(p.getOrder()).isEqualTo(PageRequest.DEFAULT_ORDER);
        assertThat(p.getSortBy()).isNull();
    }

    @Test
    void noLimitButPage() throws Exception {
        int defaultPageSize = 15;
        this.config.setProperty(ConfigProperties.PAGING_DEFAULT_PAGE_SIZE, String.valueOf(defaultPageSize));

        ContainerRequestContext mockRequestContext = this.mockRequestContext("GET",
            "http://localhost/candlepin/status?page=5");

        PageRequestFilter interceptor = this.buildPageRequestFilter();
        interceptor.filter(mockRequestContext);

        PageRequest p = ResteasyContext.getContextData(PageRequest.class);
        assertThat(p.getPerPage()).isEqualTo(defaultPageSize);
        assertThat(p.getPage()).isEqualTo(Integer.valueOf(5));
        assertThat(p.getOrder()).isEqualTo(PageRequest.DEFAULT_ORDER);
        assertThat(p.getSortBy()).isNull();
    }

    @Test
    void limitButNoPage() throws Exception {
        ContainerRequestContext mockRequestContext = this.mockRequestContext("GET",
            "http://localhost/candlepin/status?per_page=10");

        PageRequestFilter interceptor = this.buildPageRequestFilter();
        interceptor.filter(mockRequestContext);

        PageRequest p = ResteasyContext.getContextData(PageRequest.class);
        assertThat(p.getPerPage()).isEqualTo(Integer.valueOf(10));
        assertThat(p.getPage()).isEqualTo(PageRequest.DEFAULT_PAGE);
        assertThat(p.getOrder()).isEqualTo(PageRequest.DEFAULT_ORDER);
        assertThat(p.getSortBy()).isNull();
    }

    @Test
    void badIntegerValue() throws Exception {
        ContainerRequestContext mockRequestContext = this.mockRequestContext("GET",
            "http://localhost/candlepin/status?page=foo&per_page=456");

        PageRequestFilter interceptor = this.buildPageRequestFilter();
        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> interceptor.filter(mockRequestContext));
    }

    @Test
    void doesNotAllowPageZero() throws Exception {
        ContainerRequestContext mockRequestContext = this.mockRequestContext("GET",
            "http://localhost/candlepin/status?page=0&per_page=456");

        PageRequestFilter interceptor = this.buildPageRequestFilter();
        assertThatExceptionOfType(BadRequestException.class).isThrownBy(() -> interceptor.filter(mockRequestContext));
    }

    @Test
    void noPagingIfJustOrderAndSortBy() throws Exception {
        ContainerRequestContext mockRequestContext = this.mockRequestContext("GET",
            "http://localhost/candlepin/status?order=asc&sort_by=id");

        PageRequestFilter interceptor = this.buildPageRequestFilter();
        interceptor.filter(mockRequestContext);

        PageRequest p = ResteasyContext.getContextData(PageRequest.class);
        assertThat(p.isPaging()).isFalse();
        assertThat(p.getOrder()).isEqualTo(PageRequest.Order.ASCENDING);
        assertThat(p.getSortBy()).isEqualTo("id");
    }

    @Test
    void usesDefaultOrderIfNoOrderProvided() throws Exception {
        ContainerRequestContext mockRequestContext = this.mockRequestContext("GET",
            "http://localhost/candlepin/status?sort_by=id");

        PageRequestFilter interceptor = this.buildPageRequestFilter();
        interceptor.filter(mockRequestContext);

        PageRequest p = ResteasyContext.getContextData(PageRequest.class);
        assertThat(p.isPaging()).isFalse();
        assertThat(p.getOrder()).isEqualTo(PageRequest.DEFAULT_ORDER);
        assertThat(p.getSortBy()).isEqualTo("id");
    }

    @Test
    void descendingOrder() throws Exception {
        ContainerRequestContext mockRequestContext = this.mockRequestContext("GET",
            "http://localhost/candlepin/status?order=descending&sort_by=id");

        PageRequestFilter interceptor = this.buildPageRequestFilter();
        interceptor.filter(mockRequestContext);

        PageRequest p = ResteasyContext.getContextData(PageRequest.class);
        assertThat(p.isPaging()).isFalse();
        assertThat(p.getOrder()).isEqualTo(PageRequest.Order.DESCENDING);
        assertThat(p.getSortBy()).isEqualTo("id");
    }

    @Test
    void filterEnforcesMaxPageSize() throws Exception {
        ContainerRequestContext mockRequestContext = this.mockRequestContext("GET",
            "http://localhost/candlepin/status?per_page=35");

        this.config.setProperty(ConfigProperties.PAGING_MAX_PAGE_SIZE, "30");

        PageRequestFilter interceptor = this.buildPageRequestFilter();
        BadRequestException exception = assertThatExceptionOfType(BadRequestException.class).isThrownBy(() ->
            interceptor.filter(mockRequestContext)).actual();

        String errmsg = exception.getMessage();
        assertThat(errmsg)
                .contains("page size cannot exceed");
    }

    @Test
    void filterAllowsMaxPageSize() throws Exception {
        int maxPageSize = this.config.getInt(ConfigProperties.PAGING_MAX_PAGE_SIZE);

        ContainerRequestContext mockRequestContext = this.mockRequestContext("GET",
            "http://localhost/candlepin/status?per_page=" + maxPageSize);

        PageRequestFilter interceptor = this.buildPageRequestFilter();
        interceptor.filter(mockRequestContext);

        PageRequest pageRequest = ResteasyContext.getContextData(PageRequest.class);
        assertThat(pageRequest).isNotNull();
        assertThat(pageRequest.getPerPage()).isEqualTo(maxPageSize);
    }

}
