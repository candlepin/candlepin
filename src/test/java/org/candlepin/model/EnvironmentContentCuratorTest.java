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
package org.candlepin.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.candlepin.test.DatabaseTestFixture;
import org.candlepin.test.TestUtil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import jakarta.persistence.PersistenceException;


class EnvironmentContentCuratorTest extends DatabaseTestFixture {
    private Owner owner;
    private Environment e;
    private Product p;
    private Content c;
    private EnvironmentContent envContent;

    @BeforeEach
    void setUp() throws Exception {
        owner = this.createOwner("test-owner", "Test Owner");

        e = this.createEnvironment(owner, "env1", "Env 1");
        c = this.createContent("contentId1", "testcontent");

        p = TestUtil.createProduct();
        p.addContent(c, true);
        p = this.createProduct(p);

        envContent = new EnvironmentContent()
            .setEnvironment(e)
            .setContent(c)
            .setEnabled(true);

        envContent = environmentContentCurator.create(envContent);
        environmentContentCurator.flush();
        environmentContentCurator.clear();
    }

    @Test
    void create() {
        envContent = environmentContentCurator.getByEnvironmentAndContent(e, c.getId());
        assertThat(envContent).isNotNull();

        e = environmentCurator.get(e.getId());
        assertThat(e.getEnvironmentContent()).hasSize(1);

        assertThat(environmentContentCurator.getByContent(owner, c.getId())).hasSize(1);
    }

    @Test
    void deleteEnvCleansUpPromotedContent() {
        assertThat(environmentContentCurator.listAll()).hasSize(1);
        environmentCurator.delete(e);
        assertThat(environmentContentCurator.listAll()).hasSize(0);
    }

    @Test
    void createDuplicate() {
        envContent = new EnvironmentContent()
            .setEnvironment(e)
            .setContent(c)
            .setEnabled(true);

        assertThatExceptionOfType(PersistenceException.class).isThrownBy(() -> environmentContentCurator.create(envContent));
    }

    @Test
    void delete() {
        assertThat(environmentContentCurator.listAll()).hasSize(1);
        e.getEnvironmentContent().remove(envContent); // TODO
        environmentContentCurator.delete(envContent);
        assertThat(environmentContentCurator.listAll()).hasSize(0);
    }

}
