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
package org.candlepin.cache;

import static org.assertj.core.api.Assertions.assertThat;

import org.candlepin.dto.api.server.v1.StatusDTO;

import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;


class StatusCacheTest {

    @Test
    void initialGetReturnsNull() {
        StatusCache cache = new StatusCache();
        assertThat(cache.getStatus()).isNull();
    }

    @Test
    void setAndGet() {
        StatusCache cache = new StatusCache();

        StatusDTO status = new StatusDTO()
            .result(true)
            .timeUTC(OffsetDateTime.now());

        cache.setStatus(status);
        assertThat(cache.getStatus()).isEqualTo(status);
    }

    @Test
    void expiresAfter5Seconds() throws Exception {
        StatusCache cache = new StatusCache();

        StatusDTO status = new StatusDTO()
            .result(true)
            .timeUTC(OffsetDateTime.now());

        cache.setStatus(status);
        assertThat(cache.getStatus()).isEqualTo(status);
        Thread.sleep(6000L);
        assertThat(cache.getStatus()).isNull();
    }

    @Test
    void multipleInstancesShareSameStatus() {
        StatusCache cache1 = new StatusCache();
        StatusDTO status = new StatusDTO()
            .result(true)
            .timeUTC(OffsetDateTime.now());

        cache1.setStatus(status);

        StatusCache cache2 = new StatusCache();
        assertThat(cache2.getStatus()).isEqualTo(cache1.getStatus());
    }
}
