package io.github.tesma.evenmoreenchanting.neoforge;

import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerListener;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;

/**
 * Forgets payments when a grindstone removes enchantments. The grindstone copies the item, ledger included, so
 * otherwise a cheap book could bring an enchantment back and the old payment would be refunded for it.
 */
public final class GrindstoneLedgerCleanup implements ContainerListener {
    private static final GrindstoneLedgerCleanup INSTANCE = new GrindstoneLedgerCleanup();

    private GrindstoneLedgerCleanup() {}

    static void onOpen(PlayerContainerEvent.Open event) {
        watch(event.getContainer());
    }

    public static void watch(AbstractContainerMenu menu) {
        if (menu instanceof GrindstoneMenu) {
            menu.addSlotListener(INSTANCE);
        }
    }

    /** Runs as soon as the result appears, before anyone can take it. */
    @Override
    public void slotChanged(AbstractContainerMenu menu, int slotIndex, ItemStack copy) {
        if (slotIndex == GrindstoneMenu.RESULT_SLOT) {
            ItemStack result = menu.getSlot(slotIndex).getItem();
            if (result.has(ModDataComponents.LEDGER.get())) {
                EnchantedItems.setLedger(result, EnchantedItems.ledger(result));
            }
        }
    }

    @Override
    public void dataChanged(AbstractContainerMenu menu, int id, int value) {}
}
