package io.github.tesma.evenmoreenchanting.core.upgrade;

import io.github.tesma.evenmoreenchanting.EvenMoreEnchanting;
import io.github.tesma.evenmoreenchanting.core.progression.EnchantmentProgression;
import io.github.tesma.evenmoreenchanting.core.progression.Prerequisite;
import io.github.tesma.evenmoreenchanting.core.table.TableCapabilities;
import io.github.tesma.evenmoreenchanting.core.upgrade.UpgradeResult.Allowed;
import io.github.tesma.evenmoreenchanting.core.upgrade.UpgradeResult.Reason;
import io.github.tesma.evenmoreenchanting.core.upgrade.UpgradeResult.Refused;
import java.util.Locale;
import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.function.Function;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * Decides whether an enchantment can be raised by one level, and for how much. Never changes anything.
 *
 * @param registry    all enchantments of the current world
 * @param progression finds the tier, price and prerequisites of an enchantment
 * @param supports    whether an item accepts an enchantment; the mod loader answers, because modded items can customize it
 */
public record UpgradeRules(
        HolderGetter<Enchantment> registry,
        Function<Holder<Enchantment>, EnchantmentProgression> progression,
        BiPredicate<ItemStack, Holder<Enchantment>> supports) {

    /** Checks an upgrade, including whether {@code availablePoints} can pay for it. */
    public UpgradeResult check(ItemStack item, Holder<Enchantment> enchantment, TableCapabilities table, long availablePoints) {
        UpgradeResult result = checkIgnoringCost(item, enchantment, table);
        if (result instanceof Allowed allowed && allowed.cost() > availablePoints) {
            return refuse(Reason.NOT_ENOUGH_EXPERIENCE,
                    Enchantment.getFullname(enchantment, allowed.newLevel()), allowed.cost(), availablePoints);
        }
        return result;
    }

    /** Checks everything except the price. */
    public UpgradeResult checkIgnoringCost(ItemStack item, Holder<Enchantment> enchantment, TableCapabilities table) {
        EnchantmentProgression rules = progression.apply(enchantment);
        Component name = enchantment.value().description();
        if (!rules.enabled()) {
            return refuse(Reason.DISABLED, name);
        }
        if (!accepts(item, enchantment)) {
            return refuse(Reason.NOT_APPLICABLE, name);
        }
        if (item.getCount() != 1) {
            return refuse(Reason.STACKED);
        }

        ItemEnchantments current = EnchantmentHelper.getEnchantmentsForCrafting(item);
        int newLevel = current.getLevel(enchantment) + 1;
        if (newLevel > enchantment.value().getMaxLevel()) {
            return refuse(Reason.MAX_LEVEL, name);
        }
        if (rules.tier() > table.maxTier()) {
            return refuse(Reason.TIER_TOO_LOW, name, rules.tier());
        }
        if (newLevel > table.maxLevel()) {
            return refuse(Reason.TABLE_LEVEL, name);
        }
        int bookshelves = table.bookshelves().neededFor(newLevel, enchantment.value().getMaxLevel());
        if (bookshelves > table.bookshelves().power()) {
            return refuse(Reason.MISSING_BOOKSHELVES, Enchantment.getFullname(enchantment, newLevel), bookshelves);
        }

        Optional<Component> missing = missingPrerequisite(item, current, rules);
        if (missing.isPresent()) {
            return refuse(Reason.MISSING_PREREQUISITE, name, missing.get());
        }
        if (!table.ignoresConflicts()) {
            for (Holder<Enchantment> other : current.keySet()) {
                if (!other.equals(enchantment) && !Enchantment.areCompatible(enchantment, other)) {
                    return refuse(Reason.CONFLICT, name, other.value().description());
                }
            }
        }
        return new Allowed(newLevel, table.adjustCost(rules.cost().pointsFor(newLevel)));
    }

    /** Enchanted books accept every enchantment, which would make an enchantment's list of items meaningless. */
    private boolean accepts(ItemStack item, Holder<Enchantment> enchantment) {
        return !item.isEmpty() && !item.is(Items.ENCHANTED_BOOK) && supports.test(item, enchantment);
    }

    /**
     * Prerequisites this item could never meet are skipped: enchantments from a removed mod, and ones that do not
     * fit the item. Otherwise a single line in a datapack could make an enchantment impossible to get.
     */
    private Optional<Component> missingPrerequisite(ItemStack item, ItemEnchantments current, EnchantmentProgression rules) {
        for (Prerequisite prerequisite : rules.requires()) {
            Optional<Holder.Reference<Enchantment>> required = registry.get(prerequisite.enchantment());
            if (required.isPresent() && accepts(item, required.get())
                    && current.getLevel(required.get()) < prerequisite.level()) {
                return Optional.of(Enchantment.getFullname(required.get(), prerequisite.level()));
            }
        }
        return Optional.empty();
    }

    private static Refused refuse(Reason reason, Object... details) {
        String key = EvenMoreEnchanting.MOD_ID + ".refusal." + reason.name().toLowerCase(Locale.ROOT);
        return new Refused(reason, Component.translatable(key, details));
    }
}
