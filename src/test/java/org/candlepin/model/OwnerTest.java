/*
 * Copyright (c) 2009 - 2025 Red Hat, Inc.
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
import org.candlepin.test.TestUtil;
import org.candlepin.util.Util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;


class OwnerTest extends DatabaseTestFixture {

    @Test
    void create() {
        String ownerName = "Example-Corporation";
        String prefix = "PhredPrefix";

        Owner o = TestUtil.createOwner(ownerName);
        o.setId(null);
        o.setContentPrefix(prefix);
        ownerCurator.create(o);

        Owner result = (Owner) this.getEntityManager().createQuery("select o from Owner o where o.key = :key")
            .setParameter("key", ownerName)
            .getSingleResult();

        assertThat(result).isNotNull();
        assertThat(result.getKey()).isEqualTo(ownerName);
        assertThat(result.getDisplayName()).isEqualTo(ownerName);
        assertThat(result.getContentPrefix()).isEqualTo(prefix);
        assertThat(result.getId()).isNotNull();
        assertThat(result.getId()).isEqualTo(o.getId());
    }

    @Test
    void list() {
        int beforeCount = this.getEntityManager().createQuery("select o from Owner as o")
            .getResultList()
            .size();

        for (int i = 0; i < 10; i++) {
            this.createOwner("Corp " + i);
        }

        int afterCount = this.getEntityManager().createQuery("select o from Owner as o")
            .getResultList()
            .size();

        assertThat(afterCount - beforeCount).isEqualTo(10);
    }

    @Test
    void objectRelationships() {
        Owner owner = TestUtil.createOwner("test-owner");

        // Product
        Product rhel = TestUtil.createProduct("Red Hat Enterprise Linux", "Red Hat Enterprise Linux");

        // Consumer
        Consumer c = new Consumer().setUuid(Util.generateUUID());
        c.setOwner(owner);
        owner.addConsumer(c);
        assertThat(owner.getConsumers()).hasSize(1);

        // EntitlementPool
        Pool pool = TestUtil.createPool(owner, rhel);
        owner.addPool(pool);
        assertThat(owner.getPools()).hasSize(1);
    }

    @Test
    void bidirectionalConsumers() {
        beginTransaction();
        Owner o = this.createOwner();
        ConsumerType consumerType = this.createConsumerType();
        Consumer c1 = this.createConsumer(o, consumerType);
        Consumer c2 = this.createConsumer(o, consumerType);
        o.addConsumer(c1);
        o.addConsumer(c2);

        ownerCurator.merge(o);
        commitTransaction();

        assertThat(o.getConsumers()).hasSize(2);

        Owner lookedUp = ownerCurator.get(o.getId());
        assertThat(lookedUp.getConsumers()).hasSize(2);
    }

    @Test
    void autobindDisabledUtilityMethod() {
        Owner o = createOwner();
        o.setAutobindDisabled(true);
        assertThat(o.isAutobindDisabled()).isTrue();

        o.setAutobindDisabled(false);
        assertThat(o.isAutobindDisabled()).isFalse();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(booleans = { true, false })
    void getAnonymous(Boolean anonymous) {
        Owner owner = TestUtil.createOwner(TestUtil.randomString(), TestUtil.randomString())
            .setId(null)
            .setAnonymous(anonymous);

        owner = this.ownerCurator.create(owner);

        boolean expected = anonymous == null ? false : anonymous;
        assertThat(owner.getAnonymous()).isEqualTo(expected);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(booleans = { true, false })
    void isOwnerAnonymous(Boolean anonymous) {
        Owner owner = TestUtil.createOwner(TestUtil.randomString(), TestUtil.randomString())
            .setId(null)
            .setAnonymous(anonymous);

        owner = this.ownerCurator.create(owner);

        boolean expected = anonymous == null ? false : anonymous;
        assertThat(owner.isOwnerAnonymous()).isEqualTo(expected);
    }

}

