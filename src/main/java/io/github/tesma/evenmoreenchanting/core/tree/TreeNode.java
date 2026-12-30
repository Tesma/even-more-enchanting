package io.github.tesma.evenmoreenchanting.core.tree;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;

/**
 * One entry of a tree.
 *
 * @param parent position in the list of the entry this one hangs from, or {@link #NO_PARENT}
 */
public record TreeNode<T>(T value, int parent) {
    public static final int NO_PARENT = -1;

    public boolean isRoot() {
        return parent == NO_PARENT;
    }

    /**
     * Arranges entries as a tree: parents before their children, and otherwise in the given order. An entry that needs
     * several others hangs from the first of them. Every entry appears exactly once, even if a datapack makes two
     * entries need each other.
     *
     * @param needs whether the first entry needs the second
     */
    public static <T> List<TreeNode<T>> arrange(List<T> entries, BiPredicate<T, T> needs) {
        List<TreeNode<T>> result = new ArrayList<>();
        Set<T> placed = new HashSet<>();
        for (T entry : entries) {
            if (entries.stream().noneMatch(other -> isParent(other, entry, entries, needs))) {
                place(entry, NO_PARENT, entries, needs, placed, result);
            }
        }
        // Only entries that need each other in a circle are left.
        for (T entry : entries) {
            if (!placed.contains(entry)) {
                place(entry, NO_PARENT, entries, needs, placed, result);
            }
        }
        return result;
    }

    private static <T> void place(T entry, int parent, List<T> entries, BiPredicate<T, T> needs, Set<T> placed, List<TreeNode<T>> result) {
        placed.add(entry);
        int position = result.size();
        result.add(new TreeNode<>(entry, parent));
        for (T child : entries) {
            if (!placed.contains(child) && isParent(entry, child, entries, needs)) {
                place(child, position, entries, needs, placed, result);
            }
        }
    }

    private static <T> boolean isParent(T parent, T child, List<T> entries, BiPredicate<T, T> needs) {
        return entries.stream()
                .filter(other -> !other.equals(child) && needs.test(child, other))
                .findFirst()
                .filter(parent::equals)
                .isPresent();
    }
}
