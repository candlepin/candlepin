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
package org.candlepin.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.mock;

import org.candlepin.test.TestUtil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


class UpstreamConsumerTest {
    private UpstreamConsumer uc = null;

    @BeforeEach
    void init() {
        uc = new UpstreamConsumer("someuuid");
    }

    @Test
    void ctor() {
        Owner o = mock(Owner.class);
        ConsumerType ct = mock(ConsumerType.class);
        UpstreamConsumer luc = new UpstreamConsumer("fake name", o, ct, "someuuid");
        assertThat(luc.getUuid()).isEqualTo("someuuid");
        assertThat(luc.getName()).isEqualTo("fake name");
        assertThat(luc.getOwnerId()).isEqualTo(o.getId());
        assertThat(luc.getType()).isEqualTo(ct);
    }

    @Test
    void defaultCtor() {
        UpstreamConsumer luc = new UpstreamConsumer();
        assertThat(luc.getUuid()).isEmpty();
        assertThat(luc.getName()).isNull();
        assertThat(luc.getOwnerId()).isNull();
        assertThat(luc.getType()).isNull();
    }

    @Test
    void owner() {
        Owner o = mock(Owner.class);
        uc.setOwnerId(o.getId());
        assertThat(uc.getOwnerId()).isEqualTo(o.getId());
    }

    @Test
    void name() {
        uc.setName("fake name");
        assertThat(uc.getName()).isEqualTo("fake name");
    }

    @Test
    void id() {
        uc.setId("10");
        assertThat(uc.getId()).isEqualTo("10");
    }

    @Test
    void type() {
        ConsumerType ct = mock(ConsumerType.class);
        uc.setType(ct);
        assertThat(uc.getType()).isEqualTo(ct);
    }

    @Test
    void idCert() {
        IdentityCertificate ic = mock(IdentityCertificate.class);
        uc.setIdCert(ic);
        assertThat(uc.getIdCert()).isEqualTo(ic);
    }

    @Test
    void webUrl() {
        uc.setWebUrl("some-fake-url");
        assertThat(uc.getWebUrl()).isEqualTo("some-fake-url");
    }

    @Test
    void apiUrl() {
        uc.setApiUrl("some-fake-url");
        assertThat(uc.getApiUrl()).isEqualTo("some-fake-url");
    }

    @Test
    void cdnUrl() {
        String expectedCdnUrl = TestUtil.randomString("cdn-");
        uc.setCdnUrl(expectedCdnUrl);
        assertThat(uc.getCdnUrl()).isEqualTo(expectedCdnUrl);
    }

    @Test
    void exception() {
        Owner o = mock(Owner.class);
        ConsumerType ct = mock(ConsumerType.class);
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> new UpstreamConsumer("fake name", o, ct, null));
    }
}
