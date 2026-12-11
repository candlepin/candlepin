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

import java.util.Date;

class ContentAccessPayloadTest {

    @Test
    void setIdWithNullValue() {
        ContentAccessPayload payload = new ContentAccessPayload();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() ->
            payload.setId(null));
    }

    @Test
    void setId() {
        ContentAccessPayload payload = new ContentAccessPayload();
        String expectedId = TestUtil.randomString("id-");

        payload.setId(expectedId);

        assertThat(payload.getId())
            .isNotNull()
            .isEqualTo(expectedId);
    }

    @Test
    void setOwnerWithNullValue() {
        ContentAccessPayload payload = new ContentAccessPayload();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() ->
            payload.setOwner(null));
    }

    @Test
    void setOwnerWithNullOwnerId() {
        Owner owner = new Owner();
        ContentAccessPayload payload = new ContentAccessPayload();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() ->
            payload.setOwner(owner));
    }

    @Test
    void setOwner() {
        String expectedOwnerId = TestUtil.randomString("id-");
        Owner owner = new Owner()
            .setId(expectedOwnerId);

        ContentAccessPayload payload = new ContentAccessPayload()
            .setOwner(owner);

        assertThat(payload.getOwnerId())
            .isNotNull()
            .isEqualTo(expectedOwnerId);
    }

    @Test
    void setOwnerIdWithNullValue() {
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() ->
            new ContentAccessPayload()
                .setOwnerId(null));
    }

    @Test
    void setOwnerId() {
        String expectedOwnerId = TestUtil.randomString("id-");

        ContentAccessPayload payload = new ContentAccessPayload()
            .setOwnerId(expectedOwnerId);

        assertThat(payload.getOwnerId())
            .isNotNull()
            .isEqualTo(expectedOwnerId);
    }

    @Test
    void setPayloadKeyWithNullValue() {
        ContentAccessPayload payload = new ContentAccessPayload();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() ->
            payload.setPayloadKey(null));
    }

    @Test
    void setPayloadKey() {
        String expectedPayloadKey = TestUtil.randomString("key-");

        ContentAccessPayload payload = new ContentAccessPayload()
            .setPayloadKey(expectedPayloadKey);

        assertThat(payload.getPayloadKey())
            .isNotNull()
            .isEqualTo(expectedPayloadKey);
    }

    @Test
    void setPayloadWithNullValue() {
        ContentAccessPayload payload = new ContentAccessPayload();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() ->
            payload.setPayload(null));
    }

    @Test
    void setPayload() {
        String expectedPayload = TestUtil.randomString("payload-");

        ContentAccessPayload payload = new ContentAccessPayload()
            .setPayload(expectedPayload);

        assertThat(payload.getPayload())
            .isNotNull()
            .isEqualTo(expectedPayload);
    }

    @Test
    void setTimestampWithNullValue() {
        ContentAccessPayload payload = new ContentAccessPayload();

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() ->
            payload.setTimestamp(null));
    }

    @Test
    void setTimestamp() {
        Date expected = new Date();

        ContentAccessPayload payload = new ContentAccessPayload()
            .setTimestamp(expected);

        assertThat(payload.getTimestamp())
            .isNotNull()
            .isEqualTo(expected);
    }

    @Test
    void testToString() {
        ContentAccessPayload payload = new ContentAccessPayload()
            .setOwnerId(TestUtil.randomString("owner-id-"))
            .setPayloadKey(TestUtil.randomString("payload-key-"))
            .setTimestamp(new Date());

        assertThat(payload.toString())
            .isNotNull();
    }

    @Test
    void toStringWithNullTimestamp() {
        ContentAccessPayload payload = new ContentAccessPayload()
            .setOwnerId(TestUtil.randomString("owner-id-"))
            .setPayloadKey(TestUtil.randomString("payload-key-"));

        assertThat(payload.toString())
            .isNotNull();
    }

}

