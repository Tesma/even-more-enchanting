package io.github.tesma.evenmoreenchanting.neoforge.effect;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.enchantment.LevelBasedValue;

/**
 * @param returnedMeleeDamage fraction of blocked melee damage that hits the attacker; 0.25 is a quarter
 * @param returnsProjectiles  whether blocked projectiles fly back
 */
public record Ricochet(LevelBasedValue returnedMeleeDamage, boolean returnsProjectiles) {
    public static final Codec<Ricochet> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            LevelBasedValue.CODEC.fieldOf("returned_melee_damage").forGetter(Ricochet::returnedMeleeDamage),
            Codec.BOOL.optionalFieldOf("returns_projectiles", true).forGetter(Ricochet::returnsProjectiles)
    ).apply(instance, Ricochet::new));
}
