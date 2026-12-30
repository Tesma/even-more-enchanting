package io.github.tesma.evenmoreenchanting.neoforge.client;

import io.github.tesma.evenmoreenchanting.EvenMoreEnchanting;
import io.github.tesma.evenmoreenchanting.core.table.Bookshelves;
import io.github.tesma.evenmoreenchanting.core.table.TierText;
import io.github.tesma.evenmoreenchanting.core.tree.TreeNode;
import io.github.tesma.evenmoreenchanting.core.upgrade.EnchantmentAction;
import io.github.tesma.evenmoreenchanting.core.upgrade.Offer;
import io.github.tesma.evenmoreenchanting.core.upgrade.UpgradeRules;
import io.github.tesma.evenmoreenchanting.core.xp.PlayerExperience;
import io.github.tesma.evenmoreenchanting.neoforge.EnchantmentUpgrader;
import io.github.tesma.evenmoreenchanting.neoforge.Payment;
import io.github.tesma.evenmoreenchanting.neoforge.table.TieredEnchantingMenu;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import org.jspecify.annotations.Nullable;

/** The screen of all four tables: the item and what to do with it on the left, its enchantments as a tree on the right. */
final class TieredEnchantingScreen extends AbstractContainerScreen<TieredEnchantingMenu> {
    static final MenuScreens.ScreenConstructor<TieredEnchantingMenu, TieredEnchantingScreen> CONSTRUCTOR = TieredEnchantingScreen::new;

    static final String KEY = "gui." + EvenMoreEnchanting.MOD_ID + ".";
    private static final Identifier BACKGROUND = id("textures/gui/container/enchanting_table.png");
    private static final Identifier SLOT_SPRITE = id("enchanting_table/slot");
    private static final int ACTIONS_X = 12;
    private static final int ACTIONS_Y = 71;
    private static final int ACTION_SPACING = 23;
    private static final int TREE_X = 40;
    private static final int TREE_Y = 18;
    private static final int TREE_WIDTH = 250;
    private static final int TREE_HEIGHT = 120;
    private static final int TABLET_Y = 146;
    private static final int TABLET_WIDTH = 56;
    private static final int TABLET_HEIGHT = 80;
    private static final int EXPERIENCE_X = 8;
    private static final int BOOKSHELVES_X = 236;
    private static final int BAR_WIDTH = 40;
    /** How long a click on "remove" waits for the second click, in ticks. */
    private static final int CONFIRM_TICKS = 60;
    private static final int TITLE_COLOR = 0xFFE8D3A0;
    private static final int LABEL_COLOR = 0xFF9A93AD;

    private final Map<EnchantmentAction, ActionButton> actionButtons = new EnumMap<>(EnchantmentAction.class);
    private EnchantmentAction action = EnchantmentAction.UPGRADE;
    private EnchantmentTree tree;
    private @Nullable Holder<Enchantment> confirming;
    private int confirmTicks;

    private TieredEnchantingScreen(TieredEnchantingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, TieredEnchantingMenu.WIDTH, TieredEnchantingMenu.HEIGHT);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(EvenMoreEnchanting.MOD_ID, path);
    }

    @Override
    protected void init() {
        super.init();
        for (EnchantmentAction choice : EnchantmentAction.values()) {
            actionButtons.put(choice, addRenderableWidget(createActionButton(choice)));
        }
        updateActionButtons();
        tree = addRenderableWidget(new EnchantmentTree(leftPos + TREE_X, topPos + TREE_Y, TREE_WIDTH, TREE_HEIGHT, this::describe, this::isRuledOut, this::choose));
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
        super.containerTick();
        updateActionButtons();
        if (confirmTicks > 0 && --confirmTicks == 0) {
            setConfirming(null);
        }
        updateTree();
    }

    private void updateTree() {
        UpgradeRules rules = rules();
        List<TreeNode<Offer>> nodes = TreeNode.arrange(menu.offers(action), (offer, other) ->
                rules.requirements(menu.item(), offer.enchantment()).stream()
                        .anyMatch(requirement -> requirement.enchantment().equals(other.enchantment())));
        tree.show(nodes, menu.item(), accentColor());
    }

    /** The colour of the best tier this table offers. */
    private int accentColor() {
        return ARGB.opaque(TierText.color(menu.capabilities().maxTier()));
    }

    private UpgradeRules rules() {
        return EnchantmentUpgrader.rules(minecraft.player.registryAccess());
    }

    private List<Component> describe(Offer offer) {
        return EnchantmentTooltip.lines(menu, action, offer, rules(), Payment.budget(minecraft.player), offer.enchantment().equals(confirming));
    }

    private boolean isRuledOut(Offer offer) {
        return rules().conflictProblem(menu.item(), offer.enchantment(), menu.capabilities()).isPresent();
    }

    private void choose(Offer offer) {
        // Removing cannot be undone, so it takes two clicks.
        if (action == EnchantmentAction.RECOVER && !offer.enchantment().equals(confirming)) {
            setConfirming(offer.enchantment());
            updateTree();
            return;
        }
        setConfirming(null);
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, menu.buttonId(action, offer.enchantment()));
    }

    private void setConfirming(@Nullable Holder<Enchantment> enchantment) {
        confirming = enchantment;
        confirmTicks = enchantment == null ? 0 : CONFIRM_TICKS;
        tree.mark(enchantment);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        graphics.blit(GuiPipeline.TEXTURED, BACKGROUND, leftPos, topPos, 0.0F, 0.0F, imageWidth, imageHeight, 512, 256);
        if (menu.capabilities().allowsTransfer()) {
            graphics.blitSprite(GuiPipeline.TEXTURED, SLOT_SPRITE, leftPos + TieredEnchantingMenu.ITEM_X - 1, topPos + TieredEnchantingMenu.TARGET_Y - 1, 18, 18);
        }
    }

    /** Replaces the dark labels of normal containers, which could not be read on dark stone. */
    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        graphics.text(font, title, 13, 6, accentColor());
        if (menu.offers(action).isEmpty()) {
            extractHint(graphics, Component.translatable(KEY + (menu.item().isEmpty() ? "insert_item" : "no_enchantments")));
        }

        extractSlotHints(graphics);

        long points = PlayerExperience.points(minecraft.player);
        extractTablet(graphics, EXPERIENCE_X, new ItemStack(Items.EXPERIENCE_BOTTLE), Component.translatable(KEY + "experience"),
                shortNumber(points), minecraft.player.experienceProgress, 0xFF8BE04A,
                Component.translatable(KEY + "experience.tooltip", points, minecraft.player.experienceLevel));

        Bookshelves bookshelves = menu.capabilities().bookshelves();
        int needed = bookshelves.forMaxLevel();
        int power = Math.min(bookshelves.power(), needed);
        extractTablet(graphics, BOOKSHELVES_X, new ItemStack(Items.BOOKSHELF), Component.translatable(KEY + "bookshelves"),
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

    private void extractHint(GuiGraphicsExtractor graphics, Component text) {
        List<FormattedCharSequence> lines = font.split(text, TREE_WIDTH - 20);
        int y = TREE_Y + TREE_HEIGHT - 4 - lines.size() * font.lineHeight;
        for (FormattedCharSequence line : lines) {
            graphics.text(font, line, TREE_X + (TREE_WIDTH - font.width(line)) / 2, y, TITLE_COLOR);
            y += font.lineHeight;
        }
    }

    /** One of the two carved stones beside the inventory: icon, name, value and a bar. */
    private void extractTablet(GuiGraphicsExtractor graphics, int x, ItemStack icon, Component name, String value, float filled, int color, Component tooltip) {
        int middle = x + TABLET_WIDTH / 2;
        graphics.item(icon, middle - 8, TABLET_Y + 9);
        graphics.text(font, name, middle - font.width(name) / 2, TABLET_Y + 30, LABEL_COLOR);
        graphics.text(font, value, middle - font.width(value) / 2, TABLET_Y + 43, TITLE_COLOR);
        int left = middle - BAR_WIDTH / 2;
        int top = TABLET_Y + 57;
        graphics.fill(left - 1, top - 1, left + BAR_WIDTH + 1, top + 5, 0xFF7D5A26);
        graphics.fill(left, top, left + BAR_WIDTH, top + 4, 0xFF0C0B10);
        graphics.fill(left, top, left + Math.round(BAR_WIDTH * Math.clamp(filled, 0, 1)), top + 4, color);
        if (isHovering(x, TABLET_Y, TABLET_WIDTH, TABLET_HEIGHT, graphics.mouseX(), graphics.mouseY())) {
            graphics.setTooltipForNextFrame(font, font.split(tooltip, 170), graphics.mouseX(), graphics.mouseY());
        }
    }

    /** Huge amounts do not fit on the tablet; its tooltip shows them in full. */
    private static String shortNumber(long number) {
        if (number < 1_000_000) {
            return String.format(Locale.ROOT, "%,d", number);
        }
        return number < 1_000_000_000 ? String.format(Locale.ROOT, "%.1fM", number / 1e6) : String.format(Locale.ROOT, "%.1fB", number / 1e9);
    }
}
