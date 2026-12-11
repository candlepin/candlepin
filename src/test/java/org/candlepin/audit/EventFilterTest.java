/*
 * Copyright (c) 2009 - 2023 Red Hat, Inc.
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
package org.candlepin.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.candlepin.audit.Event.Target;
import org.candlepin.audit.Event.Type;
import org.candlepin.auth.PrincipalData;
import org.candlepin.auth.UserPrincipal;
import org.candlepin.config.ConfigProperties;
import org.candlepin.config.Configuration;
import org.candlepin.model.Owner;
import org.candlepin.test.TestUtil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

class EventFilterTest {

    private PrincipalData principalData;

    @BeforeEach
    void beforeEach() {
        Owner owner = TestUtil.createOwner();
        UserPrincipal principal = TestUtil.createOwnerPrincipal(owner);
        principalData = principal.getData();
    }

    @Test
    void disabledShouldNotFilter() {
        Event event1 = new Event(Type.CREATED, Target.ENTITLEMENT, principalData);
        Event event2 = new Event(Type.MODIFIED, Target.CONSUMER, principalData);
        EventFilter filter = new EventFilter(configurationAuditDisabled());

        assertThat(filter.shouldFilter(event1)).isFalse();
        assertThat(filter.shouldFilter(event2)).isFalse();
    }

    @Test
    void filterUnknownEventPolicyDoFilter() {
        Event event = new Event(Type.MODIFIED, Target.CONSUMER, principalData);
        EventFilter filter = new EventFilter(configurationAuditEnabled());

        assertThat(filter.shouldFilter(event)).isTrue();
    }

    @Test
    void notFilterIncludes() {
        Event event = new Event(Type.CREATED, Target.ENTITLEMENT, principalData);
        EventFilter filter = new EventFilter(configurationAuditEnabled());

        assertThat(filter.shouldFilter(event)).isFalse();
    }

    @Test
    void policyDoNotFilterShouldNotFilter() {
        Event event1 = new Event(Type.CREATED, Target.ENTITLEMENT, principalData);
        Event event2 = new Event(Type.MODIFIED, Target.CONSUMER, principalData);
        EventFilter filter = new EventFilter(configurationDoNotFilter());

        assertThat(filter.shouldFilter(event1)).isFalse();
        assertThat(filter.shouldFilter(event2)).isFalse();
    }

    @Test
    void policyDoNotFilterShouldFilterExcludes() {
        Event event = new Event(Type.MODIFIED, Target.EXPORT, principalData);
        EventFilter filter = new EventFilter(configurationDoNotFilterWithExcludes());

        assertThat(filter.shouldFilter(event)).isTrue();
    }

    private Configuration configurationAuditDisabled() {
        Configuration configuration = mock(Configuration.class);

        when(configuration.getBoolean(eq(ConfigProperties.AUDIT_FILTER_ENABLED))).thenReturn(false);
        when(configuration.getString(eq(ConfigProperties.AUDIT_FILTER_DEFAULT_POLICY)))
            .thenReturn("DO_FILTER");

        return configuration;
    }

    private Configuration configurationAuditEnabled() {
        Configuration configuration = mock(Configuration.class);

        when(configuration.getBoolean(eq(ConfigProperties.AUDIT_FILTER_ENABLED))).thenReturn(true);
        when(configuration.getList(eq(ConfigProperties.AUDIT_FILTER_DO_NOT_FILTER))).thenReturn(Arrays.asList(
            "CREATED-ENTITLEMENT",
            "DELETED-ENTITLEMENT",
            "CREATED-POOL",
            "DELETED-POOL",
            "CREATED-COMPLIANCE"));
        when(configuration.getString(eq(ConfigProperties.AUDIT_FILTER_DEFAULT_POLICY)))
            .thenReturn("DO_FILTER");

        return configuration;
    }

    private Configuration configurationDoNotFilter() {
        Configuration configuration = mock(Configuration.class);

        when(configuration.getBoolean(eq(ConfigProperties.AUDIT_FILTER_ENABLED))).thenReturn(true);
        when(configuration.getList(eq(ConfigProperties.AUDIT_FILTER_DO_NOT_FILTER))).thenReturn(Arrays.asList(
            "CREATED-ENTITLEMENT",
            "DELETED-ENTITLEMENT",
            "CREATED-POOL",
            "DELETED-POOL",
            "CREATED-COMPLIANCE"));
        when(configuration.getString(eq(ConfigProperties.AUDIT_FILTER_DEFAULT_POLICY)))
            .thenReturn("DO_NOT_FILTER");

        return configuration;
    }

    private Configuration configurationDoNotFilterWithExcludes() {
        Configuration configuration = mock(Configuration.class);

        when(configuration.getBoolean(eq(ConfigProperties.AUDIT_FILTER_ENABLED))).thenReturn(true);
        when(configuration.getList(eq(ConfigProperties.AUDIT_FILTER_DO_FILTER)))
            .thenReturn(Arrays.asList("MODIFIED-EXPORT"));
        when(configuration.getString(eq(ConfigProperties.AUDIT_FILTER_DEFAULT_POLICY)))
            .thenReturn("DO_NOT_FILTER");

        return configuration;
    }

}
