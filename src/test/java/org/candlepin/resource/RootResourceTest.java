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

import org.candlepin.config.ConfigProperties;
import org.candlepin.config.DevConfig;
import org.candlepin.config.TestConfig;
import org.candlepin.dto.api.server.v1.Link;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import jakarta.ws.rs.Path;


/**
 * RootResourceTest
 */
class RootResourceTest {

    @Path("/foo")
    public static class FooResource {

        @Path("/slash")
        public void methodWithSlash() {
        }

        @Path("noslash")
        public void methodWithoutSlash() {
        }

        @Path("trailingslash/")
        public void methodWithTrailingSlash() {
        }

        @Path("/linked")
        @RootResource.LinkedResource
        public void methodWithLinkedAnnotation() {
        }
    }

    private RootResource rootResource;

    @BeforeEach
    void setUp() {
        rootResource = new RootResource(TestConfig.defaults());
    }

    @Test
    void getMethodEntryWithSlash() throws Exception {
        Method m = FooResource.class.getMethod("methodWithSlash");
        Link result = rootResource.methodLink("hello_world", m);
        assertThat(result.getRel()).isEqualTo("hello_world");
        assertThat(result.getHref()).isEqualTo("/foo/slash");
    }

    @Test
    void getMethodEntryWithOutSlash() throws Exception {
        Method m = FooResource.class.getMethod("methodWithoutSlash");
        Link result = rootResource.methodLink("hello_world", m);
        assertThat(result.getRel()).isEqualTo("hello_world");
        assertThat(result.getHref()).isEqualTo("/foo/noslash");
    }

    @Test
    void getMethodEntryWithTrailingSlash() throws Exception {
        Method m = FooResource.class.getMethod("methodWithTrailingSlash");
        Link result = rootResource.methodLink("hello_world", m);
        assertThat(result.getRel()).isEqualTo("hello_world");
        assertThat(result.getHref()).isEqualTo("/foo/trailingslash");
    }

    @Test
    void getResourceEntry() {
        Link result = rootResource.resourceLink(FooResource.class, null);
        assertThat(result.getRel()).isEqualTo("foo");
        assertThat(result.getHref()).isEqualTo("/foo");
    }

    @Test void linkedAnnotation() throws Exception {
        Method m = FooResource.class.getMethod("methodWithLinkedAnnotation");
        Link result = rootResource.methodLink("annotated_method", m);
        assertThat(result.getRel()).isEqualTo("annotated_method");
        assertThat(result.getHref()).isEqualTo("/foo/linked");
    }

    @Test
    void includePackagesLinkWhenCombinedReportingEnabled() {
        DevConfig config = TestConfig.defaults();
        config.setProperty(ConfigProperties.COMBINED_REPORTING_ENABLED, "true");

        RootResource resource = new RootResource(config);
        assertThat(resource.createLinks())
            .isNotNull()
            .map(Link::getRel)
            .contains("packages");
    }

    @Test
    void excludePackagesLinkWhenCombinedReportingDisabled() {
        DevConfig config = TestConfig.defaults();
        config.setProperty(ConfigProperties.COMBINED_REPORTING_ENABLED, "false");

        RootResource resource = new RootResource(config);
        assertThat(resource.createLinks())
            .isNotNull()
            .map(Link::getRel)
            .doesNotContain("packages");
    }
}
