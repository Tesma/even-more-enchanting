package io.github.tesma.evenmoreenchanting.neoforge.cleansing;

import io.github.tesma.evenmoreenchanting.EvenMoreEnchanting;
import io.github.tesma.evenmoreenchanting.core.cleansing.CurseRemoval;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Allowed;
import io.github.tesma.evenmoreenchanting.core.upgrade.Budget;
import io.github.tesma.evenmoreenchanting.neoforge.EnchantedItems;
import io.github.tesma.evenmoreenchanting.neoforge.Payment;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/** Removes curses for a price. The only place that can. */
public final class CurseCleansing {
    /** Loaded from {@code data/evenmoreenchanting/data_maps/enchantment/curse_removal.json} in every mod and datapack. */
    public static final DataMapType<Enchantment, CurseRemoval> DATA_MAP = DataMapType
            .builder(Identifier.fromNamespaceAndPath(EvenMoreEnchanting.MOD_ID, "curse_removal"), Registries.ENCHANTMENT, CurseRemoval.CODEC)
            .synced(CurseRemoval.CODEC, true)
            .build();

    private CurseCleansing() {}

    static void register(RegisterDataMapTypesEvent event) {
        event.register(DATA_MAP);
    }

    /** The enchantments of an item that the altar can remove. Enchanted books are left as they are. */
    public static List<Holder<Enchantment>> cursesOn(ItemStack item) {
        if (item.is(Items.ENCHANTED_BOOK)) {
            return List.of();
        }
        return EnchantmentHelper.getEnchantmentsForCrafting(item).keySet().stream()
                .filter(enchantment -> enchantment.getData(DATA_MAP) != null)
                .toList();
    }

    public static ActionResult check(Player player, ItemStack item, Holder<Enchantment> curse) {
        return check(player, item, curse, Payment.budget(player));
    }

    /** Checks everything except whether the player can pay, so an allowed result is the price. */
    public static ActionResult checkIgnoringCost(Player player, ItemStack item, Holder<Enchantment> curse) {
        return check(player, item, curse, Budget.UNLIMITED);
    }

    private static ActionResult check(Player player, ItemStack item, Holder<Enchantment> curse, Budget budget) {
        return Payment.priceFor(player, CurseRemoval.check(item, curse, Optional.ofNullable(curse.getData(DATA_MAP)), budget));
    }

    /** Takes the price and removes the curse. A refused cleansing changes nothing. */
    public static ActionResult cleanse(ServerPlayer player, ItemStack item, Holder<Enchantment> curse) {
        ActionResult result = check(player, item, curse);
        if (result instanceof Allowed allowed) {
            Payment.take(player, allowed);
            EnchantedItems.remove(item, curse);
        }
        return result;
    }
}
