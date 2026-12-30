package io.github.tesma.evenmoreenchanting.neoforge;

import io.github.tesma.evenmoreenchanting.core.ledger.EnchantmentLedger;
import io.github.tesma.evenmoreenchanting.core.table.TableCapabilities;
import io.github.tesma.evenmoreenchanting.core.upgrade.Offer;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Allowed;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Reason;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Refused;
import io.github.tesma.evenmoreenchanting.core.upgrade.UpgradeRules;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** Checks and carries out upgrades. The only place that raises an enchantment and takes the payment. */
public final class EnchantmentUpgrader {
    private EnchantmentUpgrader() {}

    public static UpgradeRules rules(HolderLookup.Provider registries) {
        return new UpgradeRules(registries.lookupOrThrow(Registries.ENCHANTMENT), ProgressionData::of, ItemStack::supportsEnchantment);
    }

    /** What would happen if this player bought the next level now. */
    public static ActionResult check(Player player, ItemStack item, Holder<Enchantment> enchantment, TableCapabilities table) {
        return Payment.priceFor(player, rules(player.registryAccess()).check(item, enchantment, table, Payment.budget(player)));
    }

    /** What the next level costs, even if something else is missing. Empty at the maximum level. */
    public static Optional<Allowed> price(Player player, ItemStack item, Holder<Enchantment> enchantment, TableCapabilities table) {
        int level = EnchantmentHelper.getEnchantmentsForCrafting(item).getLevel(enchantment) + 1;
        return level > enchantment.value().getMaxLevel()
                ? Optional.empty()
                : Optional.of(Payment.priceFor(player, rules(player.registryAccess()).price(enchantment, level, table)));
    }

    /** Every enchantment that fits the item, lowest tier first, including those that cannot be bought right now. */
    public static List<Offer> offers(Player player, ItemStack item, TableCapabilities table) {
        return player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements()
                .map(enchantment -> new Offer(enchantment, ProgressionData.of(enchantment).tier(), check(player, item, enchantment, table)))
                .filter(offer -> !(offer.result() instanceof Refused refused
                        && (refused.reason() == Reason.DISABLED || refused.reason() == Reason.NOT_APPLICABLE)))
                .sorted(Offer.ORDER)
                .toList();
    }

    /** Raises the enchantment by one level if allowed. A refused upgrade changes nothing. */
    public static ActionResult upgrade(ServerPlayer player, ItemStack item, Holder<Enchantment> enchantment, TableCapabilities table) {
        ActionResult result = check(player, item, enchantment, table);
        if (result instanceof Allowed allowed) {
            Payment.take(player, allowed);
            EnchantmentLedger ledger = EnchantedItems.ledger(item)
                    .withPayment(enchantment.unwrapKey().orElseThrow(), allowed.level(), allowed.points());
            EnchantedItems.setLevel(item, enchantment, allowed.level());
            EnchantedItems.setLedger(item, ledger);
        }
        return result;
    }
}
