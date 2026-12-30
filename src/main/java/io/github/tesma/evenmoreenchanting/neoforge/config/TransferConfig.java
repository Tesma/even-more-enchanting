package io.github.tesma.evenmoreenchanting.neoforge.config;

import io.github.tesma.evenmoreenchanting.core.transfer.TransferRules;
import io.github.tesma.evenmoreenchanting.core.upgrade.UpgradeRules;
import io.github.tesma.evenmoreenchanting.neoforge.ItemKinds;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Rules for moving enchantments and getting experience back. Part of the config file built by {@link ProgressionConfig}. */
public final class TransferConfig {
    private static final String KEY = "evenmoreenchanting.configuration.transfer.";

    private final ModConfigSpec.IntValue recoveryPercent;
    private final ModConfigSpec.IntValue costPercent;
    private final ModConfigSpec.IntValue unrecordedRefund;
    private final ModConfigSpec.BooleanValue sameKindOnly;

    TransferConfig(ModConfigSpec.Builder builder) {
        builder.translation(KEY + "title").push("transfer_and_recovery");
        recoveryPercent = builder
                .comment("How much of the paid experience comes back when an enchantment is removed, in percent.")
                .translation(KEY + "recovery_percent")
                .defineInRange("recovery_percent", 50, 0, 100);
        unrecordedRefund = builder
                .comment("Experience points returned per level that was not bought at a table of this mod, such as from loot or villagers.",
                        "Anything above 0 lets players turn cheap enchanted books into experience.")
                .translation(KEY + "unrecorded_refund")
                .defineInRange("unrecorded_refund_per_level", 0, 0, 1_000_000);
        costPercent = builder
                .comment("Price of moving an enchantment to another item, in percent of what was paid for it.",
                        "Levels that were not bought count with their normal price.")
                .translation(KEY + "cost_percent")
                .defineInRange("transfer_cost_percent", 25, 0, 10_000);
        sameKindOnly = builder
                .comment("Whether enchantments only move between the same kind of item, such as sword to sword.",
                        "If false, any item that accepts the enchantment can receive it.")
                .translation(KEY + "same_kind_only")
                .define("same_kind_only", true);
        builder.pop();
    }

    public TransferRules rules(UpgradeRules upgrades) {
        boolean restricted = sameKindOnly.getAsBoolean();
        return new TransferRules(upgrades, (source, target) -> !restricted || ItemKinds.same(source, target),
                recoveryPercent.getAsInt(), costPercent.getAsInt(), unrecordedRefund.getAsInt());
    }
}
