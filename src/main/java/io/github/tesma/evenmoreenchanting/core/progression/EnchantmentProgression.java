package io.github.tesma.evenmoreenchanting.core.progression;

import com.google.common.primitives.Ints;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * How one enchantment takes part in our progression. Everything else about it, such as its maximum level,
 * stays in the enchantment itself.
 *
 * @param tier          how advanced it is, starting at 1; a table must support this tier to offer it
 * @param cost          the price of each level
 * @param enabled       whether players can buy it at all
 * @param requires      what the item must have before this can be bought
 * @param items         items used up by every level, never refunded
 * @param hardConflicts enchantments that can never share an item with this one, not even at a table that ignores
 *                      normal conflicts; listing it on one of the two is enough
 * @param icon          the item that stands for it in the tree; without one, a rune is shown
 */
public record EnchantmentProgression(int tier, LevelCost cost, boolean enabled, List<Prerequisite> requires,
        List<ItemCost> items, List<ResourceKey<Enchantment>> hardConflicts, Optional<Item> icon) {
    public static final Codec<EnchantmentProgression> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ExtraCodecs.POSITIVE_INT.fieldOf("tier").forGetter(EnchantmentProgression::tier),
            LevelCost.CODEC.fieldOf("cost").forGetter(EnchantmentProgression::cost),
            Codec.BOOL.optionalFieldOf("enabled", true).forGetter(EnchantmentProgression::enabled),
            Prerequisite.CODEC.listOf().optionalFieldOf("requires", List.of()).forGetter(EnchantmentProgression::requires),
            ItemCost.CODEC.listOf().optionalFieldOf("items", List.of()).forGetter(EnchantmentProgression::items),
            ResourceKey.codec(Registries.ENCHANTMENT).listOf().optionalFieldOf("hard_conflicts", List.of()).forGetter(EnchantmentProgression::hardConflicts),
            BuiltInRegistries.ITEM.byNameCodec().optionalFieldOf("icon").forGetter(EnchantmentProgression::icon)
    ).apply(instance, EnchantmentProgression::new));

    private static final int COMMON_TIER = 1;
    private static final int TREASURE_TIER = 2;

    /**
     * Chooses values for an enchantment nobody configured, for example one from another mod.
     *
     * <p>The price follows the enchantment's own anvil cost, which its author already set by how valuable it is.
     * Curses are not for sale.
     */
    public static EnchantmentProgression fallback(Holder<Enchantment> enchantment, int pointsPerAnvilCost) {
        int step = Ints.saturatedCast((long) enchantment.value().getAnvilCost() * pointsPerAnvilCost);
        return new EnchantmentProgression(
                enchantment.is(EnchantmentTags.TREASURE) ? TREASURE_TIER : COMMON_TIER,
                new LevelCost(step, step),
                !enchantment.is(EnchantmentTags.CURSE),
                List.of(), List.of(), List.of(), Optional.empty());
    }
}
