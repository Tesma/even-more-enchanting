package io.github.tesma.evenmoreenchanting.neoforge;

import io.github.tesma.evenmoreenchanting.core.ledger.EnchantmentLedger;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/** Reads and changes the enchantments of an item together with the record of what was paid for them. */
public final class EnchantedItems {
    private EnchantedItems() {}

    /** Payments for the enchantments the item still has. Levels lost since then, such as to a command, do not count. */
    public static EnchantmentLedger ledger(ItemStack item) {
        ItemEnchantments enchantments = EnchantmentHelper.getEnchantmentsForCrafting(item);
        return item.getOrDefault(ModDataComponents.LEDGER.get(), EnchantmentLedger.EMPTY).matching(key -> {
            for (Holder<Enchantment> enchantment : enchantments.keySet()) {
                if (enchantment.is(key)) {
                    return enchantments.getLevel(enchantment);
                }
            }
            return 0;
        });
    }

    /** Removes an enchantment and what was paid for it. */
    public static void remove(ItemStack item, Holder<Enchantment> enchantment) {
        EnchantmentLedger remaining = ledger(item).without(enchantment.unwrapKey().orElseThrow());
        setLevel(item, enchantment, 0);
        setLedger(item, remaining);
    }

    /** Items without payments get no ledger at all, so they still stack and compare like any other item. */
    static void setLedger(ItemStack item, EnchantmentLedger ledger) {
        if (ledger.payments().isEmpty()) {
            item.remove(ModDataComponents.LEDGER.get());
        } else {
            item.set(ModDataComponents.LEDGER.get(), ledger);
        }
    }

    /** Level 0 removes the enchantment. */
    static void setLevel(ItemStack item, Holder<Enchantment> enchantment, int level) {
        // Not EnchantmentHelper.updateEnchantments: it silently does nothing on items without an enchantments component.
        ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(EnchantmentHelper.getEnchantmentsForCrafting(item));
        enchantments.set(enchantment, level);
        EnchantmentHelper.setEnchantments(item, enchantments.toImmutable());
    }
}
