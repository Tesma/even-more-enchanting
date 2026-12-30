package io.github.tesma.evenmoreenchanting.neoforge.client;

import static io.github.tesma.evenmoreenchanting.neoforge.client.TieredEnchantingScreen.KEY;

import io.github.tesma.evenmoreenchanting.core.progression.EnchantmentDescriptions;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Allowed;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Reason;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Refused;
import io.github.tesma.evenmoreenchanting.core.upgrade.Offer;
import io.github.tesma.evenmoreenchanting.core.upgrade.Requirement;
import io.github.tesma.evenmoreenchanting.core.upgrade.UpgradeRules;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** Everything about one enchantment in the table: what it does, how far it is, and what it needs. */
final class EnchantmentTooltip {
    private EnchantmentTooltip() {}

    /**
     * @param shown  the enchantments in the list; only these are named as conflicts, because others do not fit the item
     * @param detail the price, or why it cannot be bought
     */
    static List<Component> lines(Offer offer, ItemStack item, List<Holder<Enchantment>> shown, UpgradeRules rules, Component detail) {
        Holder<Enchantment> enchantment = offer.enchantment();
        List<Component> lines = new ArrayList<>();
        lines.add(enchantment.value().description().copy().withStyle(ChatFormatting.WHITE));
        EnchantmentDescriptions.of(enchantment).ifPresent(text -> lines.add(text.copy().withStyle(ChatFormatting.GRAY)));

        int level = EnchantmentHelper.getEnchantmentsForCrafting(item).getLevel(enchantment);
        lines.add(Component.translatable(KEY + "level", level, enchantment.value().getMaxLevel())
                .append(CommonComponents.SPACE).append(Component.translatable(KEY + "tier_in_brackets", offer.tier()))
                .withStyle(ChatFormatting.GRAY));
        switch (offer.result()) {
            case Allowed allowed -> lines.add(detail.copy().withStyle(ChatFormatting.GREEN));
            // The list of requirements below already says it.
            case Refused refused when refused.reason() == Reason.MISSING_PREREQUISITE -> {}
            case Refused refused -> lines.add(refused.message().copy().withStyle(ChatFormatting.RED));
        }

        List<Requirement> requirements = rules.requirements(item, enchantment);
        if (!requirements.isEmpty()) {
            lines.add(Component.translatable(KEY + "requires").withStyle(ChatFormatting.GRAY));
            for (Requirement requirement : requirements) {
                // The plain text, because the full name brings its own colour.
                String name = Enchantment.getFullname(requirement.enchantment(), requirement.level()).getString();
                lines.add(Component.translatable(KEY + (requirement.met() ? "requirement_met" : "requirement_missing"), name)
                        .withStyle(requirement.met() ? ChatFormatting.GREEN : ChatFormatting.RED));
            }
        }
        Predicate<Holder<Enchantment>> hard = other -> rules.isHardConflict(enchantment, other);
        addNames(lines, "hard_conflicts", shown.stream().filter(other -> !other.equals(enchantment)).filter(hard).toList());
        addNames(lines, "conflicts", shown.stream().filter(other -> !other.equals(enchantment)).filter(hard.negate())
                .filter(other -> !Enchantment.areCompatible(enchantment, other)).toList());
        return lines;
    }

    private static void addNames(List<Component> lines, String key, List<Holder<Enchantment>> enchantments) {
        if (!enchantments.isEmpty()) {
            Component names = ComponentUtils.formatList(enchantments, Component.literal(", "), other -> other.value().description());
            lines.add(Component.translatable(KEY + key, names).withStyle(ChatFormatting.GOLD));
        }
    }
}
