package io.github.tesma.evenmoreenchanting.core.upgrade;

import net.minecraft.core.Holder;
import net.minecraft.world.item.enchantment.Enchantment;

/** A prerequisite for a specific item, and whether the item already meets it. */
public record Requirement(Holder<Enchantment> enchantment, int level, boolean met) {}
