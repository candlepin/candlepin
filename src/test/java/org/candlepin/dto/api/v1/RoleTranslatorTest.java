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
package org.candlepin.dto.api.v1;

import static org.assertj.core.api.Assertions.assertThat;

import org.candlepin.dto.AbstractTranslatorTest;
import org.candlepin.dto.ModelTranslator;
import org.candlepin.dto.api.server.v1.PermissionBlueprintDTO;
import org.candlepin.dto.api.server.v1.RoleDTO;
import org.candlepin.dto.api.server.v1.UserDTO;
import org.candlepin.model.PermissionBlueprint;
import org.candlepin.model.Role;
import org.candlepin.model.User;

import java.util.Date;
import java.util.HashSet;
import java.util.Set;


/**
 * Test suite for the EntitlementTranslator class.
 */
class RoleTranslatorTest extends AbstractTranslatorTest<Role, RoleDTO, RoleTranslator> {

    protected RoleTranslator translator = new RoleTranslator();

    protected UserTranslatorTest userTranslatorTest = new UserTranslatorTest();
    protected PermissionBlueprintTranslatorTest permTranslatorTest = new PermissionBlueprintTranslatorTest();

    @Override
    protected void initModelTranslator(ModelTranslator modelTranslator) {
        this.userTranslatorTest.initModelTranslator(modelTranslator);
        this.permTranslatorTest.initModelTranslator(modelTranslator);

        modelTranslator.registerTranslator(this.translator, Role.class, RoleDTO.class);
    }

    @Override
    protected RoleTranslator initObjectTranslator() {
        return this.translator;
    }

    @Override
    protected Role initSourceObject() {
        Role source = new Role();

        Set<User> users = new HashSet<>();
        Set<PermissionBlueprint> permissions = new HashSet<>();

        for (int i = 0; i < 5; ++i) {
            User user = this.userTranslatorTest.initSourceObject();
            user.setId("test-user-" + i);

            PermissionBlueprint permission = this.permTranslatorTest.initSourceObject();
            permission.setId("test-perm-" + i);

            users.add(user);
            permissions.add(permission);
        }

        source.setId("test-role-id");
        source.setName("test-role-name");
        source.setUsers(users);
        source.setPermissions(permissions);

        source.setCreated(new Date());
        source.setUpdated(new Date());

        return source;
    }

    @Override
    protected RoleDTO initDestinationObject() {
        return new RoleDTO();
    }

    @Override
    protected void verifyOutput(Role source, RoleDTO dest, boolean childrenGenerated) {

        if (source != null) {
            assertThat(dest.getId()).isEqualTo(source.getId());
            assertThat(dest.getName()).isEqualTo(source.getName());

            if (childrenGenerated) {
                // Verify users
                for (User user : source.getUsers()) {
                    boolean verified = false;
                    for (UserDTO userDto : dest.getUsers()) {
                        assertThat(userDto).isNotNull();
                        assertThat(userDto.getId()).isNotNull();

                        if (userDto.getId().equals(user.getId())) {
                            this.userTranslatorTest.verifyOutput(user, userDto, childrenGenerated);
                            verified = true;
                        }
                    }
                    assertThat(verified).isTrue();
                }

                // Verify permissions
                for (PermissionBlueprint permission : source.getPermissions()) {
                    boolean verified = false;
                    for (PermissionBlueprintDTO permissionDto : dest.getPermissions()) {
                        assertThat(permission.getId()).isNotNull();
                        assertThat(permissionDto.getId()).isNotNull();

                        if (permission.getId().equals(permissionDto.getId())) {
                            this.permTranslatorTest.verifyOutput(permission, permissionDto,
                                childrenGenerated);
                            verified = true;
                        }
                    }
                    assertThat(verified).isTrue();
                }
            }
            else {
                assertThat(dest.getUsers()).isNotNull();
                assertThat(dest.getUsers()).isEmpty();

                assertThat(dest.getPermissions()).isNotNull();
                assertThat(dest.getPermissions()).isEmpty();
            }
        }
        else {
            assertThat(dest).isNull();
        }
    }
}
