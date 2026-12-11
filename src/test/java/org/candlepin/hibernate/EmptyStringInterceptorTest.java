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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Map;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Id;
import jakarta.persistence.Table;


public class EmptyStringInterceptorTest {

    @Entity
    @Table(name = "Person")
    static class Person {
        @Id
        private int id;

        @Column
        private String name;

        public int getId() {
            return id;
        }

        public void setId(int id) {
            this.id = id;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }
    }

    @Nested
    class WithoutInterceptor {

        @RegisterExtension
        private static LightweightDatabaseTestExtension db =
            new LightweightDatabaseTestExtension("testingEmptyStringInterceptor");

        private EntityManager em;

        @BeforeEach
        void setUp() {
            this.em = db.getEntityManager();
        }

        @Test
        void normalEmptyStringPersistence() {
            Person p = new Person();
            p.setName("");
            p.setId(1);

            em.getTransaction().begin();
            em.persist(p);
            em.flush();
            em.getTransaction().commit();
            em.clear();

            p = em.find(Person.class, 1);
            assertThat(p.getName()).isEmpty();
        }
    }

    @Nested
    class WithInterceptor {

        @RegisterExtension
        private static LightweightDatabaseTestExtension db = new LightweightDatabaseTestExtension(
            "testingEmptyStringInterceptor",
            Map.of("hibernate.session_factory.interceptor",
                "org.candlepin.hibernate.EmptyStringInterceptor"));

        private EntityManager em;

        @BeforeEach
        void setUp() {
            this.em = db.getEntityManager();
        }

        @Test
        void interceptedEmptyStringPersistence() {
            Person p = new Person();
            p.setName("");
            p.setId(1);

            em.getTransaction().begin();
            em.persist(p);
            em.flush();
            em.getTransaction().commit();
            em.clear();

            p = em.find(Person.class, 1);
            assertThat(p.getName()).isNull();
        }

        @Test
        void interceptedNullStringPersistence() {
            Person p = new Person();
            p.setName(null);
            p.setId(1);

            em.getTransaction().begin();
            em.persist(p);
            em.flush();
            em.getTransaction().commit();
            em.clear();

            p = em.find(Person.class, 1);
            assertThat(p.getName()).isNull();
        }
    }
}
