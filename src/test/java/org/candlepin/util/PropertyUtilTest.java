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
package org.candlepin.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.fail;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import org.junit.jupiter.api.Test;


public class PropertyUtilTest {

    public static final String FOO = "foobar";
    public static final int TRYME = 10;
    public static final String NULL = null;

    @Test
    void staticPropertyClassName() {
        try {
            String v = PropertyUtil.getStaticPropertyAsString(
                getClass().getName(), "FOO");
            assertThat(v)
                    .isNotNull()
                    .isEqualTo("foobar");
        }
        catch (NoSuchFieldException e) {
            fail(e.getMessage());
        }
        catch (ClassNotFoundException cnfe) {
            fail(cnfe.getMessage());
        }

    }

    @Test
    void staticProperty() {
        assertDoesNotThrow(() -> {
            String v = PropertyUtil.getStaticPropertyAsString(getClass(), "FOO");
            assertThat(v)
                    .isNotNull()
                    .isEqualTo("foobar");
        });
    }

    @Test
    void staticPropertyNonExistent() {
        assertThatThrownBy(() -> PropertyUtil.getStaticPropertyAsString(getClass(), "BAR")).isInstanceOf(NoSuchFieldException.class);
    }

    @Test
    void staticPropertyNull() {
        try {
            PropertyUtil.getStaticPropertyAsString((Class) null, "FOO");
            fail("Should've thrown NPE");
        }
        catch (NullPointerException npe) {
        }
        catch (NoSuchFieldException e) {
            fail("should've thrown NPE");
        }

        try {
            PropertyUtil.getStaticPropertyAsString(getClass(), null);
            fail("Should've thrown NPE");
        }
        catch (NullPointerException npe) {
        }
        catch (NoSuchFieldException e) {
            fail("should've thrown NPE");
        }
    }

    @Test
    void staticPropertyConversion() {
        assertDoesNotThrow(() -> {
            String v = PropertyUtil.getStaticPropertyAsString(getClass(), "TRYME");
            assertThat(v)
                    .isNotNull()
                    .isEqualTo("10");

            v = PropertyUtil.getStaticPropertyAsString(getClass(), "NULL");
            assertThat(v).isNull();
        }, "TRYME should've been found");
    }
}
