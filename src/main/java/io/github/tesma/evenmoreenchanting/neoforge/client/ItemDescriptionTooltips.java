package io.github.tesma.evenmoreenchanting.neoforge.client;

import io.github.tesma.evenmoreenchanting.core.progression.EnchantmentDescriptions;
import io.github.tesma.evenmoreenchanting.neoforge.client.ClientConfig.ItemDescriptions;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Explains each enchantment below its name in the tooltip of an item. */
final class ItemDescriptionTooltips {
    /** Enchantment Descriptions does the same. If it is installed, we leave it to that mod. */
    private static final String OTHER_MOD = "enchdesc";
    /** Darker than the names, but still easy to read. */
    private static final int DESCRIPTION_COLOR = 0x8C84B0;

    private ItemDescriptionTooltips() {}

    static void onTooltip(ItemTooltipEvent event) {
        ItemDescriptions mode = ClientConfig.ITEM_DESCRIPTIONS.get();
        // Without a player, the game is only collecting words for the creative search.
        if (event.getEntity() == null || mode == ItemDescriptions.NEVER || ModList.get().isLoaded(OTHER_MOD)) {
            return;
        }
        boolean show = mode == ItemDescriptions.ALWAYS || Minecraft.getInstance().hasShiftDown();
        ItemStack item = event.getItemStack();
        List<Component> lines = event.getToolTip();
        int lastExplained = Math.max(
                explain(item.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY), lines, show),
                explain(item.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY), lines, show));
        if (lastExplained >= 0 && !show) {
            lines.add(lastExplained + 1, Component.translatable("tooltip.evenmoreenchanting.hold_shift").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    /** Returns the position of the lowest enchantment that has an explanation, or -1. Hidden enchantments have no line and are skipped. */
    private static int explain(ItemEnchantments enchantments, List<Component> lines, boolean show) {
        int last = -1;
        for (var entry : enchantments.entrySet()) {
            int position = lines.indexOf(Enchantment.getFullname(entry.getKey(), entry.getIntValue()));
            var description = EnchantmentDescriptions.of(entry.getKey());
            if (position < 0 || description.isEmpty()) {
                continue;
            }
            last = Math.max(last, position);
            if (show) {
                lines.add(position + 1, description.get().copy().withColor(DESCRIPTION_COLOR));
            }
        }
        return last;
    }
}
