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
package org.candlepin.policy.js;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import org.candlepin.model.Rules;
import org.candlepin.model.Rules.RulesSourceEnum;
import org.candlepin.model.RulesCurator;

import com.google.inject.Provider;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.Date;


class JsRunnerProviderTest {
    private AutoCloseable mocks;
    @Mock
    private Provider<JsRunnerRequestCache> cacheProvider;
    @Mock
    private RulesCurator rulesCurator;
    @Mock
    private JsRunnerRequestCache mockedCache;
    @Mock
    private Rules rules;
    private Date time1;
    private JsRunnerProvider provider;

    @BeforeEach
    void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        time1 = new Date();
        when(rulesCurator.getUpdated()).thenReturn(time1);
        when(rulesCurator.getRules()).thenReturn(rules);
        when(rules.getRules()).thenReturn("");
        when(rules.getRulesSource()).thenReturn(RulesSourceEnum.DATABASE);
        provider = new JsRunnerProvider(rulesCurator, cacheProvider);
    }

    @Test
    void valueGetsCachedMockedTest() {
        when(cacheProvider.get()).thenReturn(mockedCache);
        when(mockedCache.getUpdated()).thenReturn(null).thenReturn(time1);
        provider.get();
        verify(mockedCache).getUpdated();
        verify(mockedCache).setUpdated(time1);
        provider.get();
        verify(mockedCache, times(2)).getUpdated();
        verifyNoMoreInteractions(mockedCache);
    }

    /**
     * The rules curator is hit once during the initialization, but
     * then subsequent calls to provider.get() will not hit it anymore
     */
    @Test
    void rulesCuratorIsNotHitMultipleTimes() {
        when(cacheProvider.get()).thenReturn(new JsRunnerRequestCache());
        provider.get();
        provider.get();
        provider.get();
        provider.get();
        provider.get();
        verify(rulesCurator, times(2)).getUpdated();
    }

    @Test
    void cacheInvalidationOnNewRequest() {
        when(cacheProvider.get()).thenReturn(new JsRunnerRequestCache());
        provider.get();
        provider.get();
        provider.get();
        JsRunnerRequestCache newCache = new JsRunnerRequestCache();
        when(cacheProvider.get()).thenReturn(newCache);
        assertThat(newCache.getUpdated()).isNull();
        provider.get();
        assertThat(newCache.getUpdated()).isEqualTo(time1);
        provider.get();
        verify(rulesCurator, times(3)).getUpdated();
    }

    @AfterEach
    void tearDown() throws Exception {
        mocks.close();
    }

}
