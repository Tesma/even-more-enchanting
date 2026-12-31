package io.github.tesma.evenmoreenchanting.neoforge.client;

import io.github.tesma.evenmoreenchanting.core.table.Bookshelves;
import io.github.tesma.evenmoreenchanting.core.table.TierText;
import io.github.tesma.evenmoreenchanting.core.tree.TreeNode;
import io.github.tesma.evenmoreenchanting.core.upgrade.EnchantmentAction;
import io.github.tesma.evenmoreenchanting.core.upgrade.Offer;
import io.github.tesma.evenmoreenchanting.core.upgrade.UpgradeRules;
import io.github.tesma.evenmoreenchanting.neoforge.EnchantmentUpgrader;
import io.github.tesma.evenmoreenchanting.neoforge.Payment;
import io.github.tesma.evenmoreenchanting.neoforge.table.TieredEnchantingMenu;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The screen of all four tables: the item and what to do with it on the left, its enchantments as a tree on the right. */
final class TieredEnchantingScreen extends RuneScreen<TieredEnchantingMenu> {
    static final MenuScreens.ScreenConstructor<TieredEnchantingMenu, TieredEnchantingScreen> CONSTRUCTOR = TieredEnchantingScreen::new;

    private static final Identifier SLOT_SPRITE = id("enchanting_table/slot");
    private static final int ACTIONS_Y = 71;
    private final Map<EnchantmentAction, ActionButton> actionButtons = new EnumMap<>(EnchantmentAction.class);
    private EnchantmentAction action = EnchantmentAction.UPGRADE;
    private TieredEnchantingScreen(TieredEnchantingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, TieredEnchantingMenu.WIDTH, TieredEnchantingMenu.HEIGHT, "enchanting_table");
    }

    @Override
    protected void init() {
        super.init();
        for (EnchantmentAction choice : EnchantmentAction.values()) {
            actionButtons.put(choice, addRenderableWidget(createActionButton(choice)));
        }
        updateActionButtons();
        updateTree();
    }

    private ActionButton createActionButton(EnchantmentAction choice) {
        ItemStack icon = new ItemStack(switch (choice) {
            case UPGRADE -> Items.ENCHANTED_BOOK;
            case RECOVER -> Items.EXPERIENCE_BOTTLE;
            case TRANSFER -> Items.HOPPER;
        });
        return new ActionButton(leftPos + ACTIONS_X, topPos + ACTIONS_Y + choice.ordinal() * ACTION_SPACING,
                Component.translatable(KEY + "action." + choice.id()), icon, () -> action == choice, () -> select(choice));
    }

    private void select(EnchantmentAction choice) {
        action = choice;
        setConfirming(null);
        updateTree();
    }

    /** Tables that can only upgrade need no buttons. What a table can do arrives shortly after the screen opens. */
    private void updateActionButtons() {
        boolean recovery = menu.capabilities().allowsRecovery();
        boolean transfer = menu.capabilities().allowsTransfer();
        actionButtons.get(EnchantmentAction.UPGRADE).setVisible(recovery || transfer);
        actionButtons.get(EnchantmentAction.RECOVER).setVisible(recovery);
        actionButtons.get(EnchantmentAction.TRANSFER).setVisible(transfer);
    }

    @Override
    protected void containerTick() {
        updateActionButtons();
        super.containerTick();
    }

    @Override
    protected void updateTree() {
        UpgradeRules rules = rules();
        List<TreeNode<Offer>> nodes = TreeNode.arrange(menu.offers(action), (offer, other) ->
                rules.requirements(menu.item(), offer.enchantment()).stream()
                        .anyMatch(requirement -> requirement.enchantment().equals(other.enchantment())));
        tree.show(nodes, menu.item(), accentColor());
    }

    /** The colour of the best tier this table offers. */
    @Override
    protected int accentColor() {
        return ARGB.opaque(TierText.color(menu.capabilities().maxTier()));
    }

    private UpgradeRules rules() {
        return EnchantmentUpgrader.rules(minecraft.player.registryAccess());
    }

    @Override
    protected List<Component> describe(Offer offer) {
        return EnchantmentTooltip.lines(menu, action, offer, rules(), Payment.budget(minecraft.player), isConfirming(offer.enchantment()));
    }

    @Override
    protected boolean isRuledOut(Offer offer) {
        return rules().conflictProblem(menu.item(), offer.enchantment(), menu.capabilities()).isPresent();
    }

    @Override
    protected void choose(Offer offer) {
        // Removing cannot be undone, so it takes two clicks.
        if (action == EnchantmentAction.RECOVER && !isConfirmed(offer.enchantment())) {
            return;
        }
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, menu.buttonId(action, offer.enchantment()));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        if (menu.capabilities().allowsTransfer()) {
            graphics.blitSprite(GuiPipeline.TEXTURED, SLOT_SPRITE, leftPos + TieredEnchantingMenu.ITEM_X - 1, topPos + TieredEnchantingMenu.TARGET_Y - 1, 18, 18);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        super.extractLabels(graphics);
        if (menu.offers(action).isEmpty()) {
            extractHint(graphics, Component.translatable(KEY + (menu.item().isEmpty() ? "insert_item" : "no_enchantments")));
        }

        extractSlotHints(graphics);

        Bookshelves bookshelves = menu.capabilities().bookshelves();
        int needed = bookshelves.forMaxLevel();
        int power = Math.min(bookshelves.power(), needed);
        extractTablet(graphics, RIGHT_TABLET_X, new ItemStack(Items.BOOKSHELF), Component.translatable(KEY + "bookshelves"),
                needed == 0 ? "-" : power + "/" + needed, needed == 0 ? 1 : (float) power / needed, accentColor(),
                Component.translatable(KEY + (needed == 0 ? "bookshelves.not_needed" : "bookshelves.tooltip"), power, needed));
    }

    /** Explains the empty slots, whose icons alone may not be clear. Greys out the second one while it is of no use. */
    private void extractSlotHints(GuiGraphicsExtractor graphics) {
        Slot item = menu.itemSlot();
        Slot target = menu.targetSlot();
        boolean targetLocked = target.isActive() && !target.hasItem() && !item.hasItem();
        if (targetLocked) {
            graphics.fill(target.x, target.y, target.x + 16, target.y + 16, 0xB02B2A33);
        }
        extractSlotHint(graphics, item, item.getNarrationName());
        extractSlotHint(graphics, target, targetLocked ? Component.translatable(KEY + "slot.target_locked") : target.getNarrationName());
    }

    private void extractSlotHint(GuiGraphicsExtractor graphics, Slot slot, Component hint) {
        if (slot.isActive() && !slot.hasItem() && isHovering(slot.x, slot.y, 16, 16, graphics.mouseX(), graphics.mouseY())) {
            graphics.setTooltipForNextFrame(font, font.split(hint, 170), graphics.mouseX(), graphics.mouseY());
        }
    }
}
