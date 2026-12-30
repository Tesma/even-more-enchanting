package io.github.tesma.evenmoreenchanting.core.xp;

/**
 * Converts between experience levels and experience points, using the vanilla curve.
 *
 * <p>Costs and refunds are always stored in points, because a level is worth more the higher it is.
 * The curve matches {@code Player#getXpNeededForNextLevel()} in Minecraft 26.4.1.
 */
public final class ExperienceMath {
    /** Highest supported level. Commands can go beyond it, but the totals would no longer fit in a {@code long}. */
    public static final int MAX_LEVEL = 1_000_000_000;

    /** From this level on, each level costs 5 more points than the previous one, instead of 2. */
    private static final int SECOND_TIER_LEVEL = 15;
    /** From this level on, each level costs 9 more points than the previous one. */
    private static final int THIRD_TIER_LEVEL = 30;

    private static final long POINTS_AT_SECOND_TIER = 315;
    private static final long POINTS_AT_THIRD_TIER = 1395;

    private ExperienceMath() {}

    /** Points needed to go from {@code level} to {@code level + 1}. */
    public static long pointsToNextLevel(int level) {
        requireNotNegative(level, "level");
        if (level >= THIRD_TIER_LEVEL) {
            return 112 + 9L * (level - THIRD_TIER_LEVEL);
        }
        if (level >= SECOND_TIER_LEVEL) {
            return 37 + 5L * (level - SECOND_TIER_LEVEL);
        }
        return 7 + 2L * level;
    }

    /** Total points needed to reach {@code level}, starting from nothing. Levels above {@link #MAX_LEVEL} count as it. */
    public static long totalPointsAtLevel(int level) {
        requireNotNegative(level, "level");
        level = Math.min(level, MAX_LEVEL);
        if (level >= THIRD_TIER_LEVEL) {
            return POINTS_AT_THIRD_TIER + sumOfSteps(112, 9, level - THIRD_TIER_LEVEL);
        }
        if (level >= SECOND_TIER_LEVEL) {
            return POINTS_AT_SECOND_TIER + sumOfSteps(37, 5, level - SECOND_TIER_LEVEL);
        }
        return sumOfSteps(7, 2, level);
    }

    /** The highest level that can be reached with {@code points}. Leftover points are ignored. */
    public static int levelAtTotalPoints(long points) {
        requireNotNegative(points, "points");
        // Binary search: totalPointsAtLevel only ever grows with the level.
        int reached = 0;
        int tooHigh = MAX_LEVEL + 1;
        while (tooHigh - reached > 1) {
            int middle = reached + (tooHigh - reached) / 2;
            if (totalPointsAtLevel(middle) <= points) {
                reached = middle;
            } else {
                tooHigh = middle;
            }
        }
        return reached;
    }

    /** first + (first + increase) + (first + 2 * increase) + ..., with {@code count} terms. */
    private static long sumOfSteps(long first, long increase, long count) {
        return first * count + increase * count * (count - 1) / 2;
    }

    private static void requireNotNegative(long value, String name) {
        if (value < 0) {
            throw new IllegalArgumentException(name + " must not be negative: " + value);
        }
    }
}
