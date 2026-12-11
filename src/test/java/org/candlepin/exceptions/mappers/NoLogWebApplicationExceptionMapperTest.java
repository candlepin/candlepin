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
package org.candlepin.exceptions.mappers;

import org.jboss.resteasy.spi.NoLogWebApplicationException;
import org.junit.jupiter.api.Test;

import jakarta.ws.rs.core.Response;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * NoLogWebApplicationExceptionMapperTest
 */
public class NoLogWebApplicationExceptionMapperTest extends
    TestExceptionMapperBase {

    @Test
    void handleNoLogWebAppExc() {
        NoLogWebApplicationException isee = new NoLogWebApplicationException(400);
        NoLogWebApplicationExceptionMapper iseem =
            injector.getInstance(NoLogWebApplicationExceptionMapper.class);
        Response r = iseem.toResponse(isee);
        assertThat(r.getStatus()).isEqualTo(400);
        verifyMessage(r, rtmsg(""));
    }

    @Override
    public Class<?> getMapperClass() {
        return NoLogWebApplicationExceptionMapper.class;
    }
}
