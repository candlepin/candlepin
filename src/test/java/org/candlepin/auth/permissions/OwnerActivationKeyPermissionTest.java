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
package org.candlepin.auth.permissions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.mock;

import org.candlepin.auth.Access;
import org.candlepin.auth.SubResource;
import org.candlepin.model.Owner;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;

import java.util.stream.Stream;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.From;


public class OwnerActivationKeyPermissionTest {

    private Owner createOwner(String key) {
        return new Owner()
            .setId(key)
            .setKey(key);
    }

    @Test
    void requiresOwnerInstance() {
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> new OwnerActivationKeyPermission(null, Access.ALL));
    }

    @Test
    void requiresOwnerWithID() {
        Owner owner = new Owner()
            .setKey("test_org");

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> new OwnerActivationKeyPermission(owner, Access.ALL));
    }

    @Test
    void requiresAccess() {
        Owner owner = this.createOwner("test_org");

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> new OwnerActivationKeyPermission(owner, null));
    }

    @Test
    void targetType() {
        Owner owner = this.createOwner("test_org");
        OwnerActivationKeyPermission perm = new OwnerActivationKeyPermission(owner, Access.ALL);

        // This should always be an Owner class instance
        assertThat(perm.getTargetType()).isEqualTo(Owner.class);
    }

    @Test
    void getOwner() {
        Owner owner = this.createOwner("test_org");
        OwnerActivationKeyPermission perm = new OwnerActivationKeyPermission(owner, Access.ALL);

        // This should always be an Owner class instance
        assertThat(perm.getOwner()).isEqualTo(owner);
    }

    @Test
    void criteriaRestrictionsAreDisabled() {
        Owner owner = this.createOwner("test_org");
        OwnerActivationKeyPermission perm = new OwnerActivationKeyPermission(owner, Access.ALL);

        // These should always return null
        assertThat(perm.getQueryRestriction(Owner.class, mock(CriteriaBuilder.class), mock(From.class))).isNull();
    }

    @Test
    void requiresMatchingOwner() {
        Owner owner1 = this.createOwner("test_org-1");
        Owner owner2 = this.createOwner("test_org-2");

        OwnerActivationKeyPermission perm = new OwnerActivationKeyPermission(owner1, Access.ALL);

        boolean result1 = perm.canAccessTarget(owner2, SubResource.ACTIVATION_KEYS, Access.NONE);
        assertThat(result1).isFalse();

        boolean result2 = perm.canAccessTarget(owner1, SubResource.ACTIVATION_KEYS, Access.NONE);
        assertThat(result2).isTrue();
    }

    @ParameterizedTest
    @NullSource
    @EnumSource(value = SubResource.class, names = { "ACTIVATION_KEYS" }, mode = EnumSource.Mode.EXCLUDE)
    void requiresActivationKeySubResource(SubResource subresource) {
        Owner owner = this.createOwner("test_org");
        OwnerActivationKeyPermission perm = new OwnerActivationKeyPermission(owner, Access.ALL);

        boolean result = perm.canAccessTarget(owner, subresource, Access.NONE);
        assertThat(result).isFalse();
    }

    public static Stream<Arguments> accessVerificationDataSource() {
        return Stream.of(
            Arguments.of(Access.ALL, Access.NONE, true),
            Arguments.of(Access.ALL, Access.READ_ONLY, true),
            Arguments.of(Access.ALL, Access.CREATE, true),
            Arguments.of(Access.ALL, Access.ALL, true),
            Arguments.of(Access.CREATE, Access.NONE, true),
            Arguments.of(Access.CREATE, Access.READ_ONLY, true),
            Arguments.of(Access.CREATE, Access.CREATE, true),
            Arguments.of(Access.CREATE, Access.ALL, false),
            Arguments.of(Access.READ_ONLY, Access.NONE, true),
            Arguments.of(Access.READ_ONLY, Access.READ_ONLY, true),
            Arguments.of(Access.READ_ONLY, Access.CREATE, false),
            Arguments.of(Access.READ_ONLY, Access.ALL, false),
            Arguments.of(Access.NONE, Access.NONE, true),
            Arguments.of(Access.NONE, Access.READ_ONLY, false),
            Arguments.of(Access.NONE, Access.CREATE, false),
            Arguments.of(Access.NONE, Access.ALL, false));
    }

    @ParameterizedTest
    @MethodSource("accessVerificationDataSource")
    void verifiesRequiredAccess(Access provided, Access required, boolean granted) {
        Owner owner = this.createOwner("test_org");
        OwnerActivationKeyPermission perm = new OwnerActivationKeyPermission(owner, provided);

        boolean result = perm.canAccessTarget(owner, SubResource.ACTIVATION_KEYS, required);
        assertThat(result).isEqualTo(granted);
    }

}
