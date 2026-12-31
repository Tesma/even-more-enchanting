package io.github.tesma.evenmoreenchanting.neoforge.client;

import static io.github.tesma.evenmoreenchanting.neoforge.client.RuneScreen.KEY;

import io.github.tesma.evenmoreenchanting.core.progression.EnchantmentDescriptions;
import io.github.tesma.evenmoreenchanting.core.progression.ItemCost;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Allowed;
import io.github.tesma.evenmoreenchanting.core.upgrade.Budget;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.enchantment.Enchantment;

/** Builds a tooltip in sections with an empty line between them. */
class TooltipSections {
    protected final List<Component> lines = new ArrayList<>();

    List<Component> lines() {
        return lines;
    }

    final void addSection(Component firstLine) {
        lines.add(CommonComponents.EMPTY);
        lines.add(firstLine);
    }

    static Component heading(String key) {
        return Component.translatable(KEY + key).withStyle(ChatFormatting.GRAY);
    }

    static Component checked(boolean met, Object text) {
        return Component.translatable(KEY + (met ? "requirement_met" : "requirement_missing"), text)
                .withStyle(met ? ChatFormatting.GREEN : ChatFormatting.RED);
    }

    final void addName(Holder<Enchantment> enchantment) {
        lines.add(enchantment.value().description().copy().withStyle(ChatFormatting.WHITE));
        EnchantmentDescriptions.of(enchantment).ifPresent(text -> lines.add(text.copy().withStyle(ChatFormatting.GRAY)));
    }

    /** Shown even if the player cannot pay, so they know what to collect. */
    final void addCost(Allowed price, Budget budget) {
        addSection(heading("cost"));
        addPayment(Component.translatable(KEY + "price", price.points()), price.points(), budget.points());
        if (!price.items().isEmpty()) {
            addSection(heading("items"));
            for (ItemCost item : price.items()) {
                addPayment(item.describe(), item.count(), budget.items().applyAsInt(item.item()));
            }
        }
    }

    private void addPayment(Component payment, long needed, long owned) {
        lines.add(checked(owned >= needed, owned >= needed ? payment : Component.translatable(KEY + "not_enough", payment, owned)));
    }

    /** Tells that the next click removes the enchantment. */
    final void addConfirmation() {
        addSection(Component.translatable(KEY + "confirm").withStyle(ChatFormatting.RED));
    }
}
