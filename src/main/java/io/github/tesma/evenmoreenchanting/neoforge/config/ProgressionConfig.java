package io.github.tesma.evenmoreenchanting.neoforge.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Global progression rules. Decided by the server and sent to its players. */
public final class ProgressionConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue FALLBACK_POINTS_PER_ANVIL_COST = BUILDER
            .comment("Price of enchantments that no datapack configures, such as those from other mods.",
                    "Level 1 costs this many experience points times the enchantment's anvil cost (1, 2, 4 or 8 in vanilla).",
                    "Every further level costs the same amount more than the one before it.")
            .translation("evenmoreenchanting.configuration.fallback_points_per_anvil_cost")
            .defineInRange("fallback_points_per_anvil_cost", 50, 0, 1_000_000);

    public static final TableConfig TABLES = new TableConfig(BUILDER);
    public static final TransferConfig TRANSFERS = new TransferConfig(BUILDER);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private ProgressionConfig() {}
}
