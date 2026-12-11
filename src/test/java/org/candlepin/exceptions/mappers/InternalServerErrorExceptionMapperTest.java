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

import org.jboss.resteasy.spi.InternalServerErrorException;
import org.junit.jupiter.api.Test;

import jakarta.ws.rs.core.Response;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * InternalServerErrorExceptionMapperTest
 */
public class InternalServerErrorExceptionMapperTest extends
    TestExceptionMapperBase {

    @Test
    void handleISE() {
        InternalServerErrorException isee = new InternalServerErrorException("fubarred");
        InternalServerErrorExceptionMapper iseem =
            injector.getInstance(InternalServerErrorExceptionMapper.class);
        Response r = iseem.toResponse(isee);
        assertThat(r.getStatus()).isEqualTo(500);
        verifyMessage(r, rtmsg("fubarred"));
    }

    @Override
    public Class<?> getMapperClass() {
        return InternalServerErrorExceptionMapper.class;
    }
}
