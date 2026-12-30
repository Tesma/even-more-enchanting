package io.github.tesma.evenmoreenchanting.neoforge.config;

import io.github.tesma.evenmoreenchanting.core.table.Bookshelves;
import io.github.tesma.evenmoreenchanting.core.table.TableCapabilities;
import io.github.tesma.evenmoreenchanting.core.table.TableTier;
import java.util.EnumMap;
import java.util.Map;
import net.neoforged.neoforge.common.ModConfigSpec;

/** What each enchanting table can do. Part of the config file built by {@link ProgressionConfig}. */
public final class TableConfig {
    private static final String KEY = "evenmoreenchanting.configuration.tables.";

    private final ModConfigSpec.IntValue bookshelvesForMaxLevel;
    private final Map<TableTier, Settings> tables = new EnumMap<>(TableTier.class);

    private record Settings(
            ModConfigSpec.IntValue maxTier,
            ModConfigSpec.IntValue maxLevel,
            ModConfigSpec.IntValue costPercent,
            ModConfigSpec.BooleanValue ignoresConflicts,
            ModConfigSpec.BooleanValue ignoresHardConflicts,
            ModConfigSpec.BooleanValue allowsTransfer,
            ModConfigSpec.BooleanValue allowsRecovery) {}

    TableConfig(ModConfigSpec.Builder builder) {
        builder.translation(KEY + "title").push("tables");
        bookshelvesForMaxLevel = builder
                .comment("Bookshelves needed for the highest level of an enchantment. Level 1 never needs any,",
                        "and the levels in between need a share. 0 makes bookshelves unnecessary.")
                .translation(KEY + "bookshelves_for_max_level")
                .defineInRange("bookshelves_for_max_level", 15, 0, 1000);
        for (TableTier tier : TableTier.values()) {
            builder.translation("block.evenmoreenchanting." + tier.blockId()).push(tier.id());
            tables.put(tier, new Settings(
                    builder.comment("Highest enchantment tier this table offers.")
                            .translation(KEY + "max_tier")
                            .defineInRange("max_tier", tier.defaultMaxTier(), 1, 1000),
                    builder.comment("Highest enchantment level this table reaches. Each enchantment's own maximum still applies.")
                            .translation(KEY + "max_level")
                            .defineInRange("max_level", tier.defaultMaxLevel(), 1, 255),
                    builder.comment("Price compared to normal, in percent. 150 is half as much again, 70 is a 30% discount.")
                            .translation(KEY + "cost_percent")
                            .defineInRange("cost_percent", tier.defaultCostPercent(), 0, 10_000),
                    builder.comment("Whether this table can combine enchantments that normally exclude each other.")
                            .translation(KEY + "ignores_conflicts")
                            .define("ignores_conflicts", tier.ignoresConflictsByDefault()),
                    builder.comment("Whether this table can even combine enchantments with a hard conflict, such as Silk Touch and Fortune.",
                                    "Which enchantments those are is set by hard_conflicts in the progression data.")
                            .translation(KEY + "ignores_hard_conflicts")
                            .define("ignores_hard_conflicts", false),
                    builder.comment("Whether enchantments can be moved to another item at this table.")
                            .translation(KEY + "allows_transfer")
                            .define("allows_transfer", tier.movesEnchantmentsByDefault()),
                    builder.comment("Whether enchantments can be removed for experience at this table.")
                            .translation(KEY + "allows_recovery")
                            .define("allows_recovery", tier.movesEnchantmentsByDefault())));
            builder.pop();
        }
        builder.pop();
    }

    public TableCapabilities capabilities(TableTier tier, int bookshelfPower) {
        Settings settings = tables.get(tier);
        return new TableCapabilities(settings.maxTier.getAsInt(), settings.maxLevel.getAsInt(), settings.costPercent.getAsInt(),
                settings.ignoresConflicts.getAsBoolean(), settings.ignoresHardConflicts.getAsBoolean(), new Bookshelves(bookshelfPower, bookshelvesForMaxLevel()),
                settings.allowsTransfer.getAsBoolean(), settings.allowsRecovery.getAsBoolean());
    }

    public int bookshelvesForMaxLevel() {
        return bookshelvesForMaxLevel.getAsInt();
    }
}
