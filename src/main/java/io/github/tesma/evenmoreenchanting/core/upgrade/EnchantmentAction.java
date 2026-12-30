package io.github.tesma.evenmoreenchanting.core.upgrade;

import java.util.Locale;

/** What a player can do with an enchantment at a table. */
public enum EnchantmentAction {
    /** Buy the next level. */
    UPGRADE,
    /** Remove it and get part of the paid experience back. */
    RECOVER,
    /** Move it to another item. */
    TRANSFER;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
