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

import org.candlepin.test.DatabaseTestFixture;

import org.junit.jupiter.api.Test;

import java.util.List;

class ConsumerTypeTest extends DatabaseTestFixture {

    @Test
    void something() {
        beginTransaction();

        ConsumerType ct = new ConsumerType("standard-system");
        this.getEntityManager().persist(ct);

        commitTransaction();

        List<?> results = this.getEntityManager().createQuery("select ct from ConsumerType as ct")
            .getResultList();

        assertThat(results.size()).isOne();
    }

    @Test
    void isType() {
        ConsumerType ct = new ConsumerType("system");

        assertThat(ct.isType(ConsumerType.ConsumerTypeEnum.SYSTEM)).isTrue();
    }

    @Test
    void equals() {
        ConsumerType ct = new ConsumerType("system");
        ConsumerType ct1 = new ConsumerType("system");
        ConsumerType ct2 = new ConsumerType("fake");

        assertThat(ct1).isEqualTo(ct);
        assertThat(ct2).isNotEqualTo(ct);
        assertThat(ct).isNotEqualTo(1);

        ct.setId("10");
        ct1.setId("11");
        assertThat(ct1).isEqualTo(ct);
    }
}
