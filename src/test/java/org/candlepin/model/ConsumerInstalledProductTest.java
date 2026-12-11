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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


class ConsumerInstalledProductTest {

    private ConsumerInstalledProduct cip1;
    private ConsumerInstalledProduct cip2;

    @BeforeEach
    void setUpTestObjects() {
        cip1 = new ConsumerInstalledProduct()
            .setProductId("ProdA")
            .setProductName("Product A")
            .setArch("x86")
            .setVersion("1.0");

        cip2 = new ConsumerInstalledProduct()
            .setProductId("ProdA")
            .setProductName("Product A")
            .setArch("x86")
            .setVersion("1.0");
    }

    @Test
    void equals() {
        assertThat(cip2).isEqualTo(cip1);
        cip1.setVersion(null);
        cip1.setArch(null);
        cip2.setVersion(null);
        cip2.setArch(null);
        assertThat(cip2).isEqualTo(cip1);
    }

    @Test
    void notEquals() {
        cip1.setProductId("SomeProd");
        assertThat(cip2).isNotEqualTo(cip1);
        cip1.setProductId("ProdA");
        assertThat(cip2).isEqualTo(cip1);
        cip1.setProductName("some name");
        assertThat(cip2).isNotEqualTo(cip1);
        cip1.setProductName("Product A");
        assertThat(cip2).isEqualTo(cip1);
        cip1.setVersion(null);
        assertThat(cip2).isNotEqualTo(cip1);
        cip1.setVersion("1.0");
        assertThat(cip2).isEqualTo(cip1);
        cip2.setVersion(null);
        assertThat(cip2).isNotEqualTo(cip1);
        cip2.setVersion("1.0");
        assertThat(cip2).isEqualTo(cip1);
        cip1.setArch(null);
        assertThat(cip2).isNotEqualTo(cip1);
        cip1.setArch("x86");
        assertThat(cip2).isEqualTo(cip1);
        cip2.setArch(null);
        assertThat(cip2).isNotEqualTo(cip1);
    }
}
