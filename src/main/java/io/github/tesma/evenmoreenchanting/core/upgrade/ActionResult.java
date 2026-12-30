package io.github.tesma.evenmoreenchanting.core.upgrade;

import io.github.tesma.evenmoreenchanting.EvenMoreEnchanting;
import io.github.tesma.evenmoreenchanting.core.progression.ItemCost;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/** The answer to "can this be done with this enchantment, and for how much?" */
public sealed interface ActionResult {
    /**
     * @param level  the level bought, removed or moved
     * @param points the experience points to pay, or to get back when recovering
     * @param items  the items to pay
     */
    record Allowed(int level, long points, List<ItemCost> items) implements ActionResult {
        public Allowed(int level, long points) {
            this(level, points, List.of());
        }
    }

    /** @param message the explanation shown to the player */
    record Refused(Reason reason, Component message) implements ActionResult {}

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
        HARD_CONFLICT,
        NOT_ENOUGH_EXPERIENCE,
        MISSING_ITEMS,
        // Only when recovering or transferring:
        WRONG_TABLE,
        NOT_PRESENT,
        NOT_REMOVABLE,
        STILL_REQUIRED,
        NO_TARGET,
        DIFFERENT_KIND,
        ALREADY_PRESENT
    }

    /** @param details the values for the reason's message, in the order of the language file */
    static Refused refuse(Reason reason, Object... details) {
        String key = EvenMoreEnchanting.MOD_ID + ".refusal." + reason.name().toLowerCase(Locale.ROOT);
        return new Refused(reason, Component.translatable(key, details));
    }
}
