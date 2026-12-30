package io.github.tesma.evenmoreenchanting.core.table;

import com.google.common.math.LongMath;

/**
 * What an enchanting table is able to do.
 *
 * @param maxTier          highest enchantment tier it offers
 * @param maxLevel         highest enchantment level it can reach; the enchantment's own maximum still applies
 * @param costPercent      price compared to normal: 100 is unchanged, 150 is half as much again
 * @param ignoresConflicts whether it can combine enchantments that normally exclude each other
 * @param ignoresHardConflicts whether it can even combine enchantments with a hard conflict
 * @param bookshelves     the bookshelves around it, which limit the level
 * @param allowsTransfer  whether enchantments can be moved to another item here
 * @param allowsRecovery  whether enchantments can be removed for experience here
 */
public record TableCapabilities(int maxTier, int maxLevel, int costPercent, boolean ignoresConflicts, boolean ignoresHardConflicts,
        Bookshelves bookshelves, boolean allowsTransfer, boolean allowsRecovery) {
    /** Every tier and level at the normal price, with conflicts respected. */
    public static final TableCapabilities UNRESTRICTED =
            new TableCapabilities(Integer.MAX_VALUE, Integer.MAX_VALUE, 100, false, false, Bookshelves.NOT_NEEDED, true, true);

    public TableCapabilities {
        if (maxTier < 1 || maxLevel < 1 || costPercent < 0) {
            throw new IllegalArgumentException(
                    "Invalid table: maxTier " + maxTier + ", maxLevel " + maxLevel + ", costPercent " + costPercent);
        }
    }

    /** The price at this table, rounded up so that a discount never makes a small price free. */
    public long adjustCost(long points) {
        return Math.ceilDiv(LongMath.saturatedMultiply(points, costPercent), 100L);
    }
}
