package io.github.tesma.evenmoreenchanting.neoforge.table;

import io.github.tesma.evenmoreenchanting.core.table.TableCapabilities;
import io.github.tesma.evenmoreenchanting.core.table.TableTier;
import io.github.tesma.evenmoreenchanting.core.upgrade.Offer;
import io.github.tesma.evenmoreenchanting.core.upgrade.UpgradeResult.Allowed;
import io.github.tesma.evenmoreenchanting.neoforge.EnchantmentUpgrader;
import io.github.tesma.evenmoreenchanting.neoforge.config.ProgressionConfig;
import java.util.List;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.Holder;
import net.minecraft.core.IdMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * An open enchanting table. It exists twice: on the server, which decides everything, and on the player's client,
 * which only uses it to draw the screen.
 */
public final class TieredEnchantingMenu extends AbstractContainerMenu {
    public static final int WIDTH = 230;
    public static final int HEIGHT = 230;
    public static final int ITEM_X = 12;
    public static final int ITEM_Y = 20;
    public static final int INVENTORY_X = 35;
    public static final int INVENTORY_Y = 148;

    private static final int ITEM_SLOT = 0;
    private static final int INVENTORY_START = 1;
    private static final int HOTBAR_START = 28;
    private static final int INVENTORY_END = 37;

    private final Player player;
    private final ContainerLevelAccess access;
    private final Container container = new SimpleContainer(1);
    private final DataSlot tier = DataSlot.standalone();
    private final DataSlot bookshelfPower;

    /** Client side. The tier and bookshelves arrive from the server right after opening. */
    public TieredEnchantingMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, ContainerLevelAccess.NULL, TableTier.BASIC);
    }

    /** Server side. */
    public TieredEnchantingMenu(int containerId, Inventory inventory, ContainerLevelAccess access, TieredEnchantingTableBlock block) {
        this(containerId, inventory, access, block.tier());
    }

    private TieredEnchantingMenu(int containerId, Inventory inventory, ContainerLevelAccess access, TableTier tier) {
        super(ModTables.MENU.get(), containerId);
        this.player = inventory.player;
        this.access = access;
        addSlot(new Slot(container, 0, ITEM_X, ITEM_Y, Slot.Section.INPUT) {
            @Override
            public boolean mayPlace(ItemStack item) {
                return !EnchantmentUpgrader.offers(player, item, capabilities()).isEmpty();
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });
        addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
        this.tier.set(tier.ordinal());
        addDataSlot(this.tier);
        this.bookshelfPower = addDataSlot(new DataSlot() {
            private int received;

            /** Counted fresh on the server, so removing a bookshelf while the table is open takes effect. */
            @Override
            public int get() {
                return access.evaluate(TieredEnchantingTableBlock::bookshelfPower).orElse(received);
            }

            @Override
            public void set(int value) {
                received = value;
            }
        });
    }

    public TableCapabilities capabilities() {
        return ProgressionConfig.TABLES.capabilities(TableTier.values()[tier.get()], bookshelfPower.get());
    }

    /** Every enchantment that fits the item in the table. */
    public List<Offer> offers() {
        return EnchantmentUpgrader.offers(player, item(), capabilities());
    }

    public ItemStack item() {
        return container.getItem(0);
    }

    /** The number the client sends to buy this enchantment. */
    public int buttonId(Holder<Enchantment> enchantment) {
        return enchantmentIds().getId(enchantment);
    }

    private IdMap<Holder<Enchantment>> enchantmentIds() {
        return player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).asHolderIdMap();
    }

    /** Called when a player clicks an enchantment. The number comes from the client, so it may be anything. */
    @Override
    public boolean clickMenuButton(Player clicker, int buttonId) {
        Holder<Enchantment> enchantment = buttonId < 0 ? null : enchantmentIds().byId(buttonId);
        if (enchantment == null || !(clicker instanceof ServerPlayer buyer)) {
            return false;
        }
        int levelBefore = buyer.experienceLevel;
        if (!(EnchantmentUpgrader.upgrade(buyer, item(), enchantment, capabilities()) instanceof Allowed)) {
            return false;
        }
        container.setChanged();
        buyer.awardStat(Stats.ENCHANT_ITEM);
        CriteriaTriggers.ENCHANTED_ITEM.trigger(buyer, item(), levelBefore - buyer.experienceLevel);
        access.execute((level, pos) -> level.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS,
                1.0F, level.getRandom().nextFloat() * 0.1F + 0.9F));
        return true;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModTables.block(TableTier.values()[tier.get()]));
    }

    /** Shift-click: moves items between the table and the inventory, or between inventory and hotbar. */
    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        Slot slot = slots.get(slotIndex);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved;
        if (slotIndex == ITEM_SLOT) {
            moved = moveItemStackTo(stack, INVENTORY_START, INVENTORY_END, true);
        } else if (moveItemStackTo(stack, ITEM_SLOT, ITEM_SLOT + 1, false)) {
            moved = true;
        } else if (slotIndex < HOTBAR_START) {
            moved = moveItemStackTo(stack, HOTBAR_START, INVENTORY_END, false);
        } else {
            moved = moveItemStackTo(stack, INVENTORY_START, HOTBAR_START, false);
        }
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

    @Override
    public void removed(Player player) {
        super.removed(player);
        access.execute((level, pos) -> clearContainer(player, container));
    }
}
