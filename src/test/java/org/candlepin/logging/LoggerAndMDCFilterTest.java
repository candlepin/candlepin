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
package org.candlepin.logging;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.core.spi.FilterReply;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;


class LoggerAndMDCFilterTest {

    private LoggerAndMDCFilter filter;
    private LoggerContext context;

    @BeforeEach
    void setUp() throws Exception {
        context = new LoggerContext();
        context.start();
        filter = new LoggerAndMDCFilter();
        filter.setContext(context);

        filter.setKey("foo");
        filter.setTopLogger("org.candlepin");

        filter.setOnMatch(FilterReply.ACCEPT.toString());
        filter.setOnMismatch(FilterReply.DENY.toString());

        filter.start();
    }

    @AfterEach
    void tearDown() throws Exception {
        MDC.clear();
    }

    @Test
    void decideWithUnStartedFilter() {
        filter = new LoggerAndMDCFilter();
        filter.setContext(context);
        Logger logger = context.getLogger("org.candlepin.foo");
        assertThat(filter.decide(null, logger, Level.DEBUG, null, null, null)).isEqualTo(FilterReply.NEUTRAL);
    }

    @Test
    void decideWithNoKey() {
        Logger logger = context.getLogger("org.candlepin.foo");

        // The MDC doesn't have the key, so we'll return neutral
        assertThat(filter.decide(null, logger, Level.DEBUG, null, null, null)).isEqualTo(FilterReply.NEUTRAL);
    }

    @Test
    void decideWithKey() {
        Logger logger = context.getLogger("org.candlepin.foo");
        MDC.put("foo", "ALL");

        assertThat(filter.decide(null, logger, Level.DEBUG, null, null, null)).isEqualTo(FilterReply.ACCEPT);
    }

    @Test
    void decideWithLevelTooHigh() {
        Logger logger = context.getLogger("org.candlepin.foo");
        MDC.put("foo", "NONE");

        assertThat(filter.decide(null, logger, Level.DEBUG, null, null, null)).isEqualTo(FilterReply.DENY);
    }

    @Test
    void decideWithWrongTopLogger() {
        Logger logger = context.getLogger("org.someoneelse.foo");
        MDC.put("foo", "ALL");

        assertThat(filter.decide(null, logger, Level.DEBUG, null, null, null)).isEqualTo(FilterReply.DENY);
    }

    @Test
    void start() {
        filter = new LoggerAndMDCFilter();
        filter.setContext(context);
        filter.start();
        assertThat(filter.isStarted()).isFalse();

        filter.setTopLogger("org.candlepin");
        filter.start();
        assertThat(filter.isStarted()).isFalse();

        filter.setKey("foo");
        filter.start();
        assertThat(filter.isStarted()).isTrue();
    }
}
