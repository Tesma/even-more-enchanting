package io.github.tesma.evenmoreenchanting.neoforge;

import io.github.tesma.evenmoreenchanting.core.ledger.EnchantmentLedger;
import io.github.tesma.evenmoreenchanting.core.table.TableCapabilities;
import io.github.tesma.evenmoreenchanting.core.transfer.TransferRules;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Allowed;
import io.github.tesma.evenmoreenchanting.core.upgrade.Budget;
import io.github.tesma.evenmoreenchanting.core.xp.PlayerExperience;
import io.github.tesma.evenmoreenchanting.neoforge.config.ProgressionConfig;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

/** Removes enchantments for experience and moves them between items. The only place that gives experience back. */
public final class EnchantmentTransfers {
    private EnchantmentTransfers() {}

    private static TransferRules rules(HolderLookup.Provider registries) {
        return ProgressionConfig.TRANSFERS.rules(EnchantmentUpgrader.rules(registries));
    }

    public static ActionResult checkRecovery(Player player, ItemStack item, Holder<Enchantment> enchantment, TableCapabilities table) {
        return rules(player.registryAccess()).checkRecovery(item, EnchantedItems.ledger(item), enchantment, table);
    }

    /** Removes the enchantment and its payments, then gives the refund. A refused recovery changes nothing. */
    public static ActionResult recover(ServerPlayer player, ItemStack item, Holder<Enchantment> enchantment, TableCapabilities table) {
        ActionResult result = checkRecovery(player, item, enchantment, table);
        if (result instanceof Allowed allowed) {
            EnchantmentLedger remaining = EnchantedItems.ledger(item).without(key(enchantment));
            EnchantedItems.setLevel(item, enchantment, 0);
            EnchantedItems.setLedger(item, remaining);
            PlayerExperience.give(player, allowed.points());
        }
        return result;
    }

    public static ActionResult checkTransfer(Player player, ItemStack source, ItemStack target, Holder<Enchantment> enchantment, TableCapabilities table) {
        return checkTransfer(player, source, target, enchantment, table, Payment.budget(player));
    }

    /** Checks everything except whether the player can pay, so an allowed result is the price. */
    public static ActionResult checkTransferIgnoringCost(Player player, ItemStack source, ItemStack target, Holder<Enchantment> enchantment, TableCapabilities table) {
        return checkTransfer(player, source, target, enchantment, table, Budget.UNLIMITED);
    }

    private static ActionResult checkTransfer(Player player, ItemStack source, ItemStack target, Holder<Enchantment> enchantment, TableCapabilities table, Budget budget) {
        return Payment.priceFor(player, rules(player.registryAccess())
                .checkTransfer(source, EnchantedItems.ledger(source), target, enchantment, table, budget));
    }

    /** Moves the enchantment and its payments. The fee is not recorded, so it can never be refunded. */
    public static ActionResult transfer(ServerPlayer player, ItemStack source, ItemStack target, Holder<Enchantment> enchantment, TableCapabilities table) {
        ActionResult result = checkTransfer(player, source, target, enchantment, table);
        if (result instanceof Allowed allowed) {
            Payment.take(player, allowed);
            EnchantmentLedger sourceLedger = EnchantedItems.ledger(source);
            EnchantmentLedger targetLedger = EnchantedItems.ledger(target).withPaymentsFrom(sourceLedger, key(enchantment));
            EnchantedItems.setLevel(source, enchantment, 0);
            EnchantedItems.setLedger(source, sourceLedger.without(key(enchantment)));
            EnchantedItems.setLevel(target, enchantment, allowed.level());
            EnchantedItems.setLedger(target, targetLedger);
        }
        return result;
    }

    private static ResourceKey<Enchantment> key(Holder<Enchantment> enchantment) {
        return enchantment.unwrapKey().orElseThrow();
    }
}
