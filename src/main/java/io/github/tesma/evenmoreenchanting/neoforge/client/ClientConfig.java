package io.github.tesma.evenmoreenchanting.neoforge.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Settings of one player's own game. They never affect the rules. */
final class ClientConfig {
    enum ItemDescriptions { ALWAYS, WHILE_HOLDING_SHIFT, NEVER }

    static final ModConfigSpec.EnumValue<ItemDescriptions> ITEM_DESCRIPTIONS;
    static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        ITEM_DESCRIPTIONS = builder
                .comment("When to explain the enchantments of an item in its tooltip. Our enchanting tables always explain them.")
                .translation("evenmoreenchanting.configuration.item_descriptions")
                .defineEnum("item_descriptions", ItemDescriptions.WHILE_HOLDING_SHIFT);
        SPEC = builder.build();
    }

    private ClientConfig() {}
}
