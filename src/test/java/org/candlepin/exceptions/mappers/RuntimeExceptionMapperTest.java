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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.candlepin.exceptions.CandlepinException;
import org.candlepin.exceptions.ConflictException;
import org.candlepin.exceptions.ExceptionMessage;
import org.candlepin.version.VersionUtil;
import org.jboss.resteasy.spi.BadRequestException;
import org.jboss.resteasy.spi.DefaultOptionsMethodException;
import org.jboss.resteasy.util.HttpHeaderNames;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.net.URISyntaxException;

import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.MultivaluedMap;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Response.Status;


public class RuntimeExceptionMapperTest extends TestExceptionMapperBase {

    @BeforeEach
    void setUp() throws IOException, URISyntaxException {
        PrintStream ps = new PrintStream(new File(this.getClass()
            .getClassLoader().getResource("version.properties").toURI()));
        ps.println("version=${version}");
        ps.println("release=${release}");
        ps.close();
    }

    @Test
    void toResponseBasicRuntimeException() {
        when(req.getHeader(HttpHeaderNames.ACCEPT)).thenReturn("application/json");

        Response r = rem.toResponse(new RuntimeException("test exception"));

        assertThat(r).isNotNull();
        assertThat(r.getStatus()).isEqualTo(Status.INTERNAL_SERVER_ERROR.getStatusCode());
        MultivaluedMap<String, Object> mm =  r.getMetadata();
        assertThat(mm).isNotNull();
        assertThat(mm.get("Content-Type").get(0)).isEqualTo(MediaType.APPLICATION_JSON_TYPE);
        assertThat(r.getMetadata().get(VersionUtil.VERSION_HEADER).get(0)).isEqualTo("${version}-${release}");
        verifyMessage(r, rtmsg("test exception"));
    }

    @Disabled
    @Test
    void defaultOptionsException() {
        Response forex = mock(Response.class);
        when(req.getHeader(HttpHeaderNames.ACCEPT)).thenReturn("application/json");

        Response r = rem.toResponse(new DefaultOptionsMethodException("", forex));
        assertThat(r).isEqualTo(forex);
    }

    @Test
    void nullAcceptHeader() {
        when(req.getHeader(HttpHeaderNames.ACCEPT)).thenReturn(null);
        Response r = rem.toResponse(new RuntimeException("null accept header"));
        assertThat(r).isNotNull();
        MultivaluedMap<String, Object> mm = r.getMetadata();
        assertThat(mm).isNotNull();
        assertThat(mm.get("Content-Type").get(0)).isEqualTo(MediaType.APPLICATION_JSON_TYPE);
        assertThat(r.getMetadata().get(VersionUtil.VERSION_HEADER).get(0)).isEqualTo("${version}-${release}");
        verifyMessage(r, rtmsg("null accept header"));
    }

    @Test
    void candlepinException() {
        CandlepinException ce = mock(CandlepinException.class);
        when(ce.httpReturnCode()).thenReturn(Status.CONFLICT);
        ExceptionMessage em = new ExceptionMessage().setDisplayMessage("you screwed up");
        when(ce.message()).thenReturn(em);
        when(req.getHeader(HttpHeaderNames.ACCEPT)).thenReturn("application/json");

        assertThat(em).hasToString("you screwed up");
        Response r = rem.toResponse(ce);
        assertThat(r).isNotNull();
        assertThat(r.getStatus()).isEqualTo(Status.CONFLICT.getStatusCode());
        verifyMessage(r, "you screwed up");
    }

    @Test
    void candlepinExceptionWithChildNotCandleping() {
        CandlepinException ce = mock(CandlepinException.class);
        when(ce.httpReturnCode()).thenReturn(Status.CONFLICT);
        when(ce.message()).thenReturn(
            new ExceptionMessage().setDisplayMessage("you screwed up"));
        when(req.getHeader(HttpHeaderNames.ACCEPT)).thenReturn("application/json");
        when(ce.getCause()).thenReturn(new ConflictException("you screwed up"));
        Response r = rem.toResponse(ce);
        assertThat(r).isNotNull();
        assertThat(r.getStatus()).isEqualTo(Status.CONFLICT.getStatusCode());
        verifyMessage(r, "you screwed up");
    }

    @Test
    void childException() {
        when(req.getHeader(HttpHeaderNames.ACCEPT)).thenReturn("application/json");

        RuntimeException child = new RuntimeException("child ex");
        RuntimeException re = new RuntimeException("foobar", child);
        Response r = rem.toResponse(re);
        assertThat(r).isNotNull();
        assertThat(r.getStatus()).isEqualTo(Status.INTERNAL_SERVER_ERROR.getStatusCode());
        verifyMessage(r, rtmsg("child ex"));
    }

    @Test
    void jbossBadRequestException() {
        String foo = "foo";
        BadRequestException bre = new BadRequestException(foo);
        Response r = rem.toResponse(bre);

        assertThat(r.getStatus()).isEqualTo(Status.INTERNAL_SERVER_ERROR.getStatusCode());
        verifyMessage(r, "Runtime Error");
    }

    @Override
    public Class<?> getMapperClass() {
        return RuntimeExceptionMapper.class;
    }
}
