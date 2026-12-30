package io.github.tesma.evenmoreenchanting.core.upgrade;

import java.util.Comparator;
import net.minecraft.core.Holder;
import net.minecraft.world.item.enchantment.Enchantment;

/** One line in the list of a table: an enchantment, its tier, and what choosing it would do. */
public record Offer(Holder<Enchantment> enchantment, int tier, ActionResult result) {
    /** Lowest tier first, then by name. */
    public static final Comparator<Offer> ORDER =
            Comparator.comparingInt(Offer::tier).thenComparing(offer -> offer.enchantment().getRegisteredName());
}
