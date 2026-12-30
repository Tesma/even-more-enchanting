package io.github.tesma.evenmoreenchanting.neoforge;

import io.github.tesma.evenmoreenchanting.core.ledger.EnchantmentLedger;
import io.github.tesma.evenmoreenchanting.core.table.TableCapabilities;
import io.github.tesma.evenmoreenchanting.core.upgrade.Offer;
import io.github.tesma.evenmoreenchanting.core.upgrade.UpgradeResult;
import io.github.tesma.evenmoreenchanting.core.upgrade.UpgradeResult.Allowed;
import io.github.tesma.evenmoreenchanting.core.upgrade.UpgradeResult.Reason;
import io.github.tesma.evenmoreenchanting.core.upgrade.UpgradeResult.Refused;
import io.github.tesma.evenmoreenchanting.core.upgrade.UpgradeRules;
import io.github.tesma.evenmoreenchanting.core.xp.PlayerExperience;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/** Checks and carries out upgrades. The only place that raises an enchantment and takes the payment. */
public final class EnchantmentUpgrader {
    private EnchantmentUpgrader() {}

    public static UpgradeRules rules(HolderLookup.Provider registries) {
        return new UpgradeRules(registries.lookupOrThrow(Registries.ENCHANTMENT), ProgressionData::of, ItemStack::supportsEnchantment);
    }

    /** What would happen if this player bought the next level now. Players in creative mode do not pay. */
    public static UpgradeResult check(Player player, ItemStack item, Holder<Enchantment> enchantment, TableCapabilities table) {
        UpgradeRules rules = rules(player.registryAccess());
        if (player.hasInfiniteMaterials()) {
            UpgradeResult result = rules.checkIgnoringCost(item, enchantment, table);
            return result instanceof Allowed allowed ? new Allowed(allowed.newLevel(), 0) : result;
        }
        return rules.check(item, enchantment, table, PlayerExperience.points(player));
    }

    /** Every enchantment that fits the item, lowest tier first, including those that cannot be bought right now. */
    public static List<Offer> offers(Player player, ItemStack item, TableCapabilities table) {
        return player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements()
                .map(enchantment -> new Offer(enchantment, ProgressionData.of(enchantment).tier(), check(player, item, enchantment, table)))
                .filter(offer -> !(offer.result() instanceof Refused refused
                        && (refused.reason() == Reason.DISABLED || refused.reason() == Reason.NOT_APPLICABLE)))
                .sorted(Comparator.comparingInt(Offer::tier).thenComparing(offer -> offer.enchantment().getRegisteredName()))
                .toList();
    }

    /** Raises the enchantment by one level if allowed. A refused upgrade changes nothing. */
    public static UpgradeResult upgrade(ServerPlayer player, ItemStack item, Holder<Enchantment> enchantment, TableCapabilities table) {
        UpgradeResult result = check(player, item, enchantment, table);
        if (result instanceof Allowed allowed) {
            PlayerExperience.spend(player, allowed.cost());
            recordPayment(item, enchantment, allowed);
            setLevel(item, enchantment, allowed.newLevel());
        }
        return result;
    }

    private static void recordPayment(ItemStack item, Holder<Enchantment> enchantment, Allowed upgrade) {
        ItemEnchantments before = EnchantmentHelper.getEnchantmentsForCrafting(item);
        // Forget payments for levels lost since the last upgrade, such as at an anvil or grindstone.
        EnchantmentLedger ledger = item.getOrDefault(ModDataComponents.LEDGER.get(), EnchantmentLedger.EMPTY)
                .matching(key -> levelOf(before, key))
                .withPayment(enchantment.unwrapKey().orElseThrow(), upgrade.newLevel(), upgrade.cost());
        item.set(ModDataComponents.LEDGER.get(), ledger);
    }

    private static int levelOf(ItemEnchantments enchantments, ResourceKey<Enchantment> key) {
        for (Holder<Enchantment> enchantment : enchantments.keySet()) {
            if (enchantment.is(key)) {
                return enchantments.getLevel(enchantment);
            }
        }
        return 0;
    }

    private static void setLevel(ItemStack item, Holder<Enchantment> enchantment, int level) {
        // Not EnchantmentHelper.updateEnchantments: it silently does nothing on items without an enchantments component.
        ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(EnchantmentHelper.getEnchantmentsForCrafting(item));
        enchantments.set(enchantment, level);
        EnchantmentHelper.setEnchantments(item, enchantments.toImmutable());
    }
}
