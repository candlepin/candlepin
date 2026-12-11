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

import org.junit.jupiter.api.Test;

import jakarta.ws.rs.NotAllowedException;

import static org.assertj.core.api.Assertions.assertThat;
import jakarta.ws.rs.core.Response;

/**
 * MethodNotAllowedExceptionMapperTest
 */
public class NotAllowedExceptionMapperTest extends
    TestExceptionMapperBase {

    @Test
    void handleMethodNotAllowed() {
        NotAllowedException mnae = new NotAllowedException("Not Allowed");
        NotAllowedExceptionMapper mnaem =
            injector.getInstance(NotAllowedExceptionMapper.class);
        Response r = mnaem.toResponse(mnae);
        assertThat(r.getStatus()).isEqualTo(405);
        verifyMessage(r, rtmsg(".+ Not Allowed.*"));
    }

    @Override
    public Class<?> getMapperClass() {
        return NotAllowedExceptionMapper.class;
    }
}
