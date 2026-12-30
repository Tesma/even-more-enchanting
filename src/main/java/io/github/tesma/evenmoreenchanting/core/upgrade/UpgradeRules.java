package io.github.tesma.evenmoreenchanting.core.upgrade;

import static io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.refuse;

import io.github.tesma.evenmoreenchanting.core.progression.EnchantmentProgression;
import io.github.tesma.evenmoreenchanting.core.progression.Prerequisite;
import io.github.tesma.evenmoreenchanting.core.table.TableCapabilities;
import io.github.tesma.evenmoreenchanting.core.table.TierText;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Allowed;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Reason;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Refused;
import java.util.ArrayList;
import java.util.List;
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

    /** Checks an upgrade, including whether the budget can pay for it. */
    public ActionResult check(ItemStack item, Holder<Enchantment> enchantment, TableCapabilities table, Budget budget) {
        ActionResult result = checkIgnoringCost(item, enchantment, table);
        return result instanceof Allowed price
                ? budget.afford(price, Enchantment.getFullname(enchantment, price.level()))
                : result;
    }

    /** Checks everything except the price. */
    private ActionResult checkIgnoringCost(ItemStack item, Holder<Enchantment> enchantment, TableCapabilities table) {
        EnchantmentProgression rules = progression.apply(enchantment);
        Component name = enchantment.value().description();
        Optional<Refused> basicProblem = basicProblem(item, enchantment, rules);
        if (basicProblem.isPresent()) {
            return basicProblem.get();
        }

        ItemEnchantments current = EnchantmentHelper.getEnchantmentsForCrafting(item);
        int newLevel = current.getLevel(enchantment) + 1;
        if (newLevel > enchantment.value().getMaxLevel()) {
            return refuse(Reason.MAX_LEVEL, name);
        }
        if (rules.tier() > table.maxTier()) {
            return refuse(Reason.TIER_TOO_LOW, name, TierText.name(rules.tier()));
        }
        if (newLevel > table.maxLevel()) {
            return refuse(Reason.TABLE_LEVEL, name);
        }
        int bookshelves = table.bookshelves().neededFor(newLevel, enchantment.value().getMaxLevel());
        if (bookshelves > table.bookshelves().power()) {
            return refuse(Reason.MISSING_BOOKSHELVES, Enchantment.getFullname(enchantment, newLevel), bookshelves);
        }

        Optional<Refused> problem = treeProblem(item, enchantment, table);
        if (problem.isPresent()) {
            return problem.get();
        }
        return price(enchantment, newLevel, table);
    }

    /** What a level costs, no matter whether it can be bought. */
    public Allowed price(Holder<Enchantment> enchantment, int level, TableCapabilities table) {
        EnchantmentProgression rules = progression.apply(enchantment);
        return new Allowed(level, table.adjustCost(rules.cost().pointsFor(level)), rules.items());
    }

    /** Checks whether an item could receive an enchantment from another item. The price is up to the caller. */
    public ActionResult checkReceiving(ItemStack item, Holder<Enchantment> enchantment, int level, TableCapabilities table) {
        EnchantmentProgression rules = progression.apply(enchantment);
        Component name = enchantment.value().description();
        Optional<Refused> basicProblem = basicProblem(item, enchantment, rules);
        if (basicProblem.isPresent()) {
            return basicProblem.get();
        }
        ItemEnchantments current = EnchantmentHelper.getEnchantmentsForCrafting(item);
        if (current.getLevel(enchantment) > 0) {
            return refuse(Reason.ALREADY_PRESENT, name);
        }
        if (rules.tier() > table.maxTier()) {
            return refuse(Reason.TIER_TOO_LOW, name, TierText.name(rules.tier()));
        }
        if (level > table.maxLevel()) {
            return refuse(Reason.TABLE_LEVEL, name);
        }
        Optional<Refused> treeProblem = treeProblem(item, enchantment, table);
        return treeProblem.isPresent() ? treeProblem.get() : new Allowed(level, 0);
    }

    private Optional<Refused> basicProblem(ItemStack item, Holder<Enchantment> enchantment, EnchantmentProgression rules) {
        Component name = enchantment.value().description();
        if (!rules.enabled()) {
            return Optional.of(refuse(Reason.DISABLED, name));
        }
        if (!accepts(item, enchantment)) {
            return Optional.of(refuse(Reason.NOT_APPLICABLE, name));
        }
        if (item.getCount() != 1) {
            return Optional.of(refuse(Reason.STACKED));
        }
        return Optional.empty();
    }

    private Optional<Refused> treeProblem(ItemStack item, Holder<Enchantment> enchantment, TableCapabilities table) {
        Component name = enchantment.value().description();
        for (Requirement requirement : requirements(item, enchantment)) {
            if (!requirement.met()) {
                return Optional.of(refuse(Reason.MISSING_PREREQUISITE, name,
                        Enchantment.getFullname(requirement.enchantment(), requirement.level())));
            }
        }
        return conflictProblem(item, enchantment, table);
    }

    /** Whether another enchantment on the item rules this one out. Checked on its own, because no other upgrade can fix it. */
    public Optional<Refused> conflictProblem(ItemStack item, Holder<Enchantment> enchantment, TableCapabilities table) {
        Component name = enchantment.value().description();
        for (Holder<Enchantment> other : EnchantmentHelper.getEnchantmentsForCrafting(item).keySet()) {
            if (other.equals(enchantment)) {
                continue;
            }
            if (!table.ignoresHardConflicts() && isHardConflict(enchantment, other)) {
                return Optional.of(refuse(Reason.HARD_CONFLICT, name, other.value().description()));
            }
            if (!table.ignoresConflicts() && !Enchantment.areCompatible(enchantment, other)) {
                return Optional.of(refuse(Reason.CONFLICT, name, other.value().description()));
            }
        }
        return Optional.empty();
    }

    public boolean isHardConflict(Holder<Enchantment> first, Holder<Enchantment> second) {
        return progression.apply(first).hardConflicts().stream().anyMatch(second::is)
                || progression.apply(second).hardConflicts().stream().anyMatch(first::is);
    }

    /** Enchanted books accept every enchantment, which would make an enchantment's list of items meaningless. */
    private boolean accepts(ItemStack item, Holder<Enchantment> enchantment) {
        return !item.isEmpty() && !item.is(Items.ENCHANTED_BOOK) && supports.test(item, enchantment);
    }

    /**
     * What the item must have first. Prerequisites this item could never meet are skipped: enchantments from a removed
     * mod, and ones that do not fit the item. Otherwise a single line in a datapack could make an enchantment
     * impossible to get.
     */
    public List<Requirement> requirements(ItemStack item, Holder<Enchantment> enchantment) {
        ItemEnchantments current = EnchantmentHelper.getEnchantmentsForCrafting(item);
        List<Requirement> result = new ArrayList<>();
        for (Prerequisite prerequisite : progression.apply(enchantment).requires()) {
            registry.get(prerequisite.enchantment())
                    .filter(required -> accepts(item, required))
                    .ifPresent(required -> result.add(new Requirement(
                            required, prerequisite.level(), current.getLevel(required) >= prerequisite.level())));
        }
        return result;
    }
}
