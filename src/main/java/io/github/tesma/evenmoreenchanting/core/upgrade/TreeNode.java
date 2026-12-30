package io.github.tesma.evenmoreenchanting.core.upgrade;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;

/**
 * One entry of a tree that is shown as an indented list, with every entry below the one it needs.
 *
 * @param depth     0 for entries that need nothing
 * @param continues for each depth from 1 up to this entry's own: whether another branch at that depth follows below,
 *                  so that its connecting line goes on
 */
public record TreeNode<T>(T value, int depth, List<Boolean> continues) {
    /**
     * Arranges entries as a tree and otherwise keeps their order. An entry that needs several others goes below the
     * first of them. Every entry appears exactly once, even if a datapack makes two entries need each other.
     *
     * @param needs whether the first entry needs the second
     */
    public static <T> List<TreeNode<T>> arrange(List<T> entries, BiPredicate<T, T> needs) {
        List<TreeNode<T>> result = new ArrayList<>();
        Set<T> placed = new HashSet<>();
        for (T entry : entries) {
            if (entries.stream().noneMatch(other -> isParent(other, entry, entries, needs))) {
                place(entry, List.of(), entries, needs, placed, result);
            }
        }
        // Only entries that need each other in a circle are left.
        for (T entry : entries) {
            if (!placed.contains(entry)) {
                place(entry, List.of(), entries, needs, placed, result);
            }
        }
        return result;
    }

    private static <T> void place(T entry, List<Boolean> continues, List<T> entries, BiPredicate<T, T> needs, Set<T> placed, List<TreeNode<T>> result) {
        placed.add(entry);
        result.add(new TreeNode<>(entry, continues.size(), continues));
        List<T> children = entries.stream()
                .filter(child -> !placed.contains(child) && isParent(entry, child, entries, needs))
                .toList();
        for (int i = 0; i < children.size(); i++) {
            List<Boolean> childLines = new ArrayList<>(continues);
            childLines.add(i < children.size() - 1);
            place(children.get(i), List.copyOf(childLines), entries, needs, placed, result);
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
