package io.github.tesma.evenmoreenchanting.core.progression;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.enchantment.Enchantment;

/** An enchantment level the item must already have. These links between enchantments form the tree. */
public record Prerequisite(ResourceKey<Enchantment> enchantment, int level) {
    public static final Codec<Prerequisite> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceKey.codec(Registries.ENCHANTMENT).fieldOf("enchantment").forGetter(Prerequisite::enchantment),
            ExtraCodecs.intRange(1, Enchantment.MAX_LEVEL).optionalFieldOf("level", 1).forGetter(Prerequisite::level)
    ).apply(instance, Prerequisite::new));
}
