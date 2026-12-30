package io.github.tesma.evenmoreenchanting.neoforge;

import io.github.tesma.evenmoreenchanting.EvenMoreEnchanting;
import io.github.tesma.evenmoreenchanting.core.progression.EnchantmentProgression;
import io.github.tesma.evenmoreenchanting.neoforge.config.ProgressionConfig;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/** Finds the progression of any enchantment: from the data map if it has an entry there, otherwise a fallback. */
public final class ProgressionData {
    /** Loaded from {@code data/evenmoreenchanting/data_maps/enchantment/progression.json} in every mod and datapack. */
    public static final DataMapType<Enchantment, EnchantmentProgression> DATA_MAP = DataMapType
            .builder(Identifier.fromNamespaceAndPath(EvenMoreEnchanting.MOD_ID, "progression"),
                    Registries.ENCHANTMENT, EnchantmentProgression.CODEC)
            .synced(EnchantmentProgression.CODEC, true)
            .build();

    private ProgressionData() {}

    static void register(RegisterDataMapTypesEvent event) {
        event.register(DATA_MAP);
    }

    public static EnchantmentProgression of(Holder<Enchantment> enchantment) {
        EnchantmentProgression configured = enchantment.getData(DATA_MAP);
        return configured != null
                ? configured
                : EnchantmentProgression.fallback(enchantment, ProgressionConfig.FALLBACK_POINTS_PER_ANVIL_COST.getAsInt());
    }
}
