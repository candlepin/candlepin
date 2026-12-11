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
package org.candlepin.hibernate;

import static org.assertj.core.api.Assertions.assertThat;

import org.candlepin.junit.LightweightDatabaseTestExtension;

import org.hibernate.annotations.Type;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Id;
import jakarta.persistence.Table;


class EmptyStringUserTypeTest {

    @RegisterExtension
    private static LightweightDatabaseTestExtension db =
        new LightweightDatabaseTestExtension("testingUserType");

    private EntityManager em;

    @Entity
    @Table(name = "Thing")
    public static class Thing {
        @Id
        private int id;

        @Column
        @Type(EmptyStringUserType.class)
        private String typed;

        @Column
        private String notTyped;

        public int getId() {
            return id;
        }

        public void setId(int id) {
            this.id = id;
        }

        public String getTyped() {
            return typed;
        }

        public void setTyped(String typed) {
            this.typed = typed;
        }

        public String getNotTyped() {
            return notTyped;
        }

        public void setNotTyped(String notTyped) {
            this.notTyped = notTyped;
        }
    }

    @BeforeEach
    void setUp() {
        this.em = db.getEntityManager();
    }

    @Test
    void userType() {
        Thing t = new Thing();
        t.setTyped(null);
        t.setNotTyped(null);
        t.setId(1);

        em.getTransaction().begin();
        em.persist(t);
        em.flush();
        em.getTransaction().commit();
        em.clear();

        t = em.find(Thing.class, 1);

        assertThat(t.getNotTyped()).isNull();
        assertThat(t.getTyped()).isEmpty();
    }

    @Test
    void equalsNullAndEmptyString() {
        String x = null;
        String y = "";

        EmptyStringUserType ut = new EmptyStringUserType();
        assertThat(ut.equals(x, y)).isTrue();

        x = "";
        y = null;

        assertThat(ut.equals(x, y)).isTrue();
    }

    @Test
    void equalsNormal() {
        String x = "Hello";
        String y = "Hello";
        EmptyStringUserType ut = new EmptyStringUserType();
        assertThat(ut.equals(x, y)).isTrue();

        y = "World";
        assertThat(ut.equals(x, y)).isFalse();
    }
}
