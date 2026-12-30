package io.github.tesma.evenmoreenchanting.neoforge;

import io.github.tesma.evenmoreenchanting.core.ledger.EnchantmentLedger;
import io.github.tesma.evenmoreenchanting.core.table.TableCapabilities;
import io.github.tesma.evenmoreenchanting.core.upgrade.Offer;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Allowed;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Reason;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Refused;
import io.github.tesma.evenmoreenchanting.core.upgrade.UpgradeRules;
import io.github.tesma.evenmoreenchanting.core.xp.PlayerExperience;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

/** Checks and carries out upgrades. The only place that raises an enchantment and takes the payment. */
public final class EnchantmentUpgrader {
    private EnchantmentUpgrader() {}

    public static UpgradeRules rules(HolderLookup.Provider registries) {
        return new UpgradeRules(registries.lookupOrThrow(Registries.ENCHANTMENT), ProgressionData::of, ItemStack::supportsEnchantment);
    }

    /** What would happen if this player bought the next level now. Players in creative mode do not pay. */
    public static ActionResult check(Player player, ItemStack item, Holder<Enchantment> enchantment, TableCapabilities table) {
        UpgradeRules rules = rules(player.registryAccess());
        if (player.hasInfiniteMaterials()) {
            ActionResult result = rules.checkIgnoringCost(item, enchantment, table);
            return result instanceof Allowed allowed ? new Allowed(allowed.level(), 0) : result;
        }
        return rules.check(item, enchantment, table, PlayerExperience.points(player));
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
            PlayerExperience.spend(player, allowed.points());
            EnchantmentLedger ledger = EnchantedItems.ledger(item)
                    .withPayment(enchantment.unwrapKey().orElseThrow(), allowed.level(), allowed.points());
            EnchantedItems.setLevel(item, enchantment, allowed.level());
            EnchantedItems.setLedger(item, ledger);
        }
        return result;
    }
}
