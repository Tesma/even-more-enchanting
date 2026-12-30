package io.github.tesma.evenmoreenchanting.core.tree;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TreeNodeTest {
    /** Lists the entries in order, each with its parent. */
    private static String draw(List<String> entries, Map<String, List<String>> needs) {
        StringBuilder text = new StringBuilder();
        List<TreeNode<String>> nodes = TreeNode.arrange(entries, (entry, other) -> needs.getOrDefault(entry, List.of()).contains(other));
        for (TreeNode<String> node : nodes) {
            text.append(node.isRoot() ? "" : nodes.get(node.parent()).value() + ">").append(node.value()).append(' ');
        }
        return text.toString().trim();
    }

    @Test
    void entriesWithoutLinksKeepTheirOrder() {
        assertEquals("a b c", draw(List.of("a", "b", "c"), Map.of()));
    }

    @Test
    void entriesGoBelowWhatTheyNeed() {
        assertEquals("a a>c a>d b", draw(List.of("a", "b", "c", "d"), Map.of("c", List.of("a"), "d", List.of("a"))));
    }

    @Test
    void worksWhenTheChildComesFirst() {
        assertEquals("b b>a", draw(List.of("a", "b"), Map.of("a", List.of("b"))));
    }

    @Test
    void branchesCanHaveBranches() {
        assertEquals("a a>b b>c a>d", draw(List.of("a", "b", "c", "d"), Map.of("b", List.of("a"), "c", List.of("b"), "d", List.of("a"))));
    }

    @Test
    void entryWithSeveralNeedsAppearsOnce() {
        assertEquals("a a>c b", draw(List.of("a", "b", "c"), Map.of("c", List.of("b", "a"))));
    }

    @Test
    void needsThatAreNotListedAreIgnored() {
        assertEquals("a", draw(List.of("a"), Map.of("a", List.of("missing"))));
    }

    @Test
    void circlesDoNotLoseEntries() {
        assertEquals("c a a>b", draw(List.of("a", "b", "c"), Map.of("a", List.of("b"), "b", List.of("a"))));
        assertEquals("a", draw(List.of("a"), Map.of("a", List.of("a"))));
    }
}
