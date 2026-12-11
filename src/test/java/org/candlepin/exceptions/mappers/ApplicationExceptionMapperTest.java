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

import org.jboss.resteasy.spi.ApplicationException;
import org.junit.jupiter.api.Test;

import java.io.EOFException;

import jakarta.ws.rs.core.Response;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ApplicationExceptionMapperTest
 */
public class ApplicationExceptionMapperTest extends TestExceptionMapperBase {

    @Test
    void withCause() {
        EOFException eofe = new EOFException("screwed");
        ApplicationException ae = new ApplicationException("oops", eofe);
        ApplicationExceptionMapper aem =
            injector.getInstance(ApplicationExceptionMapper.class);
        Response r = aem.toResponse(ae);
        assertThat(r.getStatus()).isEqualTo(Response.Status.INTERNAL_SERVER_ERROR.getStatusCode());
        verifyMessage(r, rtmsg("oops"));
    }

    @Test
    void noCause() {
        ApplicationException ae = new ApplicationException("oops", null);
        ApplicationExceptionMapper aem =
            injector.getInstance(ApplicationExceptionMapper.class);
        Response r = aem.toResponse(ae);
        assertThat(r.getStatus()).isEqualTo(Response.Status.INTERNAL_SERVER_ERROR.getStatusCode());
        verifyMessage(r, rtmsg("oops"));
    }

    @Override
    public Class<?> getMapperClass() {
        return ApplicationExceptionMapper.class;
    }
}
