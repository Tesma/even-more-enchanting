package io.github.tesma.evenmoreenchanting.core.table;

import io.github.tesma.evenmoreenchanting.EvenMoreEnchanting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** How tiers look everywhere: iron, gold, diamond and purple. */
public final class TierText {
    private static final int[] COLORS = {0xB4B4B4, 0xFFD83D, 0x4AEDD9, 0xB45CFF};

    private TierText() {}

    /** Red, green and blue, without transparency. Tiers above the last one look like the last one. */
    public static int color(int tier) {
        return COLORS[Math.clamp(tier, 1, COLORS.length) - 1];
    }

    /** For example "Tier 3" in its colour. */
    public static MutableComponent name(int tier) {
        return Component.translatable(EvenMoreEnchanting.MOD_ID + ".tier", tier).withColor(color(tier));
    }
}
