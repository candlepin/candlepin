/*
 * Copyright (c) 2009 - 2024 Red Hat, Inc.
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

package org.candlepin.pki.huffman;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import org.candlepin.model.dto.Content;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

public class HuffmanTest {
    private Huffman huffman;

    @BeforeEach
    void setUp() {
        this.huffman = new Huffman();
    }

    @Test
    void compareToEquals() {
        PathNode pn = new PathNode(1);
        NodePair np = new NodePair("name", pn);
        NodePair np1 = new NodePair("name", pn);
        assertThat(np).isEqualByComparingTo(np1);
        assertThat(np1).isEqualTo(np);
    }

    @Test
    void nullCompareTo() {
        PathNode pn = new PathNode(1);
        NodePair np = new NodePair("name", pn);

        assertThatExceptionOfType(NullPointerException.class).isThrownBy(() -> np.compareTo(null));
    }

    @Test
    void nullEquals() {
        PathNode pn = new PathNode(1);
        NodePair np = new NodePair("name", pn);
        assertThat(np).isNotEqualTo(null);
    }

    @Test
    void otherObjectEquals() {
        PathNode pn = new PathNode(1);
        NodePair np = new NodePair("name", pn);
        assertThat(pn).isNotEqualTo(np);
    }

    @Test
    void notEqualNodes() {
        PathNode pn = new PathNode(1);
        NodePair np = new NodePair("name", pn);
        NodePair np1 = new NodePair("diff", pn);
        assertThat(np.compareTo(np1)).isPositive();
        assertThat(np1).isNotEqualTo(np);
    }

    @Test
    void pathTreeCommonHeadAndTail() {
        List<Content> contentList = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            org.candlepin.model.dto.Content cont = new org.candlepin.model.dto.Content();
            cont.setPath("/head/neck/shoulders/heart" + i + "/waist" + i + "/leg/foot/heel");
            contentList.add(cont);
        }
        PathNode location = this.huffman.makePathTree(contentList, new PathNode(1L));
        this.huffman.printTree(location, 0);
        assertThat(location.getChildren()).hasSize(1);
        assertThat(location.getChildren().get(0).getName()).isEqualTo("head");
        location = location.getChildren().get(0).getConnection();
        assertThat(location.getChildren()).hasSize(1);
        assertThat(location.getChildren().get(0).getName()).isEqualTo("neck");
        location = location.getChildren().get(0).getConnection();
        assertThat(location.getChildren()).hasSize(1);
        assertThat(location.getChildren().get(0).getName()).isEqualTo("shoulders");
        location = location.getChildren().get(0).getConnection();
        assertThat(location.getChildren()).hasSize(20);

        // find the common footer nodes and make sure they are merged.
        long legId = -1;
        long footId = -1;
        long heelId = -1;
        for (NodePair np : location.getChildren()) {
            // np is a "heart" pair
            assertThat(np.getName()).startsWith("heart");

            // now waist node
            PathNode waist = np.getConnection();
            assertThat(waist.getChildren()).hasSize(1);
            assertThat(waist.getChildren().get(0).getName()).startsWith("waist");

            // go to "leg" node
            PathNode leg = waist.getChildren().get(0).getConnection();
            if (legId == -1) {
                legId = leg.getId();
            }
            else {
                assertThat(legId).isEqualTo(leg.getId());
            }
            assertThat(leg.getChildren()).hasSize(1);
            assertThat(leg.getChildren().get(0).getName()).isEqualTo("leg");

            // go to "foot" node
            PathNode foot = leg.getChildren().get(0).getConnection();
            if (footId == -1) {
                footId = foot.getId();
            }
            else {
                assertThat(footId).isEqualTo(foot.getId());
            }
            assertThat(foot.getChildren()).hasSize(1);
            assertThat(foot.getChildren().get(0).getName()).isEqualTo("foot");

            // go to "heel" node
            PathNode heel = foot.getChildren().get(0).getConnection();
            if (heelId == -1) {
                heelId = heel.getId();
            }
            else {
                assertThat(heelId).isEqualTo(heel.getId());
            }
            assertThat(heel.getChildren()).hasSize(1);
            assertThat(heel.getChildren().get(0).getName()).isEqualTo("heel");
        }
    }


    @Test
    void pathTreeSortsChildNodesAlphabetically() {
        List<org.candlepin.model.dto.Content> contentList = new ArrayList<>();

        org.candlepin.model.dto.Content contentA = new org.candlepin.model.dto.Content();
        contentA.setPath("/AAA");
        org.candlepin.model.dto.Content contentB = new org.candlepin.model.dto.Content();
        contentB.setPath("/BBB");
        org.candlepin.model.dto.Content contentC = new org.candlepin.model.dto.Content();
        contentC.setPath("/CCC");

        contentList.add(contentB);
        contentList.add(contentC);
        contentList.add(contentA);

        PathNode location = this.huffman.makePathTree(contentList, new PathNode(1));

        assertThat((float) location.getChildren().size()).isCloseTo(3, within((float) 3));
        assertThat(location.getChildren().get(0).getName()).isEqualTo("AAA");
        assertThat(location.getChildren().get(1).getName()).isEqualTo("BBB");
        assertThat(location.getChildren().get(2).getName()).isEqualTo("CCC");
    }

    @Test
    void pathTreeShouldNotContainSubPathIfBasePathIsPresentFirst() {
        List<org.candlepin.model.dto.Content> contentList = new ArrayList<>();

        org.candlepin.model.dto.Content contentA = new org.candlepin.model.dto.Content();
        contentA.setPath("/AAA");
        org.candlepin.model.dto.Content contentB = new org.candlepin.model.dto.Content();
        contentB.setPath("/AAA/111");

        contentList.add(contentA);
        contentList.add(contentB);

        PathNode location = this.huffman.makePathTree(contentList, new PathNode(1));

        assertThat(location.getChildren()).hasSize(1);
        assertThat(location.getChildren().get(0).getName()).isEqualTo("AAA");
        assertThat(location.getChildren().get(0).getConnection().getChildren()).hasSize(0);
    }

    @Test
    void pathTreeShouldNotContainSubPathIfBasePathIsPresentAfterIt() {
        List<org.candlepin.model.dto.Content> contentList = new ArrayList<>();

        org.candlepin.model.dto.Content contentA = new org.candlepin.model.dto.Content();
        contentA.setPath("/AAA/111");
        org.candlepin.model.dto.Content contentB = new org.candlepin.model.dto.Content();
        contentB.setPath("/AAA");

        contentList.add(contentA);
        contentList.add(contentB);

        PathNode location = this.huffman.makePathTree(contentList, new PathNode(1));

        assertThat(location.getChildren()).hasSize(1);
        assertThat(location.getChildren().get(0).getName()).isEqualTo("AAA");
        assertThat(location.getChildren().get(0).getConnection().getChildren()).hasSize(0);
    }

    @Test
    void pathTreeShouldContainBothSpecificPathsIfTheyShareABasePath() {
        List<org.candlepin.model.dto.Content> contentList = new ArrayList<>();

        org.candlepin.model.dto.Content contentA = new org.candlepin.model.dto.Content();
        contentA.setPath("/AAA/111");
        org.candlepin.model.dto.Content contentB = new org.candlepin.model.dto.Content();
        contentB.setPath("/AAA/222");

        contentList.add(contentA);
        contentList.add(contentB);

        PathNode location = this.huffman.makePathTree(contentList, new PathNode(1));

        assertThat(location.getChildren()).hasSize(1);
        assertThat(location.getChildren().get(0).getName()).isEqualTo("AAA");
        assertThat(location.getChildren().get(0).getConnection().getChildren().get(0).getName()).isEqualTo("111");
        assertThat(location.getChildren().get(0).getConnection().getChildren().get(1).getName()).isEqualTo("222");
    }

    @Test
    void pathTreeShouldNotContainMultipleSpecificPathsIfBasePathIsPresent() {
        List<org.candlepin.model.dto.Content> contentList = new ArrayList<>();

        org.candlepin.model.dto.Content contentA = new org.candlepin.model.dto.Content();
        contentA.setPath("/AAA/111");
        org.candlepin.model.dto.Content contentB = new org.candlepin.model.dto.Content();
        contentB.setPath("/AAA/222");
        org.candlepin.model.dto.Content contentC = new org.candlepin.model.dto.Content();
        contentC.setPath("/AAA");

        contentList.add(contentA);
        contentList.add(contentB);
        contentList.add(contentC);

        PathNode location = this.huffman.makePathTree(contentList, new PathNode(1));

        assertThat(location.getChildren()).hasSize(1);
        assertThat(location.getChildren().get(0).getName()).isEqualTo("AAA");
        assertThat(location.getChildren().get(0).getConnection().getChildren()).hasSize(0);
    }

    @Test
    void pathTreeShouldIgnoreDuplicatePaths() {
        List<org.candlepin.model.dto.Content> contentList = new ArrayList<>();

        org.candlepin.model.dto.Content contentA = new org.candlepin.model.dto.Content();
        contentA.setPath("/AAA/111");
        org.candlepin.model.dto.Content contentB = new org.candlepin.model.dto.Content();
        contentB.setPath("/AAA/111");

        contentList.add(contentA);
        contentList.add(contentB);

        PathNode location = this.huffman.makePathTree(contentList, new PathNode(1));

        assertThat(location.getChildren()).hasSize(1);
        assertThat(location.getChildren().get(0).getName()).isEqualTo("AAA");
        assertThat(location.getChildren().get(0).getConnection().getChildren()).hasSize(1);
        assertThat(location.getChildren().get(0).getConnection().getChildren().get(0).getName()).isEqualTo("111");
    }

    @Test
    void pathDictionary() {
        List<org.candlepin.model.dto.Content> contentList = new ArrayList<>();
        org.candlepin.model.dto.Content cont;

        for (int i = 0; i < 20; i++) {
            cont = new org.candlepin.model.dto.Content();
            cont.setPath("/head/neck/shoulders/heart" + i + "/waist" + i + "/leg/foot/heel");
            contentList.add(cont);
        }

        cont = new org.candlepin.model.dto.Content();
        cont.setPath("/head/neck/shoulders/chest/leg");
        contentList.add(cont);
        cont = new org.candlepin.model.dto.Content();
        cont.setPath("/head/neck/shoulders/chest/foot");
        contentList.add(cont);
        cont = new org.candlepin.model.dto.Content();
        cont.setPath("/head/neck/shoulders/chest/torso/leg");
        contentList.add(cont);

        PathNode location = this.huffman.makePathTree(contentList, new PathNode(1));
        List<String> nodeStrings = this.huffman.orderStrings(location);
        assertThat(nodeStrings).hasSize(48);

        // frequency sorted
        assertThat(nodeStrings.get(46)).isEqualTo("foot");
        assertThat(nodeStrings.get(47)).isEqualTo("leg");
    }

    @Test
    void huffNodeTrieCreationAndTreeSearch() {
        String[] paths = {"01110", "01111", "0110", "1110", "1111", "010", "100", "101", "110", "00"};
        List<HuffNode> huffNodes = new ArrayList<>();
        List<Object> members = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            Object o = new Object();
            huffNodes.add(new HuffNode(2, o, i));
            members.add(o);
        }
        HuffNode trieParent = this.huffman.makeTrie(huffNodes);
        this.huffman.printTrie(trieParent, 0);
        assertThat(trieParent.getWeight()).isEqualTo(55);
        assertThat(trieParent.getLeft().getWeight()).isEqualTo(22);
        assertThat(trieParent.getRight().getWeight()).isEqualTo(33);

        int idx = 0;
        for (Object o : members) {
            assertThat(this.huffman.findHuffPath(trieParent, o)).isEqualTo(paths[idx]);
            Object found = this.huffman.findHuffNodeValueByBits(trieParent, paths[idx++]);
            assertThat(found).isEqualTo(o);
        }
    }

    @ParameterizedTest
    @MethodSource("pathTreeCondensationProvider")
    void pathTreeCondensation(List<String> paths) {
        List<org.candlepin.model.dto.Content> contentList = new ArrayList<>();
        for (String path : paths) {
            org.candlepin.model.dto.Content content = new org.candlepin.model.dto.Content();
            content.setPath(path);
            contentList.add(content);
        }

        PathNode location = this.huffman.makePathTree(contentList, new PathNode(1));
        for (org.candlepin.model.dto.Content c : contentList) {
            List<String> path = Arrays.asList(c.getPath().split("/"));
            assertThat(checkPath(location, path.subList(1, path.size()))).as("failed path " + c.getPath()).isTrue();
        }
    }

    public static Stream<Arguments> pathTreeCondensationProvider() {
        // BZ 2131312
        Arguments block1 = arguments(List.of(
            "/content/dist/rhel/server/6/$releasever/$basearch/satellite/6.0/os",
            "/content/dist/rhel/server/6/$releasever/$basearch/satellite/6.0/source/SRPMS",
            "/content/dist/layered/rhel9/x86_64/sat-client/6/source/SRPMS",
            "/content/beta/layered/rhel8/x86_64/sat-tools/6/source/SRPMS",
            "/content/beta/layered/rhel8/x86_64/sat-tools/6/os",
            "/content/dist/layered/rhel8/x86_64/sat-tools/6.8/os",
            "/content/dist/layered/rhel8/x86_64/sat-client/6/os",
            "/content/dist/layered/rhel9/x86_64/sat-client/6/os",
            "/content/dist/layered/rhel8/x86_64/sat-client/6/source/SRPMS"));
        // add additional blocks if other test scenarios arrive

        return Stream.of(block1);
    }

    boolean checkPath(PathNode location, List<String> path) {
        if (path.isEmpty()) {
            return true;
        }
        for (NodePair pn : location.getChildren()) {
            if (path.get(0).equals(pn.getName())) {
                if (path.size() == 1) {
                    return true;
                }
                return checkPath(pn.getConnection(), path.subList(1, path.size()));
            }
        }
        return false;
    }
}
