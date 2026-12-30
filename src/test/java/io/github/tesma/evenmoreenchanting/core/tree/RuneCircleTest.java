package io.github.tesma.evenmoreenchanting.core.tree;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class RuneCircleTest {
    private static final double NODE_SIZE = 28;

    private static double distance(RuneCircle.Place a, RuneCircle.Place b) {
        return Math.hypot(a.x() - b.x(), a.y() - b.y());
    }

    private static void assertNothingOverlaps(List<TreeNode<Integer>> nodes) {
        List<RuneCircle.Place> places = RuneCircle.arrange(nodes).places();
        assertEquals(nodes.size(), places.size());
        for (int i = 0; i < places.size(); i++) {
            assertTrue(distance(places.get(i), new RuneCircle.Place(0, 0)) > 45, "Node " + i + " covers the centre");
            for (int j = 0; j < i; j++) {
                assertTrue(distance(places.get(i), places.get(j)) >= NODE_SIZE, "Nodes " + i + " and " + j + " overlap in " + nodes + ": " + places);
            }
        }
    }

    @Test
    void emptyTreeHasNoPlaces() {
        assertEquals(List.of(), RuneCircle.arrange(List.<TreeNode<Integer>>of()).places());
    }

    @Test
    void firstEntryIsAtTheTop() {
        RuneCircle.Place place = RuneCircle.arrange(List.of(new TreeNode<>(1, TreeNode.NO_PARENT))).places().getFirst();
        assertEquals(0, place.x());
        assertTrue(place.y() < 0);
    }

    @Test
    void childrenAreFurtherOutThanTheirParent() {
        RuneCircle circle = RuneCircle.arrange(List.of(new TreeNode<>(1, TreeNode.NO_PARENT), new TreeNode<>(1, 0)));
        assertEquals(2, circle.rings().size());
        assertTrue(circle.places().get(1).y() < circle.places().get(0).y());
    }

    @Test
    void nothingOverlapsInRandomTrees() {
        Random random = new Random(1);
        for (int run = 0; run < 500; run++) {
            List<TreeNode<Integer>> nodes = new ArrayList<>();
            grow(nodes, TreeNode.NO_PARENT, 1 + random.nextInt(30), random);
            assertNothingOverlaps(nodes);
        }
    }

    /** Adds entries in the order {@link TreeNode#arrange} uses: each one directly followed by everything below it. */
    private static void grow(List<TreeNode<Integer>> nodes, int parent, int count, Random random) {
        for (int i = 0; i < count; i++) {
            nodes.add(new TreeNode<>(1 + random.nextInt(4), parent));
            if (random.nextInt(4) == 0) {
                grow(nodes, nodes.size() - 1, 1 + random.nextInt(4), random);
            }
        }
    }
}
