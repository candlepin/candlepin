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
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;

import org.candlepin.auth.Principal;
import org.candlepin.auth.permissions.Permission;
import org.candlepin.test.DatabaseTestFixture;
import org.candlepin.test.TestUtil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import jakarta.persistence.LockModeType;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.From;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;


/**
 * AbstractHibernateCuratorTest
 */
// Allow a non-static MethodSource
@TestInstance(Lifecycle.PER_CLASS)
class AbstractHibernateCuratorTest extends DatabaseTestFixture {
    /**
     * Test implementation that provides access to some protected methods
     */
    private static class TestHibernateCurator<E extends Persisted> extends AbstractHibernateCurator<E> {
        public TestHibernateCurator(Class entityClass) {
            super(entityClass);
        }

        @Override
        public E lockAndLoad(Class<E> entityClass, Serializable id) {
            return super.lockAndLoad(entityClass, id);
        }

        @Override
        public List<E> lockAndLoad(Class<E> entityClass, Iterable<? extends Serializable> ids) {
            return super.lockAndLoad(entityClass, ids);
        }

        @Override
        public boolean checkQueryArgumentCollection(Collection<?> collection) {
            return super.checkQueryArgumentCollection(collection);
        }

        @Override
        public <T> Predicate getSecurityPredicate(Class<T> entityClass, CriteriaBuilder builder,
            From<?, T> root) {
            return super.getSecurityPredicate(entityClass, builder, root);
        }
    }

    AbstractHibernateCurator<Owner> testOwnerCurator;
    AbstractHibernateCurator<Content> testContentCurator;
    AbstractHibernateCurator<Environment> testEnvironmentCurator;

    @BeforeEach
    void setup() {
        this.testOwnerCurator = new TestHibernateCurator<>(Owner.class);
        this.testContentCurator = new TestHibernateCurator<>(Content.class);
        this.testEnvironmentCurator = new TestHibernateCurator<>(Environment.class);

        this.injectMembers(this.testOwnerCurator);
        this.injectMembers(this.testContentCurator);
        this.injectMembers(this.testEnvironmentCurator);
    }

    @Test
    void lockAndLoadWithSingleId() {
        Owner owner = this.createOwner("owner_key-1", "owner-1");

        this.testOwnerCurator.flush();
        this.testOwnerCurator.clear();

        // Verify that we're getting an equal entity back out
        Owner output = this.testOwnerCurator.lockAndLoad(owner.getId());
        assertThat(output).isEqualTo(owner);
    }

    @Test
    void lockAndLoadWithSingleIdUsesCache() {
        // Note: this test is based on expected caching configurations and behaviors
        // within Hibernate. If these change, this test may need to be updated/dropped
        // accordingly.

        Owner owner = this.createOwner("owner_key-1", "owner-1");

        // Verify that we're getting an equal entity back out
        Owner output = this.testOwnerCurator.lockAndLoad(owner.getId());
        assertThat(output).isSameAs(owner);
    }

    @Test
    void lockAndLoadWithSingleIdDoesNotRevertPropertyChange() {
        // Note: this test is based on expected caching configurations and behaviors
        // within Hibernate. If these change, this test may need to be updated/dropped
        // accordingly.

        Owner owner = this.createOwner("owner_key-1", "owner-1");

        owner.setDisplayName("changed_name");
        this.testOwnerCurator.lockAndLoad(owner.getId());
        assertThat(owner.getDisplayName()).isEqualTo("changed_name");
    }

    @Test
    void lockAndLoadWithSingleIdRetainsFlushedChanged() {
        Owner owner = this.createOwner();
        Content content = this.createContent("c1", "content-1");

        // Verify that a flush will make the change persistent
        content.setName("changed_name");
        testContentCurator.merge(content);
        testContentCurator.flush();
        this.testContentCurator.lockAndLoad(content.getId());
        assertThat(content.getName()).isEqualTo("changed_name");
    }

    @Test
    void lockAndLoadWithSingleIdDoesNotRevertUnflushedMerge() {
        Owner owner = this.createOwner("owner_key-1", "owner-1");

        // Verify that even a pending merge will be reverted
        owner.setDisplayName("changed_name");
        testOwnerCurator.merge(owner);
        this.testOwnerCurator.lockAndLoad(owner.getId());
        assertThat(owner.getDisplayName()).isEqualTo("changed_name");
    }

    @Test
    void lockAndLoadWithSingleIdIgnoresEvicted() {
        Owner owner = this.createOwner("owner_key-1", "owner-1");

        // Verify evicted/detached elements aren't affected
        owner.setDisplayName("detached");
        testOwnerCurator.evict(owner);
        Owner output = this.testOwnerCurator.lockAndLoad(owner.getId());
        assertThat(output).isNotNull();
        assertThat(output).isNotEqualTo(owner);
        assertThat(output.getName()).isEqualTo("owner-1");
        assertThat(owner.getDisplayName()).isEqualTo("detached");
    }

    @Test
    void lockAndLoadWithSingleIdHandlesDeleted() {
        Owner owner = this.createOwner("owner_key-1", "owner-1");

        // Verify evicted/detached elements aren't affected
        owner.setDisplayName("deleted");
        testOwnerCurator.delete(owner);

        Owner output = this.testOwnerCurator.lockAndLoad(owner.getId());
        assertThat(output).isNull();
    }

    @Test
    void lockAndLoadWithSingleIdWithClassAndId() {
        Owner owner = this.createOwner("owner_key-1", "owner-1");

        // Verify that we're getting an equal entity back out
        Owner output = this.testOwnerCurator.lockAndLoad(Owner.class, owner.getId());
        assertThat(output).isEqualTo(owner);
    }

    @Test
    void lockAndLoadWithSingleIdWithClassAndIdDoesNotRevertPropertyChange() {
        // Note: this test is based on expected caching configurations and behaviors
        // within Hibernate. If these change, this test may need to be updated/dropped
        // accordingly.

        Owner owner = this.createOwner("owner_key-1", "owner-1");

        // Verify that lockAndLoad's refresh reverts our name change
        owner.setDisplayName("changed_name");
        this.testOwnerCurator.lockAndLoad(Owner.class, owner.getId());
        assertThat(owner.getDisplayName()).isEqualTo("changed_name");
    }

    @Test
    void lockAndLoadWithSingleIdWithClassAndIdDoesNotRevertUnflushedMerge() {
        // Note: this test is based on expected caching configurations and behaviors
        // within Hibernate. If these change, this test may need to be updated/dropped
        // accordingly.

        Owner owner = this.createOwner("owner_key-1", "owner-1");

        // Verify that even a pending merge will be reverted
        owner.setDisplayName("changed_name");
        testOwnerCurator.merge(owner);
        this.testOwnerCurator.lockAndLoad(Owner.class, owner.getId());
        assertThat(owner.getDisplayName()).isEqualTo("changed_name");
    }

    @Test
    void lockAndLoadWithSingleIdWithClassAndIdIgnoresEvicted() {
        Owner owner = this.createOwner("owner_key-1", "owner-1");

        // Verify evicted/detached elements aren't affected
        owner.setDisplayName("detached");
        testOwnerCurator.evict(owner);
        Owner output = this.testOwnerCurator.lockAndLoad(Owner.class, owner.getId());
        assertThat(output).isNotNull();
        assertThat(output).isNotEqualTo(owner);
        assertThat(output.getDisplayName()).isEqualTo("owner-1");
        assertThat(owner.getDisplayName()).isEqualTo("detached");
    }

    @Test
    void lockAndLoadWithSingleIdWithClassAndIdRetainsFlushedChanged() {
        Owner owner = this.createOwner();
        Content content = this.createContent("c1", "content-1");

        // Verify that a flush will make the change persistent
        owner.setDisplayName("changed_name");
        testOwnerCurator.merge(owner);
        testOwnerCurator.flush();
        this.testOwnerCurator.lockAndLoad(Owner.class, owner.getId());
        assertThat(owner.getDisplayName()).isEqualTo("changed_name");
    }

    @Test
    void lockAndLoadMultiId() {
        Owner owner1 = this.createOwner("owner_key-1", "owner-1");
        Owner owner2 = this.createOwner("owner_key-2", "owner-2");
        Owner owner3 = this.createOwner("owner_key-3", "owner-3");

        // Verify we're getting the correct number of entities out
        Collection<String> input = Arrays.asList(owner1.getId(), owner2.getId(), owner3.getId());
        Collection<Owner> output = this.testOwnerCurator.lockAndLoad(input);

        assertThat(output).hasSize(3);

        // Note: the instances may be different here, but as long as they're equal (including UUID),
        // we're okay.
        for (Owner expected : Arrays.asList(owner1, owner2, owner3)) {
            boolean found = false;

            for (Owner owner : output) {
                if (expected.equals(owner)) {
                    assertThat(found).isFalse();
                    assertThat(owner.getId()).isEqualTo(expected.getId());
                    found = true;

                    // We don't break here because we're verifying we didn't receive any duplicates.
                }
            }

            assertThat(found).as("expected entity was not found in output: " + expected.getId()).isTrue();
        }
    }

    @Test
    void lockAndLoadMultiIdDoesNotRevertPropertyChange() {
        // Note: this test is based on expected caching configurations and behaviors
        // within Hibernate. If these change, this test may need to be updated/dropped
        // accordingly.

        Owner owner1 = this.createOwner("owner_key-1", "owner-1");
        Owner owner2 = this.createOwner("owner_key-2", "owner-2");
        Owner owner3 = this.createOwner("owner_key-3", "owner-3");

        // Verify that lockAndLoad's refresh reverts our name changes only where applicable
        owner1.setDisplayName("name change 1");
        owner2.setDisplayName("name change 2");
        owner3.setDisplayName("name change 3");

        Collection<String> input = Arrays.asList(owner1.getId(), owner3.getId());
        Collection<Owner> output = this.testOwnerCurator.lockAndLoad(input);

        assertThat(output).hasSize(2);
        assertThat(output).contains(owner1);
        assertThat(output).doesNotContain(owner2);
        assertThat(output).contains(owner3);
        assertThat(owner1.getDisplayName()).isEqualTo("name change 1");
        assertThat(owner2.getDisplayName()).isEqualTo("name change 2");
        assertThat(owner3.getDisplayName()).isEqualTo("name change 3");
    }

    @Test
    void lockAndLoadMultiIdDoesNotRevertUnflushedMerge() {
        // Note: this test is based on expected caching configurations and behaviors
        // within Hibernate. If these change, this test may need to be updated/dropped
        // accordingly.

        Owner owner1 = this.createOwner("owner_key-1", "owner-1");
        Owner owner2 = this.createOwner("owner_key-2", "owner-2");
        Owner owner3 = this.createOwner("owner_key-3", "owner-3");

        // Verify that even a pending merge will be reverted
        owner1.setDisplayName("name change 1");
        owner2.setDisplayName("name change 2");
        owner3.setDisplayName("name change 3");
        this.testOwnerCurator.merge(owner1);
        this.testOwnerCurator.merge(owner2);
        this.testOwnerCurator.merge(owner3);

        Collection<String> input = Arrays.asList(owner1.getId(), owner3.getId());
        Collection<Owner> output = this.testOwnerCurator.lockAndLoad(input);

        assertThat(output).hasSize(2);
        assertThat(output).contains(owner1);
        assertThat(output).doesNotContain(owner2);
        assertThat(output).contains(owner3);
        assertThat(owner1.getDisplayName()).isEqualTo("name change 1");
        assertThat(owner2.getDisplayName()).isEqualTo("name change 2");
        assertThat(owner3.getDisplayName()).isEqualTo("name change 3");
    }

    @Test
    void lockAndLoadMultiIdRetainsFlushedChanged() {
        Owner owner1 = this.createOwner("owner_key-1", "owner-1");
        Owner owner2 = this.createOwner("owner_key-2", "owner-2");
        Owner owner3 = this.createOwner("owner_key-3", "owner-3");

        // Verify that a flush will make the change persistent
        owner1.setDisplayName("name change 1");
        owner2.setDisplayName("name change 2");
        owner3.setDisplayName("name change 3");
        this.testOwnerCurator.merge(owner1);
        this.testOwnerCurator.merge(owner2);
        this.testOwnerCurator.merge(owner3);
        this.testOwnerCurator.flush();

        Collection<String> input = Arrays.asList(owner1.getId(), owner3.getId());
        Collection<Owner> output = this.testOwnerCurator.lockAndLoad(input);

        assertThat(output).hasSize(2);
        assertThat(output).contains(owner1);
        assertThat(output).doesNotContain(owner2);
        assertThat(output).contains(owner3);
        assertThat(owner1.getDisplayName()).isEqualTo("name change 1");
        assertThat(owner2.getDisplayName()).isEqualTo("name change 2");
        assertThat(owner3.getDisplayName()).isEqualTo("name change 3");
    }

    @Test
    void lockAndLoadMultiIdIgnoresEvicted() {
        Owner owner1 = this.createOwner("owner_key-1", "owner-1");
        Owner owner2 = this.createOwner("owner_key-2", "owner-2");
        Owner owner3 = this.createOwner("owner_key-3", "owner-3");

        // Verify evicted/detached elements aren't affected
        owner1.setDisplayName("name change 1");
        owner2.setDisplayName("name change 2");
        owner3.setDisplayName("name change 3");
        this.testOwnerCurator.evict(owner1);
        this.testOwnerCurator.evict(owner2);
        this.testOwnerCurator.evict(owner3);

        Collection<String> input = Arrays.asList(owner1.getId(), owner3.getId());
        Collection<Owner> output = this.testOwnerCurator.lockAndLoad(input);

        assertThat(output).hasSize(2);
        assertThat(output).doesNotContain(owner1);
        assertThat(output).doesNotContain(owner2);
        assertThat(output).doesNotContain(owner3);
        assertThat(owner1.getDisplayName()).isEqualTo("name change 1");
        assertThat(owner2.getDisplayName()).isEqualTo("name change 2");
        assertThat(owner3.getDisplayName()).isEqualTo("name change 3");

        for (Owner entity : output) {
            assertThat(entity.getDisplayName()).matches("owner-\\d");
        }
    }

    @Test
    void lockAndLoadMultiIdDoesNotReturnNullValuesForInvalidIds() {
        Owner owner1 = this.createOwner("owner_key-1", "owner-1");
        Owner owner2 = this.createOwner("owner_key-2", "owner-2");
        Owner owner3 = this.createOwner("owner_key-3", "owner-3");

        List<String> input = List.of(owner1.getId(), "invalid owner ID", owner3.getId());

        List<Owner> output = this.testOwnerCurator.lockAndLoad(input);

        assertThat(output)
            .hasSize(2)
            .contains(owner1, owner3);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void lockAndLoadMultiIdDoesNotFailWithNullOrEmptyInput(Collection<String> ids) {
        List<Owner> output = this.testOwnerCurator.lockAndLoad(ids);

        assertThat(output)
            .isEmpty();
    }

    @Test
    void lockAndLoadMultiIdWithClassAndIds() {
        Owner owner1 = this.createOwner("owner_key-1", "owner-1");
        Owner owner2 = this.createOwner("owner_key-2", "owner-2");
        Owner owner3 = this.createOwner("owner_key-3", "owner-3");

        // Verify we're getting the correct number of entities out
        Collection<String> input = Arrays.asList(owner1.getId(), owner2.getId(), owner3.getId());
        Collection<Owner> output = this.testOwnerCurator.lockAndLoad(Owner.class, input);

        assertThat(output).hasSize(3);

        // Note: the instances may be different here, but as long as they're equal (including UUID),
        // we're okay.
        for (Owner expected : Arrays.asList(owner1, owner2, owner3)) {
            boolean found = false;

            for (Owner owner : output) {
                if (expected.equals(owner)) {
                    assertThat(found).isFalse();
                    assertThat(owner.getId()).isEqualTo(expected.getId());
                    found = true;

                    // We don't break here because we're verifying we didn't receive any duplicates.
                }
            }

            assertThat(found).as("expected entity was not found in output: " + expected.getId()).isTrue();
        }
    }

    @Test
    void lockAndLoadMultiIdWithClassAndIdsDoesNotRevertPropertyChange() {
        // Note: this test is based on expected caching configurations and behaviors
        // within Hibernate. If these change, this test may need to be updated/dropped
        // accordingly.

        Owner owner1 = this.createOwner("owner_key-1", "owner-1");
        Owner owner2 = this.createOwner("owner_key-2", "owner-2");
        Owner owner3 = this.createOwner("owner_key-3", "owner-3");

        // Verify that lockAndLoad's refresh reverts our name changes only where applicable
        owner1.setDisplayName("name change 1");
        owner2.setDisplayName("name change 2");
        owner3.setDisplayName("name change 3");

        Collection<String> input = Arrays.asList(owner1.getId(), owner3.getId());
        Collection<Owner> output = this.testOwnerCurator.lockAndLoad(Owner.class, input);

        assertThat(output).hasSize(2);
        assertThat(output).contains(owner1);
        assertThat(output).doesNotContain(owner2);
        assertThat(output).contains(owner3);
        assertThat(owner1.getDisplayName()).isEqualTo("name change 1");
        assertThat(owner2.getDisplayName()).isEqualTo("name change 2");
        assertThat(owner3.getDisplayName()).isEqualTo("name change 3");
    }

    @Test
    void lockAndLoadMultiIdWithClassAndIdsDoesNotRevertUnflushedMerge() {
        // Note: this test is based on expected caching configurations and behaviors
        // within Hibernate. If these change, this test may need to be updated/dropped
        // accordingly.

        Owner owner1 = this.createOwner("owner_key-1", "owner-1");
        Owner owner2 = this.createOwner("owner_key-2", "owner-2");
        Owner owner3 = this.createOwner("owner_key-3", "owner-3");

        // Verify that even a pending merge will be reverted
        owner1.setDisplayName("name change 1");
        owner2.setDisplayName("name change 2");
        owner3.setDisplayName("name change 3");
        this.testOwnerCurator.merge(owner1);
        this.testOwnerCurator.merge(owner2);
        this.testOwnerCurator.merge(owner3);

        Collection<String> input = Arrays.asList(owner1.getId(), owner3.getId());
        Collection<Owner> output = this.testOwnerCurator.lockAndLoad(Owner.class, input);

        assertThat(output).hasSize(2);
        assertThat(output).contains(owner1);
        assertThat(output).doesNotContain(owner2);
        assertThat(output).contains(owner3);
        assertThat(owner1.getDisplayName()).isEqualTo("name change 1");
        assertThat(owner2.getDisplayName()).isEqualTo("name change 2");
        assertThat(owner3.getDisplayName()).isEqualTo("name change 3");
    }

    @Test
    void lockAndLoadMultiIdWithClassAndIdsRetainsFlushedChanged() {
        Owner owner1 = this.createOwner("owner_key-1", "owner-1");
        Owner owner2 = this.createOwner("owner_key-2", "owner-2");
        Owner owner3 = this.createOwner("owner_key-3", "owner-3");

        // Verify that a flush will make the change persistent
        owner1.setDisplayName("name change 1");
        owner2.setDisplayName("name change 2");
        owner3.setDisplayName("name change 3");
        this.testOwnerCurator.merge(owner1);
        this.testOwnerCurator.merge(owner2);
        this.testOwnerCurator.merge(owner3);
        this.testOwnerCurator.flush();

        Collection<String> input = Arrays.asList(owner1.getId(), owner3.getId());
        Collection<Owner> output = this.testOwnerCurator.lockAndLoad(Owner.class, input);

        assertThat(output).hasSize(2);
        assertThat(output).contains(owner1);
        assertThat(output).doesNotContain(owner2);
        assertThat(output).contains(owner3);
        assertThat(owner1.getDisplayName()).isEqualTo("name change 1");
        assertThat(owner2.getDisplayName()).isEqualTo("name change 2");
        assertThat(owner3.getDisplayName()).isEqualTo("name change 3");
    }

    @Test
    void lockAndLoadMultiIdWithClassAndIdsIgnoresEvicted() {
        Owner owner1 = this.createOwner("owner_key-1", "owner-1");
        Owner owner2 = this.createOwner("owner_key-2", "owner-2");
        Owner owner3 = this.createOwner("owner_key-3", "owner-3");

        // Verify evicted/detached elements aren't affected
        owner1.setDisplayName("name change 1");
        owner2.setDisplayName("name change 2");
        owner3.setDisplayName("name change 3");
        this.testOwnerCurator.evict(owner1);
        this.testOwnerCurator.evict(owner2);
        this.testOwnerCurator.evict(owner3);

        Collection<String> input = Arrays.asList(owner1.getId(), owner3.getId());
        Collection<Owner> output = this.testOwnerCurator.lockAndLoad(Owner.class, input);

        assertThat(output).hasSize(2);
        assertThat(output).doesNotContain(owner1);
        assertThat(output).doesNotContain(owner2);
        assertThat(output).doesNotContain(owner3);
        assertThat(owner1.getName()).isEqualTo("name change 1");
        assertThat(owner2.getName()).isEqualTo("name change 2");
        assertThat(owner3.getName()).isEqualTo("name change 3");

        for (Owner entity : output) {
            assertThat(entity.getName()).matches("owner-\\d");
        }
    }

    @Test
    void lockAndLoadMultiIdWithClassDoesNotReturnNullValuesForInvalidIds() {
        Owner owner1 = this.createOwner("owner_key-1", "owner-1");
        Owner owner2 = this.createOwner("owner_key-2", "owner-2");
        Owner owner3 = this.createOwner("owner_key-3", "owner-3");

        List<String> input = List.of(owner1.getId(), "invalid owner ID", owner3.getId());

        List<Owner> output = this.testOwnerCurator.lockAndLoad(Owner.class, input);

        assertThat(output)
            .hasSize(2)
            .contains(owner1, owner3);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void lockAndLoadMultiIdWithClassDoesNotFailWithNullOrEmptyInput(Collection<String> ids) {
        List<Owner> output = this.testOwnerCurator.lockAndLoad(Owner.class, ids);

        assertThat(output)
            .isEmpty();
    }

    @Test
    void getPrimaryKeyName() {
        String environmentPrimaryKeyName = this.testEnvironmentCurator.getPrimaryKeyName();
        String ownerPrimaryKeyName = this.testOwnerCurator.getPrimaryKeyName();

        assertThat(environmentPrimaryKeyName).isEqualTo("id");
        assertThat(ownerPrimaryKeyName).isEqualTo("id");
    }

    @Test
    void exists() {
        Owner owner = this.createOwner("ownerPrimaryKey", "owner-1");
        Environment environment = this.createEnvironment(owner,
            "SomeId", "fooBar", null, null, null);

        assertThat(this.testOwnerCurator.exists(owner.getId())).isTrue();
        assertThat(this.testOwnerCurator.exists("randomOwnerId")).isFalse();
        assertThat(this.environmentCurator.exists(environment.getId())).isTrue();
        assertThat(this.environmentCurator.exists("randomEnvId")).isFalse();
    }

    @Test
    void checkQueryArgumentCollection() {
        List<Double> collection = Stream.generate(Math::random)
            .limit(5)
            .collect(Collectors.toList());

        TestHibernateCurator<?> curator = new TestHibernateCurator<>(Owner.class);
        boolean result = curator.checkQueryArgumentCollection(collection);

        assertThat(result).isTrue();
    }

    @Test
    void checkQueryArgumentCollectionWithNull() {
        TestHibernateCurator<?> curator = new TestHibernateCurator<>(Owner.class);
        boolean result = curator.checkQueryArgumentCollection(null);

        assertThat(result).isFalse();
    }

    @Test
    void checkQueryArgumentCollectionWithEmpty() {
        List<?> collection = Collections.emptyList();

        TestHibernateCurator<?> curator = new TestHibernateCurator<>(Owner.class);
        boolean result = curator.checkQueryArgumentCollection(collection);

        assertThat(result).isFalse();
    }

    @Test
    void checkQueryArgumentCollectionFailsWithTooManyElements() {
        List<Double> collection = Stream.generate(Math::random)
            .limit(QueryArguments.COLLECTION_SIZE_LIMIT + 1)
            .collect(Collectors.toList());

        TestHibernateCurator<?> curator = new TestHibernateCurator<>(Owner.class);
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> curator.checkQueryArgumentCollection(collection));
    }

    @Test
    void getSecurityPredicateWithNoPrincipal() {
        TestHibernateCurator<?> curator = spy(new TestHibernateCurator<>(Owner.class));
        doReturn(null).when(curator).getPrincipal();

        CriteriaBuilder criteriaBuilder = this.getEntityManager().getCriteriaBuilder();
        CriteriaQuery<Owner> criteriaQuery = criteriaBuilder.createQuery(Owner.class);
        Root<Owner> root = criteriaQuery.from(Owner.class);

        Predicate result = curator.getSecurityPredicate(Owner.class, criteriaBuilder, root);

        assertThat(result).isNull();
    }

    private Principal mockPrincipal(boolean superAdmin, Permission... permissions) {
        Principal principal = mock(Principal.class);

        List<Permission> plist = permissions != null && permissions.length > 0 ?
            Arrays.asList(permissions) :
            (new LinkedList<>());

        doReturn(superAdmin).when(principal).hasFullAccess();
        doReturn(plist).when(principal).getPermissions();

        return principal;
    }

    @Test
    void getSecurityPredicateWithSuperAdminPrincipal() {
        Principal mockPrincipal = this.mockPrincipal(true);

        TestHibernateCurator<?> curator = spy(new TestHibernateCurator<>(Owner.class));
        this.injectMembers(curator);
        doReturn(mockPrincipal).when(curator).getPrincipal();

        CriteriaBuilder criteriaBuilder = this.getEntityManager().getCriteriaBuilder();
        CriteriaQuery<Owner> criteriaQuery = criteriaBuilder.createQuery(Owner.class);
        Root<Owner> root = criteriaQuery.from(Owner.class);

        Predicate result = curator.getSecurityPredicate(Owner.class, criteriaBuilder, root);

        assertThat(result).isNull();
    }

    @Test
    void getSecurityPredicateWithNoRestrictivePermissions() {
        Permission mockPermission1 = mock(Permission.class);
        Permission mockPermission2 = mock(Permission.class);
        // impl note: we don't need to do anything more with these permission mocks, as the
        // default non-restrictive result is null already.
        Principal mockPrincipal = this.mockPrincipal(false, mockPermission1, mockPermission2);

        TestHibernateCurator<?> curator = spy(new TestHibernateCurator<>(Owner.class));
        this.injectMembers(curator);
        doReturn(mockPrincipal).when(curator).getPrincipal();

        CriteriaBuilder criteriaBuilder = this.getEntityManager().getCriteriaBuilder();
        CriteriaQuery<Owner> criteriaQuery = criteriaBuilder.createQuery(Owner.class);
        Root<Owner> root = criteriaQuery.from(Owner.class);

        Predicate result = curator.getSecurityPredicate(Owner.class, criteriaBuilder, root);

        assertThat(result).isNull();
    }

    @Test
    void getSecurityPredicateWithSingleRestrictivePermission() {
        Permission mockPermission1 = mock(Permission.class);
        Permission mockPermission2 = mock(Permission.class);
        Principal mockPrincipal = this.mockPrincipal(false, mockPermission1, mockPermission2);

        TestHibernateCurator<?> curator = spy(new TestHibernateCurator<>(Owner.class));
        this.injectMembers(curator);
        doReturn(mockPrincipal).when(curator).getPrincipal();

        CriteriaBuilder criteriaBuilder = this.getEntityManager().getCriteriaBuilder();
        CriteriaQuery<Owner> criteriaQuery = criteriaBuilder.createQuery(Owner.class);
        Root<Owner> root = criteriaQuery.from(Owner.class);

        Predicate permissionPredicate = criteriaBuilder.equal(root.get(Owner_.key), "some key");

        doReturn(permissionPredicate).when(mockPermission2)
            .getQueryRestriction(Owner.class, criteriaBuilder, root);

        Predicate result = curator.getSecurityPredicate(Owner.class, criteriaBuilder, root);

        assertThat(result).isNotNull();

        if (result != permissionPredicate) {
            // If the predicate wasn't passed through, it needs to be wrapped in an OR like
            // the multi-predicate case.
            assertThat(result.getOperator()).isEqualTo(Predicate.BooleanOperator.OR);
            assertThat(result.getExpressions()).hasSize(1);
            assertThat(result.getExpressions()).contains(permissionPredicate);
        }
        else {
            // In this single-predicate case, that one predicate being passed through is valid
        }
    }

    @Test
    void getSecurityPredicateWithMultipleRestrictivePermissions() {
        Permission mockPermission1 = mock(Permission.class);
        Permission mockPermission2 = mock(Permission.class);
        Principal mockPrincipal = this.mockPrincipal(false, mockPermission1, mockPermission2);

        TestHibernateCurator<?> curator = spy(new TestHibernateCurator<>(Owner.class));
        this.injectMembers(curator);
        doReturn(mockPrincipal).when(curator).getPrincipal();

        CriteriaBuilder criteriaBuilder = this.getEntityManager().getCriteriaBuilder();
        CriteriaQuery<Owner> criteriaQuery = criteriaBuilder.createQuery(Owner.class);
        Root<Owner> root = criteriaQuery.from(Owner.class);

        Predicate permissionPredicate1 = criteriaBuilder.equal(root.get(Owner_.id), "some id");
        Predicate permissionPredicate2 = criteriaBuilder.equal(root.get(Owner_.key), "some key");

        doReturn(permissionPredicate1).when(mockPermission1)
            .getQueryRestriction(Owner.class, criteriaBuilder, root);
        doReturn(permissionPredicate2).when(mockPermission2)
            .getQueryRestriction(Owner.class, criteriaBuilder, root);

        Predicate result = curator.getSecurityPredicate(Owner.class, criteriaBuilder, root);

        assertThat(result).isNotNull();
        assertThat(result.getOperator()).isEqualTo(Predicate.BooleanOperator.OR);
        assertThat(result.getExpressions()).hasSize(2);
        assertThat(result.getExpressions()).contains(permissionPredicate1);
        assertThat(result.getExpressions()).contains(permissionPredicate2);
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @EnumSource(value = LockModeType.class, names = { "PESSIMISTIC_READ", "PESSIMISTIC_WRITE" })
    void getSystemLock(LockModeType lockMode) {
        String lockId = "test_lock";

        this.ownerCurator.getSystemLock(lockId, lockMode);

        SystemLock lock = this.getEntityManager()
            .find(SystemLock.class, lockId);

        assertThat(lock).isNotNull();
        assertThat(this.getEntityManager().getLockMode(lock)).isEqualTo(lockMode);
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @EnumSource(value = LockModeType.class, names = { "PESSIMISTIC_READ", "PESSIMISTIC_WRITE" })
    void getSystemLockIsReentrant(LockModeType lockMode) {
        this.ownerCurator.getSystemLock("test_lock", lockMode);
        this.ownerCurator.getSystemLock("test_lock", lockMode);
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @EnumSource(value = LockModeType.class, names = { "PESSIMISTIC_READ", "PESSIMISTIC_WRITE" },
        mode = EnumSource.Mode.EXCLUDE)
    void getSystemLockRequiresPessimisticLock(LockModeType lockMode) {
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> this.ownerCurator
            .getSystemLock("test_lock", lockMode));
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @NullAndEmptySource
    void getSystemLockRequiresLockName(String lockName) {
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> this.ownerCurator
            .getSystemLock(lockName, LockModeType.PESSIMISTIC_READ));
    }

    @Test
    void getSystemLockRequiresLockMode() {
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> this.ownerCurator
            .getSystemLock("test_lock", null));
    }

    @Test
    void takeSubListWithQueryArgumentAndNullOffset() {
        QueryArguments argument = new QueryArguments<>();
        argument.setLimit(1);

        List<Owner> expected = List.of(new Owner());

        List<Owner> actual = this.ownerCurator.takeSubList(argument, expected);

        assertThat(actual).isEqualTo(expected);
    }

    @Test
    void takeSubListWithQueryArgumentAndNullLimit() {
        QueryArguments argument = new QueryArguments<>();
        argument.setOffset(1);

        List<Owner> expected = List.of(new Owner());

        List<Owner> actual = this.ownerCurator.takeSubList(argument, expected);

        assertThat(actual).isEqualTo(expected);
    }

    @Test
    void takeSubListWithQueryArgumentAndEmptyResults() {
        QueryArguments argument = new QueryArguments<>()
            .setOffset(1)
            .setLimit(10);

        List<Owner> actual = this.ownerCurator.takeSubList(argument, new ArrayList<>());

        assertThat(actual).hasSize(0);
    }

    @Test
    void takeSubListWithQueryArgumentAndNullResults() {
        QueryArguments argument = new QueryArguments<>()
            .setOffset(1)
            .setLimit(10);

        List<Owner> actual = this.ownerCurator.takeSubList(argument, null);

        assertThat(actual).isNull();
    }

    @Test
    void takeSubListWithQueryArgument() {
        QueryArguments argument = new QueryArguments<>()
            .setOffset(1)
            .setLimit(3);

        Owner owner1 = TestUtil.createOwner();
        Owner owner2 = TestUtil.createOwner();
        Owner owner3 = TestUtil.createOwner();
        Owner owner4 = TestUtil.createOwner();
        Owner owner5 = TestUtil.createOwner();
        Owner owner6 = TestUtil.createOwner();

        List<Owner> owners = new LinkedList<>();
        owners.add(owner1);
        owners.add(owner2);
        owners.add(owner3);
        owners.add(owner4);
        owners.add(owner5);
        owners.add(owner6);

        List<Owner> actual = this.ownerCurator.takeSubList(argument, owners);

        assertThat(actual)
            .containsExactlyInAnyOrder(owner1, owner2, owner3);
    }

    @Test
    void buildQueryArgumentInPredicateWithNullPath() {
        Optional<Predicate> actual = ownerCurator
            .buildQueryArgumentInPredicate(null, List.of(TestUtil.randomString()));

        assertThat(actual)
            .isEmpty();
    }

    @Test
    void buildQueryArgumentInPredicateWithNullCollection() {
        CriteriaBuilder builder = this.getEntityManager().getCriteriaBuilder();
        CriteriaQuery<Owner> query = builder.createQuery(Owner.class);
        Root<Owner> root = query.from(Owner.class);

        Optional<Predicate> actual = ownerCurator.buildQueryArgumentInPredicate(root, null);

        assertThat(actual)
            .isEmpty();
    }

    @Test
    void buildQueryArgumentInPredicateWithEmptyCollection() {
        CriteriaBuilder builder = this.getEntityManager().getCriteriaBuilder();
        CriteriaQuery<Owner> query = builder.createQuery(Owner.class);
        Root<Owner> root = query.from(Owner.class);

        Optional<Predicate> actual = ownerCurator.buildQueryArgumentInPredicate(root, List.of());

        assertThat(actual)
            .isEmpty();
    }

    @Test
    void buildQueryArgumentInPredicate() {
        CriteriaBuilder builder = this.getEntityManager().getCriteriaBuilder();
        CriteriaQuery<Owner> query = builder.createQuery(Owner.class);
        Root<Owner> root = query.from(Owner.class);

        List<String> ids = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            ids.add(TestUtil.randomString());
        }

        Optional<Predicate> actual = ownerCurator.buildQueryArgumentInPredicate(root.get("id"), ids);
        assertThat(actual)
            .containsInstanceOf(Predicate.class);
    }

    @Test
    void buildQueryArgumentInPredicateWithCollectionExceedingMaxSize() {
        CriteriaBuilder builder = this.getEntityManager().getCriteriaBuilder();
        CriteriaQuery<Owner> query = builder.createQuery(Owner.class);
        Root<Owner> root = query.from(Owner.class);

        List<String> ids = new ArrayList<>();
        for (int i = 0; i < QueryArguments.COLLECTION_SIZE_LIMIT + 10; i++) {
            ids.add(TestUtil.randomString());
        }

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> ownerCurator
            .buildQueryArgumentInPredicate(root, ids));
    }

}
