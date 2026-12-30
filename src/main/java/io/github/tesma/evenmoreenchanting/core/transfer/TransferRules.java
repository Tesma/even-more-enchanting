package io.github.tesma.evenmoreenchanting.core.transfer;

import static io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.refuse;

import com.google.common.math.LongMath;
import io.github.tesma.evenmoreenchanting.EvenMoreEnchanting;
import io.github.tesma.evenmoreenchanting.core.ledger.EnchantmentLedger;
import io.github.tesma.evenmoreenchanting.core.progression.ItemCost;
import io.github.tesma.evenmoreenchanting.core.progression.LevelCost;
import io.github.tesma.evenmoreenchanting.core.table.TableCapabilities;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Allowed;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Reason;
import io.github.tesma.evenmoreenchanting.core.upgrade.Budget;
import io.github.tesma.evenmoreenchanting.core.upgrade.UpgradeRules;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.BiPredicate;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * Decides whether an enchantment can be removed for experience or moved to another item. Never changes anything.
 *
 * @param upgrades            the rules the receiving item must follow
 * @param sameKind            whether enchantments may move between two items, such as sword to sword
 * @param recoveryPercent     share of the paid points that comes back
 * @param transferCostPercent price of a transfer, compared to what the enchantment cost
 * @param transferItems       items used up by every transfer
 * @param unrecordedRefund    points returned per level that was not bought at one of our tables
 */
public record TransferRules(
        UpgradeRules upgrades,
        BiPredicate<ItemStack, ItemStack> sameKind,
        int recoveryPercent,
        int transferCostPercent,
        List<ItemCost> transferItems,
        int unrecordedRefund) {

    /** Enchantments that can never be taken off an item, such as curses. */
    public static final TagKey<Enchantment> NOT_REMOVABLE =
            TagKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath(EvenMoreEnchanting.MOD_ID, "not_removable"));

    public ActionResult checkRecovery(ItemStack item, EnchantmentLedger ledger, Holder<Enchantment> enchantment, TableCapabilities table) {
        if (!table.allowsRecovery()) {
            return refuse(Reason.WRONG_TABLE);
        }
        Optional<ActionResult> problem = cannotTake(item, enchantment);
        if (problem.isPresent()) {
            return problem.get();
        }
        // Otherwise a player could buy Unbreaking to unlock Mending, then sell it back.
        Optional<Component> dependent = dependentEnchantment(item, enchantment);
        if (dependent.isPresent()) {
            return refuse(Reason.STILL_REQUIRED, enchantment.value().description(), dependent.get());
        }

        int level = levelOn(item, enchantment);
        ResourceKey<Enchantment> key = enchantment.unwrapKey().orElseThrow();
        long paid = 0;
        long unrecorded = 0;
        for (int i = 1; i <= level; i++) {
            OptionalLong payment = ledger.paidFor(key, i);
            paid = LongMath.saturatedAdd(paid, payment.orElse(0));
            unrecorded += payment.isPresent() ? 0 : unrecordedRefund;
        }
        // Rounded down, so that nothing can be gained from rounding.
        long refund = LongMath.saturatedMultiply(paid, recoveryPercent) / 100;
        return new Allowed(level, LongMath.saturatedAdd(refund, unrecorded));
    }

    public ActionResult checkTransfer(ItemStack source, EnchantmentLedger ledger, ItemStack target, Holder<Enchantment> enchantment,
            TableCapabilities table, Budget budget) {
        if (!table.allowsTransfer()) {
            return refuse(Reason.WRONG_TABLE);
        }
        Optional<ActionResult> problem = cannotTake(source, enchantment);
        if (problem.isPresent()) {
            return problem.get();
        }
        if (target.isEmpty()) {
            return refuse(Reason.NO_TARGET);
        }
        if (!sameKind.test(source, target)) {
            return refuse(Reason.DIFFERENT_KIND);
        }
        int level = levelOn(source, enchantment);
        ActionResult receiving = upgrades.checkReceiving(target, enchantment, level, table);
        if (!(receiving instanceof Allowed)) {
            return receiving;
        }
        Component purchase = Component.translatable(EvenMoreEnchanting.MOD_ID + ".transferring", Enchantment.getFullname(enchantment, level));
        return budget.afford(new Allowed(level, transferCost(ledger, enchantment, level), transferItems), purchase);
    }

    /** Levels that were not bought, such as from loot, count with their normal price. Otherwise moving them would be free. */
    private long transferCost(EnchantmentLedger ledger, Holder<Enchantment> enchantment, int level) {
        ResourceKey<Enchantment> key = enchantment.unwrapKey().orElseThrow();
        LevelCost normal = upgrades.progression().apply(enchantment).cost();
        long value = 0;
        for (int i = 1; i <= level; i++) {
            long paid = ledger.paidFor(key, i).orElse(0);
            value = LongMath.saturatedAdd(value, paid > 0 ? paid : normal.pointsFor(i));
        }
        return Math.ceilDiv(LongMath.saturatedMultiply(value, transferCostPercent), 100L);
    }

    private static Optional<ActionResult> cannotTake(ItemStack item, Holder<Enchantment> enchantment) {
        Component name = enchantment.value().description();
        if (item.is(Items.ENCHANTED_BOOK)) {
            return Optional.of(refuse(Reason.NOT_APPLICABLE, name));
        }
        if (levelOn(item, enchantment) == 0) {
            return Optional.of(refuse(Reason.NOT_PRESENT, name));
        }
        if (item.getCount() != 1) {
            return Optional.of(refuse(Reason.STACKED));
        }
        if (enchantment.is(NOT_REMOVABLE)) {
            return Optional.of(refuse(Reason.NOT_REMOVABLE, name));
        }
        return Optional.empty();
    }

    private Optional<Component> dependentEnchantment(ItemStack item, Holder<Enchantment> enchantment) {
        ItemEnchantments current = EnchantmentHelper.getEnchantmentsForCrafting(item);
        for (Holder<Enchantment> other : current.keySet()) {
            boolean needsIt = upgrades.progression().apply(other).requires().stream()
                    .anyMatch(prerequisite -> enchantment.is(prerequisite.enchantment()));
            if (needsIt) {
                return Optional.of(other.value().description());
            }
        }
        return Optional.empty();
    }

    private static int levelOn(ItemStack item, Holder<Enchantment> enchantment) {
        return EnchantmentHelper.getEnchantmentsForCrafting(item).getLevel(enchantment);
    }
}
