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
package org.candlepin.resteasy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import org.candlepin.resource.OwnerResource;

import org.jboss.resteasy.core.ResteasyContext;
import org.jboss.resteasy.plugins.providers.multipart.MultipartInput;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.Produces;


@ExtendWith(MockitoExtension.class)
class ResourceLocatorMapTest {

    @BeforeEach
    void setUp() throws Exception {
        ResteasyContext.clearContextData();
    }

    /**
     * We are using an actual class and method here
     *  Creating it as test data is an unneeded extra step
     */
    @Test
    void isAnnotationPresentInInterface() {
        Method m = null;
        assertDoesNotThrow(() -> {
            m = OwnerResource.class.getMethod("getUpstreamConsumers", String.class);
        }, "test tries to use non-existent method");
        assertThat(ResourceLocatorMap.isAnnotationPresentInInterface(m, Consumes.class)).isFalse();
        assertThat(ResourceLocatorMap.isAnnotationPresentInInterface(m, Produces.class)).isTrue();
    }

    /**
     * We are using an actual class and method here
     *  Creating it as test data is an unneeded extra step
     */
    @Test
    void getConsumesMediaTypesFromMethod() {
        Method m = null;
        assertDoesNotThrow(() -> {
            m = OwnerResource.class.getMethod("importManifestAsync",
                String.class, List.class, MultipartInput.class);
        }, "test tries to use non-existent method");
        List<String> expected = new ArrayList<>();
        expected.addAll(Arrays.asList("multipart/form-data"));
        assertThat(expected).containsExactlyElementsOf(ResourceLocatorMap.getConsumesMediaTypesFromMethod(m));
    }
}
