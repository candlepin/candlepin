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
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.candlepin.test.TestUtil;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Date;

class EnvironmentTest {

    @Test
    void getOwnerKey() {
        String ownerKey = TestUtil.randomString();
        Owner owner = new Owner();
        owner.setId(TestUtil.randomString());
        owner.setKey(ownerKey);
        Environment environment = new Environment();
        environment.setOwner(owner);

        assertThat(environment.getOwnerKey()).isEqualTo(ownerKey);
    }

    @Test
    void getOwnerKeyWithNoOwner() {
        Environment environment = new Environment();

        assertThat(environment.getOwnerKey()).isNull();
    }

    @Test
    void isOwnerAnonymousWithNullOwner() {
        Environment environment = new Environment();

        assertThat(environment.isOwnerAnonymous()).isFalse();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(booleans = { true, false })
    void isOwnerAnonymous(Boolean anonymous) {
        Owner owner = TestUtil.createOwner(TestUtil.randomString(), TestUtil.randomString())
            .setId(TestUtil.randomString())
            .setAnonymous(anonymous);

        Environment environment = new Environment()
            .setOwner(owner);

        boolean expected = anonymous == null ? false : anonymous;
        assertThat(environment.isOwnerAnonymous()).isEqualTo(expected);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "normalPrefix", "abc", "TEST_123"})
    void setContentPrefixValidValues(String prefix) {
        Environment environment = new Environment();

        environment.setContentPrefix(prefix);

        assertThat(environment.getContentPrefix()).isEqualTo(prefix);
    }

    @Test
    void setContentPrefixMaxLength() {
        Environment environment = new Environment();
        String maxLengthPrefix = "a".repeat(Environment.CONTENT_PREFIX_MAX_LENGTH);

        environment.setContentPrefix(maxLengthPrefix);

        assertThat(environment.getContentPrefix()).isEqualTo(maxLengthPrefix);
    }

    @Test
    void setContentPrefixTooLong() {
        Environment environment = new Environment();
        String tooLongPrefix = "b".repeat(Environment.CONTENT_PREFIX_MAX_LENGTH + 1);

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> environment.setContentPrefix(tooLongPrefix));
    }

    @Test
    void setContentPrefixChangesLastContentUpdate() {
        Environment environment = new Environment();
        Date before = minusTwoSeconds();
        environment.setLastContentUpdate(before);

        environment.setContentPrefix("newPrefix");
        Date after = environment.getLastContentUpdate();

        assertThat(after.after(before)).isTrue();
    }

    @Test
    void setLastContentUpdate() {
        Environment environment = new Environment();
        Date date = minusTwoSeconds();

        environment.setLastContentUpdate(date);

        assertThat(environment.getLastContentUpdate()).isEqualTo(date);
    }

    @Test
    void setLastContentUpdateThrowsExceptionOnNullInput() {
        Environment environment = new Environment();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> environment.setLastContentUpdate(null));
    }

    @Test
    void getLastContentUpdate() {
        Environment environment = new Environment();

        assertThat(environment.getLastContentUpdate()).isNotNull();
    }

    @Test
    void syncLastContentUpdate() {
        Environment environment = new Environment();
        Date before = minusTwoSeconds();
        environment.setLastContentUpdate(before);

        environment.syncLastContentUpdate();

        assertThat(before.before(environment.getLastContentUpdate())).isTrue();
    }

    private Date minusTwoSeconds() {
        return new Date(System.currentTimeMillis() - 2000);
    }

}
