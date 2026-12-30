package io.github.tesma.evenmoreenchanting.core.upgrade;

import net.minecraft.network.chat.Component;

/** The answer to "can this enchantment be raised by one level?" */
public sealed interface UpgradeResult {
    /**
     * @param newLevel the level the enchantment will have afterwards
     * @param cost     the price in experience points
     */
    record Allowed(int newLevel, long cost) implements UpgradeResult {}

    /** @param message the explanation shown to the player */
    record Refused(Reason reason, Component message) implements UpgradeResult {}

    enum Reason {
        DISABLED,
        NOT_APPLICABLE,
        STACKED,
        MAX_LEVEL,
        TIER_TOO_LOW,
        TABLE_LEVEL,
        MISSING_BOOKSHELVES,
        MISSING_PREREQUISITE,
        CONFLICT,
        NOT_ENOUGH_EXPERIENCE
    }
}
