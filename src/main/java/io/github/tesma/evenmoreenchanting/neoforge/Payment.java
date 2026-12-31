package io.github.tesma.evenmoreenchanting.neoforge;

import io.github.tesma.evenmoreenchanting.core.progression.ItemCost;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Allowed;
import io.github.tesma.evenmoreenchanting.core.upgrade.Budget;
import io.github.tesma.evenmoreenchanting.core.xp.PlayerExperience;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Pays with a player's experience and items. Players in creative mode do not pay. */
public final class Payment {
    private Payment() {}

    public static Budget budget(Player player) {
        return player.hasInfiniteMaterials()
                ? Budget.UNLIMITED
                : new Budget(PlayerExperience.points(player), player.getInventory()::countItem);
    }

    /** The price this player really pays. */
    public static ActionResult priceFor(Player player, ActionResult result) {
        return result instanceof Allowed allowed ? priceFor(player, allowed) : result;
    }

    static Allowed priceFor(Player player, Allowed price) {
        return player.hasInfiniteMaterials() ? new Allowed(price.level(), 0) : price;
    }

    /** The caller must have checked the price against {@link #budget}. */
    public static void take(ServerPlayer player, Allowed price) {
        PlayerExperience.spend(player, price.points());
        for (ItemCost cost : price.items()) {
            takeItems(player.getInventory(), cost);
        }
    }

    private static void takeItems(Inventory inventory, ItemCost cost) {
        int remaining = cost.count();
        for (int slot = 0; slot < inventory.getContainerSize() && remaining > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(cost.item())) {
                remaining -= inventory.removeItem(slot, Math.min(remaining, stack.getCount())).getCount();
            }
        }
    }
}
