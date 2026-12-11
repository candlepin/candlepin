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

import org.candlepin.auth.UserPrincipal;
import org.candlepin.config.TestConfig;
import org.candlepin.model.Owner;
import org.candlepin.test.TestUtil;

import org.jboss.resteasy.plugins.providers.atom.Entry;
import org.jboss.resteasy.plugins.providers.atom.Feed;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.xnap.commons.i18n.I18n;
import org.xnap.commons.i18n.I18nFactory;

import java.util.LinkedList;
import java.util.List;
import java.util.Locale;


class EventAdapterTest {
    private I18n i18n;

    @BeforeEach
    void init() {
        this.i18n = I18nFactory.getI18n(this.getClass(), Locale.US, I18nFactory.FALLBACK);
    }

    @Test
    void toFeed() {
        EventAdapter ea = new EventAdapterImpl(TestConfig.defaults(), i18n);
        List<Event> events = new LinkedList<>();
        events.add(mockEvent(Event.Target.CONSUMER, Event.Type.CREATED));
        events.add(mockEvent(Event.Target.ENTITLEMENT, Event.Type.DELETED));
        Feed f = ea.toFeed(events, "/test/path");
        assertThat(f).isNotNull();
        assertThat(f.getEntries()).isNotNull();
        assertThat(f.getEntries()).isNotEmpty();
        assertThat(f.getEntries()).hasSize(2);
        Entry e = f.getEntries().get(0);
        assertThat(e).isNotNull();
        assertThat(e.getTitle()).isNotNull();
        assertThat(e.getTitle()).contains("CONSUMER");
        assertThat(e.getTitle()).contains("CREATED");
        assertThat(e.getSummaryElement().getText()).contains("unit");
        assertThat(e.getSummaryElement().getText()).contains("created");
        assertThat(f.getUpdated()).isEqualTo(events.get(0).getTimestamp());
    }

    private Event mockEvent(Event.Target target, Event.Type type) {
        Owner owner = TestUtil.createOwner();
        UserPrincipal principal = TestUtil.createOwnerPrincipal(owner);
        return new Event(type, target, principal.getData());
    }

    @Test
    void nullList() {
        EventAdapter ea = new EventAdapterImpl(TestConfig.defaults(), i18n);
        Feed f = ea.toFeed(null, null);
        assertThat(f).isNotNull();
        assertThat(f.getEntries()).isNotNull();
        assertThat(f.getEntries()).isEmpty();
    }

    @Test
    void emptyList() {
        EventAdapter ea = new EventAdapterImpl(TestConfig.defaults(), i18n);
        Feed f = ea.toFeed(new LinkedList<>(), "/some/path");
        assertThat(f).isNotNull();
        assertThat(f.getEntries()).isNotNull();
        assertThat(f.getEntries()).isEmpty();
    }

}
