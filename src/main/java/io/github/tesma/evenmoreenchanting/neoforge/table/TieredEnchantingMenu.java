package io.github.tesma.evenmoreenchanting.neoforge.table;

import io.github.tesma.evenmoreenchanting.EvenMoreEnchanting;
import io.github.tesma.evenmoreenchanting.core.table.TableCapabilities;
import io.github.tesma.evenmoreenchanting.core.table.TableTier;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Allowed;
import io.github.tesma.evenmoreenchanting.core.upgrade.EnchantmentAction;
import io.github.tesma.evenmoreenchanting.core.upgrade.Offer;
import io.github.tesma.evenmoreenchanting.neoforge.EnchantmentTransfers;
import io.github.tesma.evenmoreenchanting.neoforge.EnchantmentUpgrader;
import io.github.tesma.evenmoreenchanting.neoforge.ProgressionData;
import io.github.tesma.evenmoreenchanting.neoforge.config.ProgressionConfig;
import java.util.List;
import java.util.Optional;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.Holder;
import net.minecraft.core.IdMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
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
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/**
 * An open enchanting table. It exists twice: on the server, which decides everything, and on the player's client,
 * which only uses it to draw the screen.
 */
public final class TieredEnchantingMenu extends AbstractContainerMenu {
    public static final int WIDTH = 300;
    public static final int HEIGHT = 232;
    public static final int ITEM_X = 14;
    public static final int ITEM_Y = 22;
    public static final int TARGET_Y = 44;
    public static final int INVENTORY_X = 70;
    public static final int INVENTORY_Y = 148;

    private static final int ITEM_SLOT = 0;
    private static final int TARGET_SLOT = 1;
    private static final int INVENTORY_START = 2;
    private static final int HOTBAR_START = 29;
    private static final int INVENTORY_END = 38;

    private static final EnchantmentAction[] ACTIONS = EnchantmentAction.values();

    private final Player player;
    private final ContainerLevelAccess access;
    private final Container container = new SimpleContainer(2);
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
        addSlot(new EnchantableSlot(ITEM_SLOT, ITEM_Y, Slot.Section.INPUT, "item"));
        addSlot(new EnchantableSlot(TARGET_SLOT, TARGET_Y, Slot.Section.SECOND_INPUT, "target") {
            @Override
            public boolean isActive() {
                return capabilities().allowsTransfer();
            }

            /** An item left alone here can only be taken out. */
            @Override
            public boolean mayPlace(ItemStack item) {
                return isActive() && itemSlot().hasItem() && super.mayPlace(item);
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

    public TableTier tableTier() {
        return TableTier.values()[tier.get()];
    }

    public TableCapabilities capabilities() {
        return ProgressionConfig.TABLES.capabilities(tableTier(), bookshelfPower.get());
    }

    /** The list to show: enchantments that fit the item when upgrading, otherwise the ones it has. */
    public List<Offer> offers(EnchantmentAction action) {
        if (action == EnchantmentAction.UPGRADE) {
            return EnchantmentUpgrader.offers(player, item(), capabilities());
        }
        return EnchantmentHelper.getEnchantmentsForCrafting(item()).keySet().stream()
                .map(enchantment -> new Offer(enchantment, ProgressionData.of(enchantment).tier(), check(action, enchantment)))
                .sorted(Offer.ORDER)
                .toList();
    }

    /** What an action costs, or gives back when recovering, even if the player cannot pay it. Empty if it has no price. */
    public Optional<Allowed> price(EnchantmentAction action, Holder<Enchantment> enchantment) {
        if (action == EnchantmentAction.UPGRADE) {
            return EnchantmentUpgrader.price(player, item(), enchantment, capabilities());
        }
        ActionResult result = action == EnchantmentAction.RECOVER
                ? check(action, enchantment)
                : EnchantmentTransfers.checkTransferIgnoringCost(player, item(), target(), enchantment, capabilities());
        return result instanceof Allowed price ? Optional.of(price) : Optional.empty();
    }

    private ActionResult check(EnchantmentAction action, Holder<Enchantment> enchantment) {
        return switch (action) {
            case UPGRADE -> EnchantmentUpgrader.check(player, item(), enchantment, capabilities());
            case RECOVER -> EnchantmentTransfers.checkRecovery(player, item(), enchantment, capabilities());
            case TRANSFER -> EnchantmentTransfers.checkTransfer(player, item(), target(), enchantment, capabilities());
        };
    }

    private ActionResult perform(EnchantmentAction action, ServerPlayer buyer, Holder<Enchantment> enchantment) {
        return switch (action) {
            case UPGRADE -> EnchantmentUpgrader.upgrade(buyer, item(), enchantment, capabilities());
            case RECOVER -> EnchantmentTransfers.recover(buyer, item(), enchantment, capabilities());
            case TRANSFER -> EnchantmentTransfers.transfer(buyer, item(), target(), enchantment, capabilities());
        };
    }

    public ItemStack item() {
        return container.getItem(ITEM_SLOT);
    }

    public Slot itemSlot() {
        return slots.get(ITEM_SLOT);
    }

    public Slot targetSlot() {
        return slots.get(TARGET_SLOT);
    }

    /** The item that receives an enchantment in a transfer. */
    public ItemStack target() {
        return container.getItem(TARGET_SLOT);
    }

    /** The number the client sends when an enchantment is clicked: which one, and what to do with it. */
    public int buttonId(EnchantmentAction action, Holder<Enchantment> enchantment) {
        return enchantmentIds().getId(enchantment) * ACTIONS.length + action.ordinal();
    }

    private IdMap<Holder<Enchantment>> enchantmentIds() {
        return player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).asHolderIdMap();
    }

    /** Called when a player clicks an enchantment. The number comes from the client, so it may be anything. */
    @Override
    public boolean clickMenuButton(Player clicker, int buttonId) {
        if (buttonId < 0 || !(clicker instanceof ServerPlayer buyer)) {
            return false;
        }
        EnchantmentAction action = ACTIONS[buttonId % ACTIONS.length];
        Holder<Enchantment> enchantment = enchantmentIds().byId(buttonId / ACTIONS.length);
        int levelBefore = buyer.experienceLevel;
        if (enchantment == null || !(perform(action, buyer, enchantment) instanceof Allowed)) {
            return false;
        }
        container.setChanged();
        if (action == EnchantmentAction.UPGRADE) {
            buyer.awardStat(Stats.ENCHANT_ITEM);
            CriteriaTriggers.ENCHANTED_ITEM.trigger(buyer, item(), levelBefore - buyer.experienceLevel);
        }
        SoundEvent sound = action == EnchantmentAction.RECOVER ? SoundEvents.GRINDSTONE_USE : SoundEvents.ENCHANTMENT_TABLE_USE;
        access.execute((level, pos) -> level.playSound(null, pos, sound, SoundSource.BLOCKS,
                1.0F, level.getRandom().nextFloat() * 0.1F + 0.9F));
        return true;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModTables.block(tableTier()));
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
        if (slotIndex < INVENTORY_START) {
            moved = moveItemStackTo(stack, INVENTORY_START, INVENTORY_END, true);
        } else if (moveItemStackTo(stack, ITEM_SLOT, INVENTORY_START, false)) {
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

    /** Holds one item that can have enchantments. */
    private class EnchantableSlot extends Slot {
        private final Component hint;

        /** @param name of the icon that an empty slot shows, and of the text that explains it */
        EnchantableSlot(int index, int y, Slot.Section section, String name) {
            super(TieredEnchantingMenu.this.container, index, ITEM_X, y, section);
            setBackground(Identifier.fromNamespaceAndPath(EvenMoreEnchanting.MOD_ID, "enchanting_table/empty_slot_" + name));
            hint = Component.translatable("gui." + EvenMoreEnchanting.MOD_ID + ".slot." + name);
        }

        @Override
        public Component getNarrationName() {
            return hint;
        }

        @Override
        public boolean mayPlace(ItemStack item) {
            return !EnchantmentUpgrader.offers(player, item, capabilities()).isEmpty();
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }
}
