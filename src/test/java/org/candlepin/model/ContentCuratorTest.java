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
import static org.junit.jupiter.api.Assertions.assertIterableEquals;

import org.candlepin.test.DatabaseTestFixture;
import org.candlepin.test.TestUtil;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceException;


/**
 * ContentCuratorTest
 */
class ContentCuratorTest extends DatabaseTestFixture {

    private Product createProductWithContent(Owner owner, Content... contents) {
        String productId = "test-product-" + TestUtil.randomInt();
        Product product = TestUtil.createProduct(productId, productId);

        if (contents != null && contents.length > 0) {
            for (Content content : contents) {
                product.addContent(content, true);
            }
        }

        return this.createProduct(product);
    }

    @Test
    void cannotPersistIdenticalProducts() {
        Content c1 = new Content("test-content")
            .setName("test-content")
            .setType("content-type")
            .setLabel("content-label")
            .setVendor("content-vendor");

        this.contentCurator.create(c1, true);
        this.contentCurator.clear();

        Content c2 = new Content("test-content")
            .setName("test-content")
            .setType("content-type")
            .setLabel("content-label")
            .setVendor("content-vendor");

        assertThatExceptionOfType(PersistenceException.class).isThrownBy(() -> this.contentCurator.create(c2, true));
    }

    /**
     * Creates and persists a very basic content using the given content ID and namespace. If the
     * namespace is null or empty, the content will be created in the global namespace.
     *
     * @param contentId
     *  the string to use for the content ID and name
     *
     * @param namespace
     *  the namespace in which to create the content
     *
     * @return
     *  the newly created content
     */
    private Content createNamespacedContent(String contentId, String namespace) {
        Content content = new Content(contentId)
            .setName(contentId)
            .setLabel(contentId + "-label")
            .setType(contentId + "-type")
            .setVendor(contentId + "-vendor")
            .setNamespace(namespace);

        return this.createContent(content);
    }

    private Content createContentWithRequiredProductIds(String contentId,
        Collection<String> requiredProductIds) {

        Content content = new Content(contentId)
            .setName(contentId)
            .setLabel(contentId + "-label")
            .setType(contentId + "-type")
            .setVendor(contentId + "-vendor");

        if (requiredProductIds != null) {
            content.setModifiedProductIds(requiredProductIds);
        }

        return this.createContent(content);
    }

    private static Stream<Arguments> lockModeTypeSource() {
        return Stream.of(
            Arguments.of((LockModeType) null),
            Arguments.of(LockModeType.NONE),
            Arguments.of(LockModeType.OPTIMISTIC),
            Arguments.of(LockModeType.PESSIMISTIC_READ),
            Arguments.of(LockModeType.PESSIMISTIC_WRITE),
            Arguments.of(LockModeType.READ),
            Arguments.of(LockModeType.WRITE));
    }

    @Test
    void getContentById() {
        Content content1 = this.createNamespacedContent("test_content-1", null); // global namespace
        Content content2 = this.createNamespacedContent("test_content-2", "namespace-1");
        Content content3 = this.createNamespacedContent("test_content-3", "namespace-2");

        Content output = this.contentCurator.getContentById(content2.getNamespace(), content2.getId());
        assertThat(output).isEqualTo(content2);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "namespace-1")
    void getContentByIdRestrictsLookupToNamespace(String namespace) {
        String id = "test_content-1";

        Content content1 = this.createNamespacedContent(id, namespace);
        Content content2 = this.createNamespacedContent(id, "namespace-2");

        if (namespace != null && !namespace.isEmpty()) {
            Content content3 = this.createNamespacedContent(id, null);
        }

        Content output = this.contentCurator.getContentById(namespace, id);
        assertThat(output).isEqualTo(content1);
    }

    @Test
    void getContentByIdDoesNotFallBackToGlobalNamespace() {
        Content content1 = this.createNamespacedContent("test_content-1", null);

        Content output = this.contentCurator.getContentById("namespace-1", content1.getId());
        assertThat(output).isNull();
    }

    @Test
    void getContentByIdHandlesNullContentId() {
        Content content1 = this.createNamespacedContent("test_content-1", null);
        Content content2 = this.createNamespacedContent("test_content-1", "namespace-1");

        Content output = this.contentCurator.getContentById("namespace-1", null);
        assertThat(output).isNull();
    }

    @ParameterizedTest
    @MethodSource("lockModeTypeSource")
    void getContentByIdWithLockMode(LockModeType lockMode) {
        String id = "test_content-1";

        Content content1 = this.createNamespacedContent(id, null); // global namespace
        Content content2 = this.createNamespacedContent(id, "namespace-1");
        Content content3 = this.createNamespacedContent("test_content-2", "namespace-1");
        Content content4 = this.createNamespacedContent(id, "namespace-2");

        Content output = this.contentCurator.getContentById(content2.getNamespace(), id, lockMode);
        assertThat(output).isEqualTo(content2);
    }

    @Test
    void getContentsByIds() {
        Content content1 = this.createNamespacedContent("test_content-1", null); // global namespace
        Content content2 = this.createNamespacedContent("test_content-2", "namespace-1");
        Content content3 = this.createNamespacedContent("test_content-3", "namespace-1");
        Content content4 = this.createNamespacedContent("test_content-4", "namespace-2");

        String namespace = "namespace-1";
        List<String> ids = List.of(content2.getId(), content3.getId(), content4.getId());

        Map<String, Content> expected = Map.of(
            content2.getId(), content2,
            content3.getId(), content3);

        Map<String, Content> output = this.contentCurator.getContentsByIds(namespace, ids);
        assertThat(output)
            .containsExactlyInAnyOrderEntriesOf(expected);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "namespace-1")
    void getContentsByIdsRestrictsLookupToNamespace(String namespace) {
        Map<String, List<Content>> contentMap = new HashMap<>();

        for (String ns : List.of("", "namespace-1", "namespace-2")) {
            Content content1 = this.createNamespacedContent("test_content-1", ns);
            Content content2 = this.createNamespacedContent("test_content-2", ns);
            Content content3 = this.createNamespacedContent("test_content-3", ns);

            contentMap.put(ns, List.of(content1, content2, content3));
        }

        List<String> ids = List.of("test_content-1", "test_content-3", "test_content-404");

        Map<String, Content> expected = contentMap.get(namespace != null ? namespace : "")
            .stream()
            .filter(entity -> ids.contains(entity.getId()))
            .collect(Collectors.toMap(Content::getId, Function.identity()));

        Map<String, Content> output = this.contentCurator.getContentsByIds(namespace, ids);

        assertThat(output)
            .containsExactlyInAnyOrderEntriesOf(expected);
    }

    @Test
    void getContentsByIdsDoesNotFallBackToGlobalNamespace() {
        Content content1 = this.createNamespacedContent("test_content-1", null);
        Content content2 = this.createNamespacedContent("test_content-2", "namespace-1");

        Map<String, Content> output = this.contentCurator.getContentsByIds("namespace-1",
            List.of(content1.getId()));

        assertThat(output)
            .isEmpty();
    }

    @Test
    void getContentsByIdsHandlesNullCollection() {
        Content content1 = this.createNamespacedContent("test_content-1", null);
        Content content2 = this.createNamespacedContent("test_content-1", "namespace-1");

        Map<String, Content> output = this.contentCurator.getContentsByIds("namespace-1", null);

        assertThat(output)
            .isEmpty();
    }

    @Test
    void getContentsByIdsHandlesNullElements() {
        Content content1 = this.createNamespacedContent("test_content-1", null);
        Content content2 = this.createNamespacedContent("test_content-1", "namespace-1");

        List<String> ids = Arrays.asList("test_content-1", null);

        Map<String, Content> output = this.contentCurator.getContentsByIds("namespace-1", ids);

        assertThat(output)
            .hasSize(1)
            .containsEntry(content2.getId(), content2);
    }

    @ParameterizedTest
    @MethodSource("lockModeTypeSource")
    void getContentsByIdsWithLockMode(LockModeType lockMode) {
        Content content1nsG = this.createNamespacedContent("test_content-1", null);
        Content content1ns1 = this.createNamespacedContent("test_content-1", "namespace-1");
        Content content1ns2 = this.createNamespacedContent("test_content-1", "namespace-2");
        Content content2nsG = this.createNamespacedContent("test_content-2", null);
        Content content2ns1 = this.createNamespacedContent("test_content-2", "namespace-1");
        Content content2ns2 = this.createNamespacedContent("test_content-2", "namespace-2");
        Content content3nsG = this.createNamespacedContent("test_content-3", null);
        Content content3ns1 = this.createNamespacedContent("test_content-3", "namespace-1");
        Content content3ns2 = this.createNamespacedContent("test_content-3", "namespace-2");

        List<String> ids = List.of("test_content-1", "test_content-2", "test_content-404");
        Map<String, Content> expected = Map.of(
            content1ns1.getId(), content1ns1,
            content2ns1.getId(), content2ns1);

        Map<String, Content> output = this.contentCurator.getContentsByIds("namespace-1", ids, lockMode);

        assertThat(output)
            .containsExactlyInAnyOrderEntriesOf(expected);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { "namespace-1", "bad_namespace" })
    void getContentsByNamespaceRestrictsLookupToNamespace(String namespace) {
        Map<String, List<Content>> contentMap = new HashMap<>();

        for (String ns : List.of("", "namespace-1", "namespace-2")) {
            Content content1 = this.createNamespacedContent("test_content-1", ns);
            Content content2 = this.createNamespacedContent("test_content-2", ns);
            Content content3 = this.createNamespacedContent("test_content-3", ns);

            contentMap.put(ns, List.of(content1, content2, content3));
        }

        List<Content> expected = contentMap.getOrDefault(namespace != null ? namespace : "", List.of());

        List<Content> output = this.contentCurator.getContentsByNamespace(namespace);

        assertThat(output)
            .containsExactlyInAnyOrderElementsOf(expected);
    }

    @ParameterizedTest
    @MethodSource("lockModeTypeSource")
    void getContentsByNamespaceWithLockMode(LockModeType lockMode) {
        Content content1nsG = this.createNamespacedContent("test_content-1", null);
        Content content1ns1 = this.createNamespacedContent("test_content-1", "namespace-1");
        Content content1ns2 = this.createNamespacedContent("test_content-1", "namespace-2");
        Content content2nsG = this.createNamespacedContent("test_content-2", null);
        Content content2ns2 = this.createNamespacedContent("test_content-2", "namespace-2");
        Content content3nsG = this.createNamespacedContent("test_content-3", null);
        Content content3ns1 = this.createNamespacedContent("test_content-3", "namespace-1");
        Content content3ns2 = this.createNamespacedContent("test_content-3", "namespace-2");

        List<Content> expected = List.of(content1ns1, content3ns1);

        List<Content> output = this.contentCurator.getContentsByNamespace("namespace-1", lockMode);

        assertThat(output)
            .containsExactlyInAnyOrderElementsOf(expected);
    }

    @Test
    void resolveContentId() {
        Content content1nsG = this.createNamespacedContent("test_content-1", null);
        Content content1ns1 = this.createNamespacedContent("test_content-1", "namespace-1");
        Content content1ns2 = this.createNamespacedContent("test_content-1", "namespace-2");
        Content content2nsG = this.createNamespacedContent("test_content-2", null);
        Content content2ns1 = this.createNamespacedContent("test_content-2", "namespace-1");
        Content content2ns2 = this.createNamespacedContent("test_content-2", "namespace-2");

        Content output = this.contentCurator.resolveContentId(content1ns1.getNamespace(),
            content2ns1.getId());

        assertThat(output).isEqualTo(content2ns1);
    }

    @Test
    void resolveContentIdFallsBackToGlobalNamespace() {
        Content content1nsG = this.createNamespacedContent("test_content-1", null);
        Content content1ns2 = this.createNamespacedContent("test_content-1", "namespace-2");

        Content output = this.contentCurator.resolveContentId("namespace-1", content1nsG.getId());
        assertThat(output).isEqualTo(content1nsG);
    }

    @Test
    void resolveContentIdDoesNotFallbackFromGlobalNamespace() {
        Content content1nsG = this.createNamespacedContent("test_content-1", null);
        Content content1ns1 = this.createNamespacedContent("test_content-1", "namespace-1");
        Content content1ns2 = this.createNamespacedContent("test_content-1", "namespace-2");

        Content output = this.contentCurator.resolveContentId(null, content1nsG.getId());
        assertThat(output).isEqualTo(content1nsG);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { "test_content-404" })
    void resolveContentIdHandlesInvalidContentIds(String id) {
        Content content1nsG = this.createNamespacedContent("test_content-1", null);
        Content content1ns1 = this.createNamespacedContent("test_content-1", "namespace-1");
        Content content1ns2 = this.createNamespacedContent("test_content-1", "namespace-2");

        Content output = this.contentCurator.resolveContentId("namespace-1", id);
        assertThat(output).isNull();
    }

    @ParameterizedTest
    @MethodSource("lockModeTypeSource")
    void resolveContentIdWithLockMode(LockModeType lockMode) {
        Content content1nsG = this.createNamespacedContent("test_content-1", null);
        Content content1ns1 = this.createNamespacedContent("test_content-1", "namespace-1");
        Content content1ns2 = this.createNamespacedContent("test_content-1", "namespace-2");
        Content content2nsG = this.createNamespacedContent("test_content-2", null);
        Content content2ns1 = this.createNamespacedContent("test_content-2", "namespace-1");
        Content content2ns2 = this.createNamespacedContent("test_content-2", "namespace-2");

        Content output = this.contentCurator.resolveContentId("namespace-1", "test_content-1", lockMode);

        assertThat(output).isEqualTo(content1ns1);
    }

    @Test
    void resolveContentIds() {
        Content content1 = this.createNamespacedContent("test_content-1", null); // global namespace
        Content content2 = this.createNamespacedContent("test_content-2", "namespace-1");
        Content content3 = this.createNamespacedContent("test_content-3", "namespace-1");
        Content content4 = this.createNamespacedContent("test_content-4", "namespace-2");

        String namespace = "namespace-1";
        List<String> ids = List.of(content2.getId(), content3.getId(), content4.getId());

        Map<String, Content> expected = Map.of(
            content2.getId(), content2,
            content3.getId(), content3);

        Map<String, Content> output = this.contentCurator.resolveContentIds(namespace, ids);
        assertThat(output)
            .containsExactlyInAnyOrderEntriesOf(expected);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { "namespace-1", "namespace-404" })
    void resolveContentIdsPrefersSpecifiedNamespaceOverGlobal(String namespace) {
        Map<String, List<Content>> contentMap = new HashMap<>();

        for (String ns : List.of("", "namespace-1", "namespace-2")) {
            Content content1 = this.createNamespacedContent("test_content-1", ns);
            Content content2 = this.createNamespacedContent("test_content-2", ns);
            Content content3 = this.createNamespacedContent("test_content-3", ns);

            contentMap.put(ns, List.of(content1, content2, content3));
        }

        List<String> ids = List.of("test_content-1", "test_content-3", "test_content-404");

        List<Content> expectedContents = contentMap.get(namespace != null ? namespace : "");
        if (expectedContents == null) {
            expectedContents = contentMap.get("");
        }

        Map<String, Content> expected = expectedContents.stream()
            .filter(entity -> ids.contains(entity.getId()))
            .collect(Collectors.toMap(Content::getId, Function.identity()));

        Map<String, Content> output = this.contentCurator.resolveContentIds(namespace, ids);

        assertThat(output)
            .containsExactlyInAnyOrderEntriesOf(expected);
    }

    @Test
    void resolveContentIdsCanFallBackToGlobalNamespace() {
        Content content1 = this.createNamespacedContent("test_content-1", null);
        Content content2 = this.createNamespacedContent("test_content-2", "namespace-1");

        Map<String, Content> output = this.contentCurator.resolveContentIds("namespace-1",
            List.of(content1.getId(), content2.getId()));

        assertThat(output)
            .hasSize(2)
            .containsEntry(content1.getId(), content1)
            .containsEntry(content2.getId(), content2);
    }

    @Test
    void resolveContentIdsHandlesNullCollection() {
        Content content1 = this.createNamespacedContent("test_content-1", null);
        Content content2 = this.createNamespacedContent("test_content-1", "namespace-1");

        Map<String, Content> output = this.contentCurator.resolveContentIds("namespace-1", null);

        assertThat(output)
            .isEmpty();
    }

    @Test
    void resolveContentIdsHandlesNullElements() {
        Content content1 = this.createNamespacedContent("test_content-1", null);
        Content content2 = this.createNamespacedContent("test_content-1", "namespace-1");

        List<String> ids = Arrays.asList("test_content-1", null);

        Map<String, Content> output = this.contentCurator.resolveContentIds("namespace-1", ids);

        assertThat(output)
            .hasSize(1)
            .containsEntry(content2.getId(), content2);
    }

    @ParameterizedTest
    @MethodSource("lockModeTypeSource")
    void resolveContentIdsWithLockMode(LockModeType lockMode) {
        Content content1nsG = this.createNamespacedContent("test_content-1", null);
        Content content1ns1 = this.createNamespacedContent("test_content-1", "namespace-1");
        Content content1ns2 = this.createNamespacedContent("test_content-1", "namespace-2");
        Content content2nsG = this.createNamespacedContent("test_content-2", null);
        Content content2ns2 = this.createNamespacedContent("test_content-2", "namespace-2");
        Content content3nsG = this.createNamespacedContent("test_content-3", null);
        Content content3ns1 = this.createNamespacedContent("test_content-3", "namespace-1");
        Content content3ns2 = this.createNamespacedContent("test_content-3", "namespace-2");

        List<String> ids = List.of("test_content-1", "test_content-2", "test_content-404");
        Map<String, Content> expected = Map.of(
            content1ns1.getId(), content1ns1,
            content2nsG.getId(), content2nsG);

        Map<String, Content> output = this.contentCurator.resolveContentIds("namespace-1", ids, lockMode);

        assertThat(output)
            .containsExactlyInAnyOrderEntriesOf(expected);
    }

    @Test
    void resolveContentsByNamespaceRestrictsLookupToNamespace() {
        Content content1nsG = this.createNamespacedContent("test_content-1", null);
        Content content1ns1 = this.createNamespacedContent("test_content-1", "namespace-1");
        Content content1ns2 = this.createNamespacedContent("test_content-1", "namespace-2");
        Content content2nsG = this.createNamespacedContent("test_content-2", null);
        Content content2ns1 = this.createNamespacedContent("test_content-2", "namespace-1");
        Content content2ns2 = this.createNamespacedContent("test_content-2", "namespace-2");
        Content content3nsG = this.createNamespacedContent("test_content-3", null);
        Content content3ns1 = this.createNamespacedContent("test_content-3", "namespace-1");
        Content content3ns2 = this.createNamespacedContent("test_content-3", "namespace-2");

        List<Content> expected = List.of(content1ns1, content2ns1, content3ns1);

        Collection<Content> output = this.contentCurator.resolveContentsByNamespace("namespace-1");

        assertThat(output)
            .containsExactlyInAnyOrderElementsOf(expected);
    }

    @Test
    void resolveContentsByNamespaceFallsBackToGlobalNamespace() {
        Content content1nsG = this.createNamespacedContent("test_content-1", null);
        Content content1ns1 = this.createNamespacedContent("test_content-1", "namespace-1");
        Content content2nsG = this.createNamespacedContent("test_content-2", null);
        Content content3nsG = this.createNamespacedContent("test_content-3", null);
        Content content3ns1 = this.createNamespacedContent("test_content-3", "namespace-1");

        List<Content> expected = List.of(content1ns1, content2nsG, content3ns1);

        Collection<Content> output = this.contentCurator.resolveContentsByNamespace("namespace-1");

        assertThat(output)
            .containsExactlyInAnyOrderElementsOf(expected);
    }

    @Test
    void resolveContentsByNamespaceWithGlobalNamespaceHasNoFallback() {
        Content content1nsG = this.createNamespacedContent("test_content-1", null);
        Content content1ns1 = this.createNamespacedContent("test_content-1", "namespace-1");
        Content content2nsG = this.createNamespacedContent("test_content-2", null);
        Content content3nsG = this.createNamespacedContent("test_content-3", null);
        Content content3ns1 = this.createNamespacedContent("test_content-3", "namespace-1");

        List<Content> expected = List.of(content1nsG, content2nsG, content3nsG);

        Collection<Content> output = this.contentCurator.resolveContentsByNamespace(null);

        assertThat(output)
            .containsExactlyInAnyOrderElementsOf(expected);
    }

    @ParameterizedTest
    @MethodSource("lockModeTypeSource")
    void resolveContentsByNamespaceWithLockMode(LockModeType lockMode) {
        Content content1nsG = this.createNamespacedContent("test_content-1", null);
        Content content1ns1 = this.createNamespacedContent("test_content-1", "namespace-1");
        Content content1ns2 = this.createNamespacedContent("test_content-1", "namespace-2");
        Content content2nsG = this.createNamespacedContent("test_content-2", null);
        Content content2ns2 = this.createNamespacedContent("test_content-2", "namespace-2");
        Content content3ns1 = this.createNamespacedContent("test_content-3", "namespace-1");

        List<Content> expected = List.of(content1ns1, content2nsG, content3ns1);

        Collection<Content> output = this.contentCurator.resolveContentsByNamespace("namespace-1", lockMode);

        assertThat(output)
            .containsExactlyInAnyOrderElementsOf(expected);
    }

    @Test
    void bulkDeleteByUuids() {
        Content content1 = this.createContent();
        Content content2 = this.createContent();
        Content content3 = this.createContent();

        this.contentCurator.flush();
        this.contentCurator.clear();

        assertIterableEquals(List.of(content1, content2, content3), this.contentCurator
            .getContentsByUuids(List.of(content1.getUuid(), content2.getUuid(), content3.getUuid())));

        this.contentCurator.flush();
        this.contentCurator.clear();

        int output = this.contentCurator.bulkDeleteByUuids(Set.of(content1.getUuid(), content2.getUuid()));
        assertThat(output).isEqualTo(2);

        assertIterableEquals(List.of(content3), this.contentCurator
            .getContentsByUuids(List.of(content1.getUuid(), content2.getUuid(), content3.getUuid())));
    }

    @Test
    void bulkDeleteByUuidsCascadesToChildren() {
        // Impl note: aside from the required fields, we *must* set some modified/required product IDs
        // to populate the child collection table for this test.

        Content content1 = new Content("test_content-1")
            .setName("test content 1")
            .setLabel("test_content-1")
            .setType("content-type")
            .setVendor("test vendor")
            .setModifiedProductIds(Set.of("pid1", "pid2", "pid3"));

        Content content2 = new Content("test_content-2")
            .setName("test content 2")
            .setLabel("test_content-2")
            .setType("content-type")
            .setVendor("test vendor")
            .setModifiedProductIds(Set.of("pid1", "pid2", "pid3"));

        content1 = this.contentCurator.create(content1);
        content2 = this.contentCurator.create(content2);

        this.contentCurator.flush();
        this.contentCurator.clear();

        int output = this.contentCurator.bulkDeleteByUuids(Set.of(content1.getUuid(), content2.getUuid()));
        assertThat(output).isEqualTo(2);

        assertThat(this.contentCurator.get(content1.getUuid())).isNull();
        assertThat(this.contentCurator.get(content2.getUuid())).isNull();
    }

    @Test
    void bulkDeleteByUuidsHandlesEmptyInput() {
        int output = this.contentCurator.bulkDeleteByUuids(Set.of());
        assertThat(output).isZero();
    }

    @Test
    void bulkDeleteByUuidsHandlesNullInput() {
        int output = this.contentCurator.bulkDeleteByUuids(null);
        assertThat(output).isZero();
    }

    @Test
    void getProductsReferencingContent() {
        Owner owner1 = this.createOwner();
        Owner owner2 = this.createOwner();

        Content content1 = this.createContent();
        Content content2 = this.createContent();
        Content content3 = this.createContent();

        Product product1 = this.createProductWithContent(owner1, content1);
        Product product2 = this.createProductWithContent(owner2, content2, content3);
        Product product3 = this.createProductWithContent(owner1);

        Set<String> input = Set.of(content1.getUuid(), content2.getUuid(), content3.getUuid());

        Map<String, Set<String>> output = this.contentCurator.getProductsReferencingContent(input);
        assertThat(output)
                .hasSize(3)
                .containsKey(content1.getUuid())
                .containsEntry(content1.getUuid(), Set.of(product1.getUuid()))
                .containsKey(content2.getUuid())
                .containsEntry(content2.getUuid(), Set.of(product2.getUuid()))
                .containsKey(content3.getUuid())
                .containsEntry(content3.getUuid(), Set.of(product2.getUuid()));
    }

    @Test
    void getProductsRefrencingContentWithMultipleReferences() {
        Owner owner = this.createOwner();

        Content content1 = this.createContent();
        Content content2 = this.createContent();
        Content content3 = this.createContent();

        Product product1 = this.createProductWithContent(owner, content1, content2);
        Product product2 = this.createProductWithContent(owner, content2, content3);
        Product product3 = this.createProductWithContent(owner, content3, content1);

        Set<String> input = Set.of(content1.getUuid(), content2.getUuid(), content3.getUuid());

        Map<String, Set<String>> output = this.contentCurator.getProductsReferencingContent(input);
        assertThat(output)
                .hasSize(3)
                .containsKey(content1.getUuid())
                .containsEntry(content1.getUuid(), Set.of(product1.getUuid(), product3.getUuid()))
                .containsKey(content2.getUuid())
                .containsEntry(content2.getUuid(), Set.of(product1.getUuid(), product2.getUuid()))
                .containsKey(content3.getUuid())
                .containsEntry(content3.getUuid(), Set.of(product2.getUuid(), product3.getUuid()));
    }

    @Test
    void getProductsReferencingContentWithNoReferences() {
        Owner owner1 = this.createOwner();
        Owner owner2 = this.createOwner();

        Content content1 = this.createContent();
        Content content2 = this.createContent();
        Content content3 = this.createContent();

        Product product1 = this.createProduct();
        Product product2 = this.createProduct();
        Product product3 = this.createProduct();

        Set<String> input = Set.of(content1.getUuid(), content2.getUuid(), content3.getUuid());

        Map<String, Set<String>> output = this.contentCurator.getProductsReferencingContent(input);
        assertThat(output).isNotNull();
        assertThat(output).isEmpty();
    }

    @Test
    void getProductsReferencingContentHandlesEmptyInput() {
        Map<String, Set<String>> output = this.contentCurator.getProductsReferencingContent(Set.of());
        assertThat(output).isNotNull();
        assertThat(output).isEmpty();
    }

    @Test
    void getProductsReferencingContentHandlesNullInput() {
        Map<String, Set<String>> output = this.contentCurator.getProductsReferencingContent(null);
        assertThat(output).isNotNull();
        assertThat(output).isEmpty();
    }

    private Product createProductWithContent(String productId, int contentCount) {
        Product product = new Product()
            .setId(productId)
            .setName(productId);

        for (int i = 0; i < contentCount; ++i) {
            String cid = productId + "_content-" + i;
            Content content = this.createContent(cid);

            product.addContent(content, true);
        }

        return this.createProduct(product);
    }

    @Test
    void getChildrenContentOfProductsByUuids() {
        Owner owner1 = this.createOwner();
        Owner owner2 = this.createOwner();

        Product product1 = this.createProductWithContent("p1", 0);
        Product product2 = this.createProductWithContent("p2", 1);
        Product product3 = this.createProductWithContent("p3", 2);
        Product product4 = this.createProductWithContent("p4", 3);

        List<Product> products = List.of(product1, product2, product3, product4);

        Set<Content> expected = products.stream()
            .flatMap(product -> product.getProductContent().stream())
            .map(ProductContent::getContent)
            .collect(Collectors.toSet());

        List<String> input = products.stream()
            .map(Product::getUuid)
            .collect(Collectors.toList());

        Set<Content> output = this.contentCurator.getChildrenContentOfProductsByUuids(input);
        assertThat(output).isNotNull();
        assertThat(output).isEqualTo(expected);
    }

    @Test
    void getChildrenContentOfProductsByUuidsIgnoresInvalidProductUuids() {
        Owner owner1 = this.createOwner();
        Owner owner2 = this.createOwner();

        Product product1 = this.createProductWithContent("p1", 1);
        Product product2 = this.createProductWithContent("p2", 2);
        Product product3 = this.createProductWithContent("p3", 3);
        Product product4 = this.createProductWithContent("p4", 4);

        List<Product> products = List.of(product2, product3);

        Set<Content> expected = products.stream()
            .flatMap(product -> product.getProductContent().stream())
            .map(ProductContent::getContent)
            .collect(Collectors.toSet());

        List<String> input = Arrays.asList(product2.getUuid(), "invalid", product3.getUuid(), null);

        Set<Content> output = this.contentCurator.getChildrenContentOfProductsByUuids(input);
        assertThat(output).isNotNull();
        assertThat(output).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{displayName} {index}: {0}")
    @NullAndEmptySource
    void getChildrenContentOfProductsByUuidsHandlesNullAndEmptyCollections(List<String> input) {
        // Create some products just to ensure it doesn't pull random existing things for this case
        Owner owner1 = this.createOwner();
        Owner owner2 = this.createOwner();

        Product product1 = this.createProductWithContent("p1", 1);
        Product product2 = this.createProductWithContent("p2", 2);
        Product product3 = this.createProductWithContent("p3", 3);
        Product product4 = this.createProductWithContent("p4", 4);

        Set<Content> output = this.contentCurator.getChildrenContentOfProductsByUuids(input);
        assertThat(output).isNotNull();
        assertThat(output).isEmpty();
    }

    @Test
    void getActiveContentByOwnerEmpty() {
        Owner owner = createOwner();

        List<ProductContent> activeContentByOwner = contentCurator.getActiveContentByOwner(owner.getId());

        assertThat(activeContentByOwner)
            .isEmpty();
    }

    @Test
    void getActiveContentByOwner() {
        Owner owner = createOwner();
        Content content1 = createContent();
        Content content2 = createContent();
        Content content3 = createContent();

        createProductContent(owner, true, content1, content2, content3);

        this.contentCurator.flush();
        this.contentCurator.clear();
        List<ProductContent> activeContentByOwner = contentCurator.getActiveContentByOwner(owner.getId());

        assertThat(activeContentByOwner).hasSize(3)
            .extracting(ProductContent::getContent)
            .containsExactlyInAnyOrder(content1, content2, content3);

        assertThat(activeContentByOwner)
            .extracting(ProductContent::isEnabled)
            .containsOnly(true);
    }

    @Test
    void getActiveContentByOwnerMultipleOwners() {
        Owner owner1 = createOwner();
        Owner owner2 = createOwner();
        Content content1 = createContent();
        Content content2 = createContent();
        Content content3 = createContent();

        createProductContent(owner1, true, content1);
        createProductContent(owner2, false, content2, content3);

        this.contentCurator.flush();
        this.contentCurator.clear();
        List<ProductContent> activeContentByOwner1 = contentCurator.getActiveContentByOwner(owner1.getId());

        this.contentCurator.clear();
        List<ProductContent> activeContentByOwner2 = contentCurator.getActiveContentByOwner(owner2.getId());

        assertThat(activeContentByOwner1)
            .hasSize(1)
            .extracting(ProductContent::getContent)
            .containsExactly(content1);
        assertThat(activeContentByOwner1)
            .extracting(ProductContent::isEnabled)
            .containsOnly(true);

        assertThat(activeContentByOwner2)
            .hasSize(2)
            .extracting(ProductContent::getContent)
            .containsExactlyInAnyOrder(content2, content3);
        assertThat(activeContentByOwner2)
            .extracting(ProductContent::isEnabled)
            .containsOnly(false);
    }

    @Test
    void getRequiredProductIds() {
        Owner owner = this.createOwner();

        Content content1 = this.createContentWithRequiredProductIds("test_content-1",
            Set.of("p1", "p2", "p3"));

        Content content2 = this.createContentWithRequiredProductIds("test_content-2",
            Set.of("p2", "p3", "p4"));

        Content content3 = this.createContentWithRequiredProductIds("test_content-3",
            Set.of("pA", "pB", "pC"));

        Map<String, Set<String>> expected = Map.of(
            content1.getUuid(), content1.getRequiredProductIds(),
            content2.getUuid(), content2.getRequiredProductIds(),
            content3.getUuid(), content3.getRequiredProductIds());

        Map<String, Set<String>> output = this.contentCurator.getRequiredProductIds(expected.keySet());

        assertThat(output)
            .isNotNull()
            .hasSameSizeAs(expected)
            .containsExactlyInAnyOrderEntriesOf(expected);
    }

    @Test
    void getRequiredProductIdsExcludesInvalidConsumerUuids() {
        Content content1 = this.createContentWithRequiredProductIds("test_content-1",
            Set.of("p1", "p2", "p3"));

        Map<String, Set<String>> expected = Map.of(
            content1.getUuid(), content1.getRequiredProductIds());

        List<String> cuuids = Arrays.asList(content1.getUuid(), null, "", "invalid uuid");

        Map<String, Set<String>> output = this.contentCurator.getRequiredProductIds(cuuids);

        assertThat(output)
            .isNotNull()
            .hasSameSizeAs(expected)
            .containsExactlyInAnyOrderEntriesOf(expected);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void getRequiredProductIdsWithNoInputReturnsEmptyMap(Collection<String> cuuids) {
        Map<String, Set<String>> output = this.contentCurator.getRequiredProductIds(cuuids);

        assertThat(output)
            .isEmpty();
    }

    @Test
    void contentHasParentProductsWithoutParentProduct() {
        Content content = this.createContent();

        assertThat(this.contentCurator.contentHasParentProducts(content)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    void contentHasParentProductsWithSingleParentProduct(boolean enabled) {
        Content content = this.createContent();

        Product product = this.createProduct().addContent(content, enabled);
        this.productCurator.merge(product);

        assertThat(this.contentCurator.contentHasParentProducts(content)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    void contentHasParentProductsWithMultipleParentProducts(boolean enabled) {
        Content content = this.createContent();

        Product product1 = this.createProduct();
        Product product2 = this.createProduct();
        Product product3 = this.createProduct();

        for (Product product : List.of(product1, product2, product3)) {
            product.addContent(content, enabled);
            this.productCurator.merge(product);
        }

        assertThat(this.contentCurator.contentHasParentProducts(content)).isTrue();
    }

    @Test
    void contentHasParentProductsWithMultipleParentProductsMixedEnablement() {
        Content content = this.createContent();

        Product product1 = this.createProduct().addContent(content, true);
        this.productCurator.merge(product1);
        Product product2 = this.createProduct().addContent(content, false);
        this.productCurator.merge(product2);
        Product product3 = this.createProduct().addContent(content, true);
        this.productCurator.merge(product3);

        assertThat(this.contentCurator.contentHasParentProducts(content)).isTrue();
    }

    @Test
    void contentHasParentProductsWithNullContent() {
        assertThat(this.contentCurator.contentHasParentProducts(null)).isFalse();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { "test_uuid" })
    void contentHasParentProductsWithUnmanagedContent(String uuid) {
        Content content = new Content()
            .setUuid(uuid);

        // This should not throw an exception or otherwise fail
        assertThat(this.contentCurator.contentHasParentProducts(content)).isFalse();
    }
}
