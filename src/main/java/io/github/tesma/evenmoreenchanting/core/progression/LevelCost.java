package io.github.tesma.evenmoreenchanting.core.progression;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.ExtraCodecs;

/**
 * The price of each enchantment level, in experience points.
 *
 * @param base               points for level 1
 * @param perLevelAboveFirst extra points for every level after that
 */
public record LevelCost(int base, int perLevelAboveFirst) {
    public static final Codec<LevelCost> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ExtraCodecs.NON_NEGATIVE_INT.fieldOf("base").forGetter(LevelCost::base),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("per_level_above_first", 0).forGetter(LevelCost::perLevelAboveFirst)
    ).apply(instance, LevelCost::new));

    /** Points to go from {@code level - 1} to {@code level}. */
    public long pointsFor(int level) {
        if (level < 1) {
            throw new IllegalArgumentException("level must be at least 1: " + level);
        }
        return base + (long) perLevelAboveFirst * (level - 1);
    }
}
