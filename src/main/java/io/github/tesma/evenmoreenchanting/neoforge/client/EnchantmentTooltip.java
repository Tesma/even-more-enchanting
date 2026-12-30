package io.github.tesma.evenmoreenchanting.neoforge.client;

import static io.github.tesma.evenmoreenchanting.neoforge.client.TieredEnchantingScreen.KEY;

import io.github.tesma.evenmoreenchanting.core.progression.EnchantmentDescriptions;
import io.github.tesma.evenmoreenchanting.core.progression.ItemCost;
import io.github.tesma.evenmoreenchanting.core.table.TierText;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Allowed;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Reason;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Refused;
import io.github.tesma.evenmoreenchanting.core.upgrade.Budget;
import io.github.tesma.evenmoreenchanting.core.upgrade.EnchantmentAction;
import io.github.tesma.evenmoreenchanting.core.upgrade.Offer;
import io.github.tesma.evenmoreenchanting.core.upgrade.Requirement;
import io.github.tesma.evenmoreenchanting.core.upgrade.UpgradeRules;
import io.github.tesma.evenmoreenchanting.neoforge.table.TieredEnchantingMenu;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** Everything about one enchantment in the table, in sections with an empty line between them. */
final class EnchantmentTooltip {
    /** With more levels than this, only numbers are shown. */
    private static final int MAX_BLOCKS = 10;

    private static final int LEVEL_COLOR = 0x7FA8FF;

    private final TieredEnchantingMenu menu;
    private final EnchantmentAction action;
    private final Offer offer;
    private final Holder<Enchantment> enchantment;
    private final UpgradeRules rules;
    private final List<Component> lines = new ArrayList<>();

    private EnchantmentTooltip(TieredEnchantingMenu menu, EnchantmentAction action, Offer offer, UpgradeRules rules) {
        this.menu = menu;
        this.action = action;
        this.offer = offer;
        this.enchantment = offer.enchantment();
        this.rules = rules;
    }

    /** @param confirming whether the next click removes the enchantment */
    static List<Component> lines(TieredEnchantingMenu menu, EnchantmentAction action, Offer offer, UpgradeRules rules, Budget budget, boolean confirming) {
        EnchantmentTooltip tooltip = new EnchantmentTooltip(menu, action, offer, rules);
        tooltip.addName();
        tooltip.addLevel();
        menu.price(action, offer.enchantment()).ifPresent(price -> tooltip.addPrice(price, budget));
        if (action == EnchantmentAction.UPGRADE) {
            tooltip.addRequirements();
        }
        tooltip.addProblem();
        if (confirming) {
            tooltip.addSection(Component.translatable(KEY + "confirm").withStyle(ChatFormatting.RED));
        }
        tooltip.addConflicts();
        return tooltip.lines;
    }

    private void addSection(Component firstLine) {
        lines.add(CommonComponents.EMPTY);
        lines.add(firstLine);
    }

    private static Component heading(String key) {
        return Component.translatable(KEY + key).withStyle(ChatFormatting.GRAY);
    }

    private static Component checked(boolean met, Object text) {
        return Component.translatable(KEY + (met ? "requirement_met" : "requirement_missing"), text)
                .withStyle(met ? ChatFormatting.GREEN : ChatFormatting.RED);
    }

    private void addName() {
        lines.add(enchantment.value().description().copy().withStyle(ChatFormatting.WHITE));
        EnchantmentDescriptions.of(enchantment).ifPresent(text -> lines.add(text.copy().withStyle(ChatFormatting.GRAY)));
    }

    private void addLevel() {
        int level = EnchantmentHelper.getEnchantmentsForCrafting(menu.item()).getLevel(enchantment);
        int maxLevel = enchantment.value().getMaxLevel();
        ChatFormatting color = level >= maxLevel ? ChatFormatting.GREEN : ChatFormatting.GOLD;
        MutableComponent line = Component.translatable(KEY + "level").withColor(LEVEL_COLOR);
        if (maxLevel <= MAX_BLOCKS) {
            line.append(CommonComponents.SPACE)
                    .append(Component.literal("\u25A0".repeat(Math.min(level, maxLevel))).withStyle(color))
                    .append(Component.literal("\u25A0".repeat(Math.max(maxLevel - level, 0))).withStyle(ChatFormatting.DARK_GRAY));
        }
        line.append(CommonComponents.SPACE).append(Component.literal(level + "/" + maxLevel));
        addSection(line);
        lines.add(TierText.name(offer.tier()));
    }

    /** Shown even if the player cannot pay, so they know what to collect. */
    private void addPrice(Allowed price, Budget budget) {
        if (action == EnchantmentAction.RECOVER) {
            addSection(Component.translatable(KEY + "recover", price.points()).withStyle(ChatFormatting.GREEN));
            return;
        }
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

    private void addRequirements() {
        List<Requirement> requirements = rules.requirements(menu.item(), enchantment);
        if (!requirements.isEmpty()) {
            addSection(heading("requires"));
            for (Requirement requirement : requirements) {
                // The plain text, because the full name brings its own colour.
                lines.add(checked(requirement.met(), Enchantment.getFullname(requirement.enchantment(), requirement.level()).getString()));
            }
        }
    }

    private Optional<Refused> conflict() {
        return action == EnchantmentAction.UPGRADE
                ? rules.conflictProblem(menu.item(), enchantment, menu.capabilities())
                : Optional.empty();
    }

    /** Why it cannot be chosen, unless a section above already says so. */
    private void addProblem() {
        Optional<Refused> conflict = conflict();
        if (conflict.isPresent()) {
            addSection(conflict.get().message().copy().withStyle(ChatFormatting.RED));
        } else if (offer.result() instanceof Refused refused) {
            // When moving, the other item is the one that misses it, and no section says so.
            if (refused.reason() == Reason.MISSING_PREREQUISITE && action == EnchantmentAction.UPGRADE) {
                return;
            }
            switch (refused.reason()) {
                case NOT_ENOUGH_EXPERIENCE, MISSING_ITEMS -> {}
                case MAX_LEVEL -> addSection(Component.translatable(KEY + "complete").withStyle(ChatFormatting.GREEN));
                default -> addSection(refused.message().copy().withStyle(ChatFormatting.RED));
            }
        }
    }

    /** Only names enchantments in the tree, because others do not fit the item. One that is already in the way was named above. */
    private void addConflicts() {
        boolean isRuledOut = conflict().isPresent();
        List<Holder<Enchantment>> others = menu.offers(action).stream().map(Offer::enchantment)
                .filter(other -> !other.equals(enchantment))
                .filter(other -> !isRuledOut || EnchantmentHelper.getEnchantmentsForCrafting(menu.item()).getLevel(other) == 0)
                .toList();
        Predicate<Holder<Enchantment>> hard = other -> rules.isHardConflict(enchantment, other);
        addNames("hard_conflicts", others.stream().filter(hard).toList());
        addNames("conflicts", others.stream().filter(hard.negate()).filter(other -> !Enchantment.areCompatible(enchantment, other)).toList());
    }

    private void addNames(String key, List<Holder<Enchantment>> enchantments) {
        if (!enchantments.isEmpty()) {
            Component names = ComponentUtils.formatList(enchantments, Component.literal(", "), other -> other.value().description());
            addSection(Component.translatable(KEY + key, names).withStyle(ChatFormatting.GOLD));
        }
    }
}
