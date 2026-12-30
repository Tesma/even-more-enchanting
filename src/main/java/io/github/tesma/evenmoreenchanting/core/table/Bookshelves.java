package io.github.tesma.evenmoreenchanting.core.table;

/**
 * The bookshelves around a table. Level I never needs any; higher levels need a growing share of {@code forMaxLevel}.
 *
 * @param power       how much the surrounding bookshelves provide; a normal bookshelf provides 1
 * @param forMaxLevel how much an enchantment's highest level needs
 */
public record Bookshelves(int power, int forMaxLevel) {
    /** For when bookshelves should not matter. */
    public static final Bookshelves NOT_NEEDED = new Bookshelves(0, 0);

    /** The power needed for {@code level} of an enchantment that goes up to {@code maxLevel}. */
    public int neededFor(int level, int maxLevel) {
        if (level <= 1) {
            return 0;
        }
        return Math.ceilDiv(forMaxLevel * (Math.min(level, maxLevel) - 1), maxLevel - 1);
    }
}
