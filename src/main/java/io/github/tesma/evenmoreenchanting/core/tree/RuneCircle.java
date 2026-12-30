package io.github.tesma.evenmoreenchanting.core.tree;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Places a tree on oval rings around a centre. Every branch gets its own slice, so lines never cross. The ovals are
 * wider than high, like the window they are shown in.
 *
 * @param places one per tree node, in the same order, relative to the centre
 * @param rings  the ovals, from the inside out
 */
public record RuneCircle(List<Place> places, List<Ring> rings) {
    /** Room each outer end of a branch gets along the innermost ring. */
    private static final double SPACING = 42;
    private static final double MIN_WIDTH_RADIUS = 76;
    private static final double MIN_HEIGHT_RADIUS = 50;
    private static final double RING_DISTANCE_X = 48;
    private static final double RING_DISTANCE_Y = 38;
    private static final int STEPS = 720;

    public record Place(int x, int y) {}

    public record Ring(double radiusX, double radiusY) {
        private Place at(double angle) {
            return new Place((int) Math.round(radiusX * Math.cos(angle)), (int) Math.round(radiusY * Math.sin(angle)));
        }
    }

    /** What needs nothing is on the innermost ring, everything else one ring further out than its parent. */
    public static <T> RuneCircle arrange(List<TreeNode<T>> nodes) {
        int count = nodes.size();
        int[] ring = new int[count];
        int[] ends = new int[count];
        for (int i = 0; i < count; i++) {
            TreeNode<T> node = nodes.get(i);
            ring[i] = node.isRoot() ? 0 : ring[node.parent()] + 1;
        }
        // Children come after their parent, so going backwards finishes them first.
        for (int i = count - 1; i >= 0; i--) {
            ends[i] = Math.max(ends[i], 1);
            if (!nodes.get(i).isRoot()) {
                ends[nodes.get(i).parent()] += ends[i];
            }
        }
        int totalEnds = IntStream.range(0, count).filter(i -> nodes.get(i).isRoot()).map(i -> ends[i]).sum();

        int ringCount = IntStream.of(ring).max().orElse(-1) + 1;
        double[] distances = ringSize(totalEnds);
        List<Ring> rings = new ArrayList<>();
        for (int i = 0; i < ringCount; i++) {
            rings.add(new Ring(distances[0] + i * RING_DISTANCE_X, distances[1] + i * RING_DISTANCE_Y));
        }

        double[] start = new double[count];
        double[] nextChild = new double[count];
        double nextRoot = 0;
        List<Place> places = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            TreeNode<T> node = nodes.get(i);
            if (node.isRoot()) {
                start[i] = nextRoot;
                nextRoot += ends[i];
            } else {
                start[i] = nextChild[node.parent()];
                nextChild[node.parent()] += ends[i];
            }
            nextChild[i] = start[i];
            // The first root is centred at the top.
            double middle = start[i] + ends[i] / 2.0 - ends[0] / 2.0;
            double angle = angleAt(rings.getFirst(), middle / totalEnds);
            places.add(rings.get(ring[i]).at(angle));
        }
        return new RuneCircle(List.copyOf(places), List.copyOf(rings));
    }

    /** Grows the innermost ring until all branches fit around it. */
    private static double[] ringSize(int ends) {
        double scale = Math.max(1, ends * SPACING / length(new Ring(MIN_WIDTH_RADIUS, MIN_HEIGHT_RADIUS), STEPS));
        return new double[] {MIN_WIDTH_RADIUS * scale, MIN_HEIGHT_RADIUS * scale};
    }

    /** Walks along the ring from the top. Equal angles would crowd the nodes at the narrow ends of the oval. */
    private static double angleAt(Ring ring, double fraction) {
        double target = (fraction - Math.floor(fraction)) * length(ring, STEPS);
        int step = 0;
        double walked = 0;
        while (step < STEPS && walked + stepLength(ring, step) <= target) {
            walked += stepLength(ring, step++);
        }
        return angle(step);
    }

    private static double length(Ring ring, int steps) {
        return IntStream.range(0, steps).mapToDouble(step -> stepLength(ring, step)).sum();
    }

    private static double stepLength(Ring ring, int step) {
        return Math.hypot(ring.radiusX * (Math.cos(angle(step + 1)) - Math.cos(angle(step))),
                ring.radiusY * (Math.sin(angle(step + 1)) - Math.sin(angle(step))));
    }

    private static double angle(int step) {
        return 2 * Math.PI * step / STEPS - Math.PI / 2;
    }
}
