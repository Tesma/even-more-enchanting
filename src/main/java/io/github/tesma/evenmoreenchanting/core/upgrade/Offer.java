package io.github.tesma.evenmoreenchanting.core.upgrade;

import net.minecraft.core.Holder;
import net.minecraft.world.item.enchantment.Enchantment;

/** One line in the list of upgrades for an item: the enchantment, its tier, and what buying the next level would do. */
public record Offer(Holder<Enchantment> enchantment, int tier, UpgradeResult result) {}
