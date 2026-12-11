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
package org.candlepin.exceptions.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.candlepin.exceptions.ExceptionMessage;
import org.candlepin.exceptions.mappers.TestExceptionMapperBase.MapperTestModule;

import com.google.inject.Guice;
import com.google.inject.Injector;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.core.Response;


/**
 * Test of JaxRsExceptionResponseBuilder
 */
@ExtendWith(MockitoExtension.class)
class JaxRsExceptionResponseBuilderTest {
    private JaxRsExceptionResponseBuilder exceptionBuilder;

    @BeforeEach
    void injector() {
        MapperTestModule mtm = new MapperTestModule(JaxRsExceptionResponseBuilder.class);
        Injector injector = Guice.createInjector(mtm);
        exceptionBuilder = injector.getInstance(JaxRsExceptionResponseBuilder.class);
    }

    @Test
    void jaxWsRsError() {
        String foo = "jakarta.ws.rs.SomeThing(\"paramName\") value is 'strVal' for";
        Response resp = exceptionBuilder.getResponse(new RuntimeException(foo));
        ExceptionMessage e =  (ExceptionMessage) resp.getEntity();

        assertThat(exceptionBuilder.canHandle(new RuntimeException(foo))).isTrue();
        assertThat(e.getDisplayMessage()).contains("paramName");
        assertThat(e.getDisplayMessage()).contains("strVal");
    }

    @Test
    void failsFastIfNonHandeableGetResponseCalled() {
        Exception ex = new RuntimeException();
        assertThat(exceptionBuilder.canHandle(ex)).isFalse();
        //the following should throw IllegalArgumentException

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> exceptionBuilder.getResponse(ex));
    }

    @Test
    void badExceptionNotHandleable() {
        String foo = "jakarta.Xs.rs.SomeThing(\"paramName\") value is 'strVal' for";
        assertThat(exceptionBuilder.canHandle(new RuntimeException(foo))).isFalse();
    }

    @Test
    void badMessageNotHandleable() {
        String foo = "jakarta.ws.rs.SomeThing(\"paramName\") value is strVal for";
        assertThat(exceptionBuilder.canHandle(new RuntimeException(foo))).isFalse();
    }

    @Test
    void canHandleIncorrectDateTimeFormats() {
        NotFoundException ex = new NotFoundException("Unable to extract parameter from http request: " +
            "jakarta.ws.rs.QueryParam(\"param\") value is '2019-01-16T01:02:03-0400' for public",
            new RuntimeException("Invalid Date"));

        assertThat(exceptionBuilder.canHandle(ex)).isTrue();

        Response resp = exceptionBuilder.getResponse(ex);
        ExceptionMessage e =  (ExceptionMessage) resp.getEntity();

        assertThat(e.getDisplayMessage()).contains("is not a valid value for");
    }
}
