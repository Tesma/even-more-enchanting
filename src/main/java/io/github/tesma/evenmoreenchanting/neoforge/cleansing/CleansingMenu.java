package io.github.tesma.evenmoreenchanting.neoforge.cleansing;

import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Allowed;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.IdMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * An open Cleansing Altar. It has no slot for the cursed item, because armour with Curse of Binding could not be put
 * there. Instead it works on everything the player carries and wears.
 */
public final class CleansingMenu extends AbstractContainerMenu {
    public static final int WIDTH = 300;
    public static final int HEIGHT = 232;
    private static final int INVENTORY_X = 70;
    private static final int INVENTORY_Y = 148;
    private static final int HOTBAR_START = 27;
    private static final int INVENTORY_END = 36;
    /** Head, chest, legs, feet and off hand, as numbered by {@link Inventory}. */
    private static final int[] WORN = {39, 38, 37, 36, Inventory.SLOT_OFFHAND};

    private final Player player;
    private final ContainerLevelAccess access;

    /** Client side. */
    public CleansingMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, ContainerLevelAccess.NULL);
    }

    /** Server side. */
    public CleansingMenu(int containerId, Inventory inventory, ContainerLevelAccess access) {
        super(ModCleansing.MENU.get(), containerId);
        this.player = inventory.player;
        this.access = access;
        addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
        for (int index : WORN) {
            addSlot(new WornSlot(inventory, index));
        }
    }

    /** The slots with cursed items, worn ones first. */
    public List<Slot> cursedSlots() {
        return slots.stream()
                .filter(slot -> !CurseCleansing.cursesOn(slot.getItem()).isEmpty())
                .sorted((slot, other) -> Boolean.compare(isWorn(other), isWorn(slot)))
                .toList();
    }

    public static boolean isWorn(Slot slot) {
        return slot instanceof WornSlot;
    }

    /** The number the client sends when a curse is clicked: which one, and on which item. */
    public int buttonId(Slot slot, Holder<Enchantment> curse) {
        return enchantmentIds().getId(curse) * slots.size() + slot.index;
    }

    private IdMap<Holder<Enchantment>> enchantmentIds() {
        return player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).asHolderIdMap();
    }

    /** Called when a player clicks a curse. The number comes from the client, so it may be anything. */
    @Override
    public boolean clickMenuButton(Player clicker, int buttonId) {
        if (buttonId < 0 || !(clicker instanceof ServerPlayer buyer)) {
            return false;
        }
        Slot slot = slots.get(buttonId % slots.size());
        Holder<Enchantment> curse = enchantmentIds().byId(buttonId / slots.size());
        if (curse == null || !(CurseCleansing.cleanse(buyer, slot.getItem(), curse) instanceof Allowed)) {
            return false;
        }
        slot.setChanged();
        access.execute((level, pos) -> {
            level.playSound(null, pos, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.0F, 1.2F);
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 40, 0.25, 0.3, 0.25, 0.3);
            }
        });
        return true;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModCleansing.ALTAR.get());
    }

    /** Shift-click: moves items between the inventory and the hotbar. */
    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        Slot slot = slots.get(slotIndex);
        if (!slot.hasItem() || slotIndex >= INVENTORY_END) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved = slotIndex < HOTBAR_START
                ? moveItemStackTo(stack, HOTBAR_START, INVENTORY_END, false)
                : moveItemStackTo(stack, 0, HOTBAR_START, false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        slot.onTake(player, stack);
        return original;
    }

    /** Never shown. It only keeps the client informed about what the player wears while the altar is open. */
    private static final class WornSlot extends Slot {
        WornSlot(Inventory inventory, int index) {
            super(inventory, index, 0, 0, Section.EQUIPMENT);
        }

        @Override
        public boolean isActive() {
            return false;
        }

        @Override
        public boolean mayPlace(ItemStack item) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }
    }
}
