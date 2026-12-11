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
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.candlepin.config.Configuration;
import org.candlepin.config.DevConfig;
import org.candlepin.config.TestConfig;
import org.candlepin.paging.Page;
import org.candlepin.paging.PageRequest;

import org.apache.commons.lang3.StringUtils;
import org.jboss.resteasy.core.ResteasyContext;
import org.jboss.resteasy.mock.MockHttpRequest;
import org.jboss.resteasy.specimpl.MultivaluedMapImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.net.URI;
import java.util.Map;

import jakarta.servlet.ServletContext;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.core.MultivaluedMap;
import jakarta.ws.rs.core.UriBuilder;

@ExtendWith(MockitoExtension.class)
class LinkHeaderResponseFilterTest {

    @Mock
    private Configuration config;
    @Mock
    private Page<Object> page;
    @Mock
    private PageRequest pageRequest;
    @Mock
    private ContainerRequestContext mockRequestContext;
    @Mock
    private ContainerResponseContext mockResponseContext;
    @Mock
    private ServletContext mockServletContext;

    private MockHttpRequest mockReq;
    private String apiUrlPrefixKey;

    @BeforeEach
    void setUp() throws Exception {
        this.apiUrlPrefixKey = "test_prefix_key";
        ResteasyContext.pushContext(ServletContext.class, mockServletContext);
    }

    @AfterEach
    void tearDown() {
        ResteasyContext.clearContextData();
    }

    @Test
    void buildBaseUrlWithConfigPropertyEmpty() throws Exception {
        when(config.getString(this.apiUrlPrefixKey)).thenReturn("");

        mockReq = MockHttpRequest.get("https://example.com/candlepin");
        when(mockRequestContext.getUriInfo()).thenReturn(mockReq.getUri());
        LinkHeaderResponseFilter interceptor = new LinkHeaderResponseFilter(config, apiUrlPrefixKey);

        UriBuilder builder = interceptor.buildBaseUrl(mockRequestContext);
        assertThat(builder.build()).hasToString("https://example.com/candlepin");
    }


    @Test
    void buildBaseUrlWithNoConfigProperty() throws Exception {
        mockReq = MockHttpRequest.get("https://example.com/candlepin");
        when(mockRequestContext.getUriInfo()).thenReturn(mockReq.getUri());
        LinkHeaderResponseFilter interceptor = new LinkHeaderResponseFilter(config, apiUrlPrefixKey);

        UriBuilder builder = interceptor.buildBaseUrl(mockRequestContext);
        assertThat(builder.build()).hasToString("https://example.com/candlepin");
    }

    @Test
    void buildBaseUrlWithConfigDefault() throws Exception {
        when(mockServletContext.getContextPath()).thenReturn("/candlepin");
        mockReq = MockHttpRequest.get("https://example.com/candlepin/resource?baz=qu%3Dux");
        when(mockRequestContext.getUriInfo()).thenReturn(mockReq.getUri());
        DevConfig config = TestConfig.custom(Map.of(
            "test_prefix_key", "localhost:8443/candlepin"
        ));

        LinkHeaderResponseFilter interceptorWithDefault =
            new LinkHeaderResponseFilter(config, this.apiUrlPrefixKey);

        UriBuilder builder = interceptorWithDefault.buildBaseUrl(mockRequestContext);
        assertThat(builder.build()).hasToString("https://localhost:8443/candlepin/resource");
    }

    @Test
    void buildBaseUrlWithNoSchemeProvided() throws Exception {
        when(mockServletContext.getContextPath()).thenReturn("/candlepin");
        when(config.getString(this.apiUrlPrefixKey)).thenReturn(
            "localhost:8443/candlepin");

        mockReq = MockHttpRequest.get("https://example.com/candlepin/resource?baz=qu%3Dux");
        when(mockRequestContext.getUriInfo()).thenReturn(mockReq.getUri());
        LinkHeaderResponseFilter interceptor = new LinkHeaderResponseFilter(config, apiUrlPrefixKey);

        UriBuilder builder = interceptor.buildBaseUrl(mockRequestContext);
        assertThat(builder.build()).hasToString("https://localhost:8443/candlepin/resource");
    }

    @Test
    void buildBaseUrlWithBadConfigReturnsNull() throws Exception {
        when(config.getString(this.apiUrlPrefixKey)).thenReturn("localhost:8443/subscriptions");

        mockReq = MockHttpRequest.get("https://example.com/candlepin");
        when(mockRequestContext.getUriInfo()).thenReturn(mockReq.getUri());

        when(mockServletContext.getContextPath()).thenReturn("/subscriptions");
        LinkHeaderResponseFilter interceptor = new LinkHeaderResponseFilter(config, apiUrlPrefixKey);

        interceptor = new LinkHeaderResponseFilter(config, apiUrlPrefixKey);

        UriBuilder builder = interceptor.buildBaseUrl(mockRequestContext);
        assertThat(builder).isNull();
    }

    @Test
    void addsUnchangingQueryParameters() {
        MultivaluedMap<String, String> map = new MultivaluedMapImpl<>();
        map.add("baz", "qu=ux");
        UriBuilder bu = UriBuilder.fromUri("https://localhost:8443/candlepin/resource");
        LinkHeaderResponseFilter interceptor = new LinkHeaderResponseFilter(config, apiUrlPrefixKey);

        URI returned = interceptor.addUnchangingQueryParams(bu, map).build();
        assertThat(returned).isEqualTo(URI.create("https://localhost:8443/candlepin/resource?baz=qu%3Dux"));
    }

    @Test
    void doesNotAddChangingQueryParameters() {
        MultivaluedMap<String, String> map = new MultivaluedMapImpl<>();
        map.add("page", "10");
        UriBuilder bu = UriBuilder.fromUri("https://localhost:8443/candlepin/resource");
        LinkHeaderResponseFilter interceptor = new LinkHeaderResponseFilter(config, apiUrlPrefixKey);

        URI returned = interceptor.addUnchangingQueryParams(bu, map).build();
        assertThat(returned).isEqualTo(URI.create("https://localhost:8443/candlepin/resource"));
    }

    @Test
    void doesNotAddAnythingWhenNoQueryParameters() {
        UriBuilder bu = UriBuilder.fromUri("https://localhost:8443/candlepin/resource");
        LinkHeaderResponseFilter interceptor = new LinkHeaderResponseFilter(config, apiUrlPrefixKey);

        URI returned = interceptor.addUnchangingQueryParams(bu, null).build();
        assertThat(returned).isEqualTo(URI.create("https://localhost:8443/candlepin/resource"));
    }

    @Test
    void buildPageLink() {
        UriBuilder bu = UriBuilder.fromUri("https://localhost:8443/candlepin/resource");
        LinkHeaderResponseFilter interceptor = new LinkHeaderResponseFilter(config, apiUrlPrefixKey);

        assertThat(interceptor.buildPageLink(bu, 5)).isEqualTo("https://localhost:8443/candlepin/resource?page=5");
    }

    @Test
    void getPrevPage() {
        Page<Object> p = new Page<>();
        p.setMaxRecords(55);

        PageRequest pr = new PageRequest();
        p.setPageRequest(pr);

        pr.setPerPage(10);
        pr.setPage(3);
        LinkHeaderResponseFilter interceptor = new LinkHeaderResponseFilter(config, apiUrlPrefixKey);

        assertThat(interceptor.getPrevPage(p)).isEqualTo(Integer.valueOf(2));
    }

    @Test
    void getPrevPageWhenOnFirstPage() {
        Page<Object> p = new Page<>();
        p.setMaxRecords(55);

        PageRequest pr = new PageRequest();
        p.setPageRequest(pr);

        pr.setPerPage(10);
        pr.setPage(1);
        LinkHeaderResponseFilter interceptor = new LinkHeaderResponseFilter(config, apiUrlPrefixKey);

        assertThat(interceptor.getPrevPage(p)).isNull();
    }

    @Test
    void getNextPage() {
        Page<Object> p = new Page<>();
        p.setMaxRecords(55);

        PageRequest pr = new PageRequest();
        p.setPageRequest(pr);

        pr.setPerPage(10);
        pr.setPage(3);
        LinkHeaderResponseFilter interceptor = new LinkHeaderResponseFilter(config, apiUrlPrefixKey);

        assertThat(interceptor.getNextPage(p)).isEqualTo(Integer.valueOf(4));
    }

    @Test
    void getNextPageWhenNoNextAvailable() {
        Page<Object> p = new Page<>();
        p.setMaxRecords(55);

        PageRequest pr = new PageRequest();
        p.setPageRequest(pr);

        pr.setPerPage(10);
        pr.setPage(6);
        LinkHeaderResponseFilter interceptor = new LinkHeaderResponseFilter(config, apiUrlPrefixKey);

        assertThat(interceptor.getNextPage(p)).isNull();
    }

    @Test
    void getLastPage() {
        Page<Object> p = new Page<>();
        p.setMaxRecords(55);

        PageRequest pr = new PageRequest();
        p.setPageRequest(pr);

        pr.setPerPage(10);
        pr.setPage(1);
        LinkHeaderResponseFilter interceptor = new LinkHeaderResponseFilter(config, apiUrlPrefixKey);

        assertThat(interceptor.getLastPage(p)).isEqualTo(Integer.valueOf(6));
    }

    @Test
    void getLastPageWhenMaxRecordsLessThanLimit() {
        Page<Object> p = new Page<>();
        p.setMaxRecords(8);

        PageRequest pr = new PageRequest();
        p.setPageRequest(pr);

        pr.setPerPage(10);
        pr.setPage(1);
        LinkHeaderResponseFilter interceptor = new LinkHeaderResponseFilter(config, apiUrlPrefixKey);

        assertThat(interceptor.getLastPage(p)).isEqualTo(Integer.valueOf(1));
    }

    @Test
    void getLastPageWhenEvenlyDivisible() {
        Page<Object> p = new Page<>();
        p.setMaxRecords(10);

        PageRequest pr = new PageRequest();
        p.setPageRequest(pr);

        pr.setPerPage(10);
        pr.setPage(1);
        LinkHeaderResponseFilter interceptor = new LinkHeaderResponseFilter(config, apiUrlPrefixKey);

        assertThat(interceptor.getLastPage(p)).isEqualTo(Integer.valueOf(1));
    }

    @Test
    void pagesWithOutOfBoundsInitialPage() {
        Page<Object> p = new Page<>();
        p.setMaxRecords(8);

        PageRequest pr = new PageRequest();
        p.setPageRequest(pr);

        pr.setPerPage(10);
        pr.setPage(2);
        LinkHeaderResponseFilter interceptor = new LinkHeaderResponseFilter(config, apiUrlPrefixKey);

        assertThat(interceptor.getPrevPage(p)).isNull();
        assertThat(interceptor.getNextPage(p)).isNull();
        assertThat(interceptor.getLastPage(p)).isEqualTo(Integer.valueOf(1));
    }

    @Test
    void postProcessWithNullPage() {
        LinkHeaderResponseFilter interceptor = new LinkHeaderResponseFilter(config, apiUrlPrefixKey);
        // Should just not throw an exception
        interceptor.filter(mockRequestContext, mockResponseContext);
    }

    @Test
    void postProcessWithNullPageRequest() {
        ResteasyContext.pushContext(Page.class, page);
        when(page.getPageRequest()).thenReturn(null);
        LinkHeaderResponseFilter interceptor = new LinkHeaderResponseFilter(config, apiUrlPrefixKey);

        interceptor.filter(mockRequestContext, mockResponseContext);

        verify(page).getPageRequest();
    }

    @Test
    void postProcessWithNonPagingPresentation() {
        when(page.getPageRequest()).thenReturn(pageRequest);
        when(pageRequest.isPaging()).thenReturn(false);
        ResteasyContext.pushContext(Page.class, page);
        LinkHeaderResponseFilter interceptor = new LinkHeaderResponseFilter(config, apiUrlPrefixKey);

        interceptor.filter(mockRequestContext, mockResponseContext);

        verify(page, times(2)).getPageRequest();
        verify(pageRequest).isPaging();
    }

    @Test
    void postProcessWithPaging() throws Exception {
        when(page.getPageRequest()).thenReturn(pageRequest);
        when(page.getMaxRecords()).thenReturn(15);
        when(pageRequest.isPaging()).thenReturn(true);
        when(pageRequest.getPage()).thenReturn(2);
        when(pageRequest.getPerPage()).thenReturn(5);

        MultivaluedMap<String, Object> map = new MultivaluedMapImpl<>();

        ResteasyContext.pushContext(Page.class, page);

        mockReq = MockHttpRequest.create("GET",
            new URI("/candlepin/resource?order=asc&page=1&per_page=10"),
            new URI("https://example.com"));
        when(mockRequestContext.getUriInfo()).thenReturn(mockReq.getUri());

        when(mockResponseContext.getHeaders()).thenReturn(map);
        LinkHeaderResponseFilter interceptor = new LinkHeaderResponseFilter(config, apiUrlPrefixKey);

        interceptor.filter(mockRequestContext, mockResponseContext);
        String header = (String) map.getFirst(LinkHeaderResponseFilter.LINK_HEADER);

        // It would be a bit much to parse the entire header, so let's just make
        // sure that we have first, last, next, and prev links.
        assertThat(header)
                .contains("rel=\"first\"")
                .contains("rel=\"last\"")
                .contains("rel=\"next\"")
                .contains("rel=\"prev\"");

        // Make sure that the page variable is only contained 4 times (once for each URI)
        assertThat(StringUtils.countMatches(header, "&page=")).isEqualTo(4);
    }

    @Test
    void postProcessWithPagingAndCustomURIBuilding() throws Exception {
        when(page.getPageRequest()).thenReturn(pageRequest);
        when(page.getMaxRecords()).thenReturn(15);
        when(pageRequest.isPaging()).thenReturn(true);
        when(pageRequest.getPage()).thenReturn(2);
        when(pageRequest.getPerPage()).thenReturn(5);

        // We're going to take the path of building the URI ourselves.
        when(config.getString(this.apiUrlPrefixKey)).thenReturn("localhost:8443/candlepin");
        when(mockServletContext.getContextPath()).thenReturn("/candlepin");

        MultivaluedMap<String, Object> map = new MultivaluedMapImpl<>();

        ResteasyContext.pushContext(Page.class, page);

        mockReq = MockHttpRequest.create("GET",
            new URI("/candlepin/resource?order=asc&page=2&per_page=10"),
            new URI("https://localhost:8443"));
        when(mockRequestContext.getUriInfo()).thenReturn(mockReq.getUri());

        when(mockResponseContext.getHeaders()).thenReturn(map);
        LinkHeaderResponseFilter interceptor = new LinkHeaderResponseFilter(config, apiUrlPrefixKey);

        interceptor.filter(mockRequestContext, mockResponseContext);
        String header = (String) map.getFirst(LinkHeaderResponseFilter.LINK_HEADER);

        // It would be a bit much to parse the entire header, so let's just make
        // sure that we have first, last, next, and prev links.
        assertThat(header)
                .contains("rel=\"first\"")
                .contains("rel=\"last\"")
                .contains("rel=\"next\"")
                .contains("rel=\"prev\"");

        // Make sure that the page variable is only contained 4 times (once for each URI)
        assertThat(StringUtils.countMatches(header, "&page=")).isEqualTo(4);
    }
}
