package io.github.tesma.evenmoreenchanting.neoforge.config;

import io.github.tesma.evenmoreenchanting.core.progression.ItemCost;
import io.github.tesma.evenmoreenchanting.core.transfer.TransferRules;
import io.github.tesma.evenmoreenchanting.core.upgrade.UpgradeRules;
import io.github.tesma.evenmoreenchanting.neoforge.ItemKinds;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Rules for moving enchantments and getting experience back. Part of the config file built by {@link ProgressionConfig}. */
public final class TransferConfig {
    private static final String KEY = "evenmoreenchanting.configuration.transfer.";

    private final ModConfigSpec.IntValue recoveryPercent;
    private final ModConfigSpec.IntValue costPercent;
    private final ModConfigSpec.IntValue unrecordedRefund;
    private final ModConfigSpec.ConfigValue<String> item;
    private final ModConfigSpec.IntValue itemCount;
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
        item = builder
                .comment("Item used up by every transfer, such as minecraft:diamond. Empty for none.")
                .translation(KEY + "item")
                .define("transfer_item", "", value -> value instanceof String id && (id.isEmpty() || findItem(id).isPresent()));
        itemCount = builder
                .comment("How many of that item a transfer uses up.")
                .translation(KEY + "item_count")
                .defineInRange("transfer_item_count", 1, 1, 64);
        sameKindOnly = builder
                .comment("Whether enchantments only move between the same kind of item, such as sword to sword.",
                        "If false, any item that accepts the enchantment can receive it.")
                .translation(KEY + "same_kind_only")
                .define("same_kind_only", true);
        builder.pop();
    }

    private static Optional<Item> findItem(String id) {
        return Optional.ofNullable(Identifier.tryParse(id)).flatMap(BuiltInRegistries.ITEM::getOptional);
    }

    private List<ItemCost> transferItems() {
        return findItem(item.get()).map(found -> List.of(new ItemCost(found, itemCount.getAsInt()))).orElse(List.of());
    }

    public TransferRules rules(UpgradeRules upgrades) {
        boolean restricted = sameKindOnly.getAsBoolean();
        return new TransferRules(upgrades, (source, target) -> !restricted || ItemKinds.same(source, target),
                recoveryPercent.getAsInt(), costPercent.getAsInt(), transferItems(), unrecordedRefund.getAsInt());
    }
}
