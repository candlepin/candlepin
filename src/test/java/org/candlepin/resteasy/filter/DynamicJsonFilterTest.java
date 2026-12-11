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
import static org.mockito.Mockito.when;

import org.candlepin.jackson.DynamicFilterData;

import org.jboss.resteasy.core.ResteasyContext;
import org.jboss.resteasy.mock.MockHttpRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.net.URI;
import java.util.Arrays;

import jakarta.ws.rs.container.ContainerRequestContext;


/**
 * DynamicJsonFilterTest
 */
@ExtendWith(MockitoExtension.class)
class DynamicJsonFilterTest {

    @Mock private MockHttpRequest mockReq;
    @Mock private ContainerRequestContext mockRequestContext;

    private DynamicJsonFilter interceptor;

    @BeforeEach
    void init() {
        this.interceptor = new DynamicJsonFilter();
        ResteasyContext.popContextData(DynamicFilterData.class);
    }

    @AfterEach
    void tearDown() {
        ResteasyContext.clearContextData();
    }

    @Test
    void noFilters() throws Exception {
        mockReq = MockHttpRequest.create("GET",
            new URI("/candlepin/status"),
            new URI("http://localhost"));
        when(mockRequestContext.getUriInfo()).thenReturn(mockReq.getUri());

        interceptor.filter(mockRequestContext);

        DynamicFilterData filterData = ResteasyContext.getContextData(DynamicFilterData.class);
        assertThat(filterData).isNull();
    }

    @Test
    void simpleBlocklist() throws Exception {
        mockReq = MockHttpRequest.create("GET",
            new URI("/candlepin/status?exclude=a2"),
            new URI("http://localhost"));
        when(mockRequestContext.getUriInfo()).thenReturn(mockReq.getUri());

        interceptor.filter(mockRequestContext);

        DynamicFilterData filterData = ResteasyContext.getContextData(DynamicFilterData.class);
        assertThat(filterData).isNotNull();

        assertThat(filterData.isAttributeExcluded("a1")).isFalse();
        assertThat(filterData.isAttributeExcluded("a1.c1")).isFalse();
        assertThat(filterData.isAttributeExcluded("a1.c2")).isFalse();
        assertThat(filterData.isAttributeExcluded("a2")).isTrue();
        assertThat(filterData.isAttributeExcluded("a2.c1")).isTrue();
        assertThat(filterData.isAttributeExcluded("a2.c2")).isTrue();
        assertThat(filterData.isAttributeExcluded("a3")).isFalse();
        assertThat(filterData.isAttributeExcluded("a3.c1")).isFalse();
        assertThat(filterData.isAttributeExcluded("a3.c2")).isFalse();

        assertThat(filterData.isAttributeExcluded(Arrays.asList("a1"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a1", "c1"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a1", "c2"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a2"))).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a2", "c1"))).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a2", "c2"))).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a3"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a3", "c1"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a3", "c2"))).isFalse();
    }

    @Test
    void simpleMultiBlocklist() throws Exception {
        mockReq = MockHttpRequest.create("GET",
            new URI("/candlepin/status?exclude=a2&exclude=a3"),
            new URI("http://localhost"));
        when(mockRequestContext.getUriInfo()).thenReturn(mockReq.getUri());

        interceptor.filter(mockRequestContext);

        DynamicFilterData filterData = ResteasyContext.getContextData(DynamicFilterData.class);
        assertThat(filterData).isNotNull();

        assertThat(filterData.isAttributeExcluded("a1")).isFalse();
        assertThat(filterData.isAttributeExcluded("a1.c1")).isFalse();
        assertThat(filterData.isAttributeExcluded("a1.c2")).isFalse();
        assertThat(filterData.isAttributeExcluded("a2")).isTrue();
        assertThat(filterData.isAttributeExcluded("a2.c1")).isTrue();
        assertThat(filterData.isAttributeExcluded("a2.c2")).isTrue();
        assertThat(filterData.isAttributeExcluded("a3")).isTrue();
        assertThat(filterData.isAttributeExcluded("a3.c1")).isTrue();
        assertThat(filterData.isAttributeExcluded("a3.c2")).isTrue();

        assertThat(filterData.isAttributeExcluded(Arrays.asList("a1"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a1", "c1"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a1", "c2"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a2"))).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a2", "c1"))).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a2", "c2"))).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a3"))).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a3", "c1"))).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a3", "c2"))).isTrue();
    }

    @Test
    void nestedAttributeBlocklist() throws Exception {
        mockReq = MockHttpRequest.create("GET",
            new URI("/candlepin/status?exclude=a2&exclude=a3.c1"),
            new URI("http://localhost"));
        when(mockRequestContext.getUriInfo()).thenReturn(mockReq.getUri());

        interceptor.filter(mockRequestContext);

        DynamicFilterData filterData = ResteasyContext.getContextData(DynamicFilterData.class);
        assertThat(filterData).isNotNull();

        assertThat(filterData.isAttributeExcluded("a1")).isFalse();
        assertThat(filterData.isAttributeExcluded("a1.c1")).isFalse();
        assertThat(filterData.isAttributeExcluded("a1.c2")).isFalse();
        assertThat(filterData.isAttributeExcluded("a2")).isTrue();
        assertThat(filterData.isAttributeExcluded("a2.c1")).isTrue();
        assertThat(filterData.isAttributeExcluded("a2.c2")).isTrue();
        assertThat(filterData.isAttributeExcluded("a3")).isFalse();
        assertThat(filterData.isAttributeExcluded("a3.c1")).isTrue();
        assertThat(filterData.isAttributeExcluded("a3.c2")).isFalse();

        assertThat(filterData.isAttributeExcluded(Arrays.asList("a1"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a1", "c1"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a1", "c2"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a2"))).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a2", "c1"))).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a2", "c2"))).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a3"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a3", "c1"))).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a3", "c2"))).isFalse();
    }

    @Test
    void simpleAllowlist() throws Exception {
        mockReq = MockHttpRequest.create("GET",
            new URI("/candlepin/status?include=a2"),
            new URI("http://localhost"));
        when(mockRequestContext.getUriInfo()).thenReturn(mockReq.getUri());

        interceptor.filter(mockRequestContext);

        DynamicFilterData filterData = ResteasyContext.getContextData(DynamicFilterData.class);
        assertThat(filterData).isNotNull();

        assertThat(filterData.isAttributeExcluded("a1")).isTrue();
        assertThat(filterData.isAttributeExcluded("a1.c1")).isTrue();
        assertThat(filterData.isAttributeExcluded("a1.c2")).isTrue();
        assertThat(filterData.isAttributeExcluded("a2")).isFalse();
        assertThat(filterData.isAttributeExcluded("a2.c1")).isFalse();
        assertThat(filterData.isAttributeExcluded("a2.c2")).isFalse();
        assertThat(filterData.isAttributeExcluded("a3")).isTrue();
        assertThat(filterData.isAttributeExcluded("a3.c1")).isTrue();
        assertThat(filterData.isAttributeExcluded("a3.c2")).isTrue();

        assertThat(filterData.isAttributeExcluded(Arrays.asList("a1"))).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a1", "c1"))).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a1", "c2"))).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a2"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a2", "c1"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a2", "c2"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a3"))).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a3", "c1"))).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a3", "c2"))).isTrue();
    }

    @Test
    void simpleMultiAllowlist() throws Exception {
        mockReq = MockHttpRequest.create("GET",
            new URI("/candlepin/status?include=a1&include=a3"),
            new URI("http://localhost"));
        when(mockRequestContext.getUriInfo()).thenReturn(mockReq.getUri());

        interceptor.filter(mockRequestContext);

        DynamicFilterData filterData = ResteasyContext.getContextData(DynamicFilterData.class);
        assertThat(filterData).isNotNull();

        assertThat(filterData.isAttributeExcluded("a1")).isFalse();
        assertThat(filterData.isAttributeExcluded("a1.c1")).isFalse();
        assertThat(filterData.isAttributeExcluded("a1.c2")).isFalse();
        assertThat(filterData.isAttributeExcluded("a2")).isTrue();
        assertThat(filterData.isAttributeExcluded("a2.c1")).isTrue();
        assertThat(filterData.isAttributeExcluded("a2.c2")).isTrue();
        assertThat(filterData.isAttributeExcluded("a3")).isFalse();
        assertThat(filterData.isAttributeExcluded("a3.c1")).isFalse();
        assertThat(filterData.isAttributeExcluded("a3.c2")).isFalse();

        assertThat(filterData.isAttributeExcluded(Arrays.asList("a1"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a1", "c1"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a1", "c2"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a2"))).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a2", "c1"))).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a2", "c2"))).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a3"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a3", "c1"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a3", "c2"))).isFalse();
    }

    @Test
    void nestedAttributeAllowlist() throws Exception {
        mockReq = MockHttpRequest.create("GET",
            new URI("/candlepin/status?include=a2&include=a3.c1"),
            new URI("http://localhost"));
        when(mockRequestContext.getUriInfo()).thenReturn(mockReq.getUri());

        interceptor.filter(mockRequestContext);

        DynamicFilterData filterData = ResteasyContext.getContextData(DynamicFilterData.class);
        assertThat(filterData).isNotNull();

        assertThat(filterData.isAttributeExcluded("a1")).isTrue();
        assertThat(filterData.isAttributeExcluded("a1.c1")).isTrue();
        assertThat(filterData.isAttributeExcluded("a1.c2")).isTrue();
        assertThat(filterData.isAttributeExcluded("a2")).isFalse();
        assertThat(filterData.isAttributeExcluded("a2.c1")).isFalse();
        assertThat(filterData.isAttributeExcluded("a2.c2")).isFalse();
        assertThat(filterData.isAttributeExcluded("a3")).isFalse();
        assertThat(filterData.isAttributeExcluded("a3.c1")).isFalse();
        assertThat(filterData.isAttributeExcluded("a3.c2")).isTrue();

        assertThat(filterData.isAttributeExcluded(Arrays.asList("a1"))).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a1", "c1"))).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a1", "c2"))).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a2"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a2", "c1"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a2", "c2"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a3"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a3", "c1"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a3", "c2"))).isTrue();
    }

    @Test
    void includesWithExcludes() throws Exception {
        mockReq = MockHttpRequest.create("GET",
            new URI("/candlepin/status?include=a.b1&exclude=a.b1.c2&exclude=a.b2&include=a.b2.d2"),
            new URI("http://localhost"));
        when(mockRequestContext.getUriInfo()).thenReturn(mockReq.getUri());

        interceptor.filter(mockRequestContext);

        DynamicFilterData filterData = ResteasyContext.getContextData(DynamicFilterData.class);
        assertThat(filterData).isNotNull();

        // a: { b1: { c1, c2, c3 }, b2: { d1, d2, d3 } }

        assertThat(filterData.isAttributeExcluded("a")).isFalse();
        assertThat(filterData.isAttributeExcluded("a.b1")).isFalse();
        assertThat(filterData.isAttributeExcluded("a.b1.c1")).isFalse();
        assertThat(filterData.isAttributeExcluded("a.b1.c2")).isTrue();
        assertThat(filterData.isAttributeExcluded("a.b1.c3")).isFalse();
        assertThat(filterData.isAttributeExcluded("a.b2")).isFalse();
        assertThat(filterData.isAttributeExcluded("a.b2.d1")).isTrue();
        assertThat(filterData.isAttributeExcluded("a.b2.d2")).isFalse();
        assertThat(filterData.isAttributeExcluded("a.b2.d3")).isTrue();

        assertThat(filterData.isAttributeExcluded(Arrays.asList("a"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a", "b1"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a", "b1", "c1"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a", "b1", "c2"))).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a", "b1", "c3"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a", "b2"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a", "b2", "d1"))).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a", "b2", "d2"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a", "b2", "d3"))).isTrue();
    }

    @Test
    void includesWithExcludesUsingAllowlist() throws Exception {
        mockReq = MockHttpRequest.create("GET",
            new URI("/candlepin/status?include=a.b1&exclude=a.b1.c2&include=a.b2.d2&filtermode=allowlist"),
            new URI("http://localhost"));
        when(mockRequestContext.getUriInfo()).thenReturn(mockReq.getUri());

        interceptor.filter(mockRequestContext);

        DynamicFilterData filterData = ResteasyContext.getContextData(DynamicFilterData.class);
        assertThat(filterData).isNotNull();

        // a: { b1: { c1, c2, c3 }, b2: { d1, d2, d3 } }

        assertThat(filterData.isAttributeExcluded("a")).isFalse();
        assertThat(filterData.isAttributeExcluded("a.b1")).isFalse();
        assertThat(filterData.isAttributeExcluded("a.b1.c1")).isFalse();
        assertThat(filterData.isAttributeExcluded("a.b1.c2")).isTrue();
        assertThat(filterData.isAttributeExcluded("a.b1.c3")).isFalse();
        assertThat(filterData.isAttributeExcluded("a.b2")).isFalse();
        assertThat(filterData.isAttributeExcluded("a.b2.d1")).isTrue();
        assertThat(filterData.isAttributeExcluded("a.b2.d2")).isFalse();
        assertThat(filterData.isAttributeExcluded("a.b2.d3")).isTrue();

        assertThat(filterData.isAttributeExcluded(Arrays.asList("a"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a", "b1"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a", "b1", "c1"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a", "b1", "c2"))).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a", "b1", "c3"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a", "b2"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a", "b2", "d1"))).isTrue();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a", "b2", "d2"))).isFalse();
        assertThat(filterData.isAttributeExcluded(Arrays.asList("a", "b2", "d3"))).isTrue();
    }
}
