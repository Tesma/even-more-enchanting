package io.github.tesma.evenmoreenchanting.core.upgrade;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TreeNodeTest {
    /** Lists the entries in order, indented by depth; "|" marks a line that goes on below. */
    private static String draw(List<String> entries, Map<String, List<String>> needs) {
        StringBuilder text = new StringBuilder();
        for (TreeNode<String> node : TreeNode.arrange(entries, (entry, other) -> needs.getOrDefault(entry, List.of()).contains(other))) {
            node.continues().forEach(goesOn -> text.append(goesOn ? '|' : '.'));
            text.append(node.value()).append(' ');
        }
        return text.toString().trim();
    }

    @Test
    void entriesWithoutLinksKeepTheirOrder() {
        assertEquals("a b c", draw(List.of("a", "b", "c"), Map.of()));
    }

    @Test
    void entriesGoBelowWhatTheyNeed() {
        assertEquals("a |c .d b", draw(List.of("a", "b", "c", "d"), Map.of("c", List.of("a"), "d", List.of("a"))));
    }

    @Test
    void worksWhenTheChildComesFirst() {
        assertEquals("b .a", draw(List.of("a", "b"), Map.of("a", List.of("b"))));
    }

    @Test
    void linesOfOuterBranchesGoOnPastInnerOnes() {
        assertEquals("a |b |.c .d", draw(List.of("a", "b", "c", "d"), Map.of("b", List.of("a"), "c", List.of("b"), "d", List.of("a"))));
    }

    @Test
    void entryWithSeveralNeedsAppearsOnce() {
        assertEquals("a .c b", draw(List.of("a", "b", "c"), Map.of("c", List.of("b", "a"))));
    }

    @Test
    void needsThatAreNotListedAreIgnored() {
        assertEquals("a", draw(List.of("a"), Map.of("a", List.of("missing"))));
    }

    @Test
    void circlesDoNotLoseEntries() {
        assertEquals("c a .b", draw(List.of("a", "b", "c"), Map.of("a", List.of("b"), "b", List.of("a"))));
        assertEquals("a", draw(List.of("a"), Map.of("a", List.of("a"))));
    }
}
