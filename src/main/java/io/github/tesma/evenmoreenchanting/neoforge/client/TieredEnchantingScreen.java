package io.github.tesma.evenmoreenchanting.neoforge.client;

import io.github.tesma.evenmoreenchanting.EvenMoreEnchanting;
import io.github.tesma.evenmoreenchanting.core.table.Bookshelves;
import io.github.tesma.evenmoreenchanting.core.upgrade.EnchantmentAction;
import io.github.tesma.evenmoreenchanting.core.upgrade.Offer;
import io.github.tesma.evenmoreenchanting.core.upgrade.TreeNode;
import io.github.tesma.evenmoreenchanting.core.upgrade.UpgradeRules;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Allowed;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Refused;
import io.github.tesma.evenmoreenchanting.core.xp.PlayerExperience;
import io.github.tesma.evenmoreenchanting.neoforge.EnchantmentUpgrader;
import io.github.tesma.evenmoreenchanting.neoforge.table.TieredEnchantingMenu;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractScrollArea;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ScrollableLayout;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.components.inventory.IconRadioButton;
import net.minecraft.client.gui.layouts.LayoutSettings;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** The screen of all four tables: the item on the left and its enchantments on the right, as a tree when upgrading. */
final class TieredEnchantingScreen extends AbstractContainerScreen<TieredEnchantingMenu> {
    static final MenuScreens.ScreenConstructor<TieredEnchantingMenu, TieredEnchantingScreen> CONSTRUCTOR = TieredEnchantingScreen::new;

    static final String KEY = "gui." + EvenMoreEnchanting.MOD_ID + ".";
    private static final Identifier BACKGROUND =
            Identifier.fromNamespaceAndPath(EvenMoreEnchanting.MOD_ID, "textures/gui/container/enchanting_table.png");
    private static final Identifier SLOT_SPRITE = Identifier.withDefaultNamespace("container/slot");
    private static final WidgetSprites ACTION_SPRITES = new WidgetSprites(
            Identifier.withDefaultNamespace("container/stonecutter/recipe_selected"),
            Identifier.withDefaultNamespace("container/stonecutter/recipe"),
            Identifier.withDefaultNamespace("container/stonecutter/recipe_selected"),
            Identifier.withDefaultNamespace("container/stonecutter/recipe_highlighted"));
    private static final int ACTIONS_Y = 66;
    private static final int ACTION_SPACING = 19;
    /** How long a click on "remove" waits for the second click, in ticks. */
    private static final int CONFIRM_TICKS = 60;
    private static final int LIST_X = 38;
    private static final int LIST_Y = 18;
    private static final int LIST_HEIGHT = 104;
    private static final int ROW_WIDTH = 168;
    private static final int ROW_HEIGHT = 26;
    private static final int SCROLLBAR_WIDTH = 10;
    /** How much further right an enchantment starts than the one it needs. */
    private static final int INDENT = 12;
    /** Deeper branches are not moved further right, so that their names still fit. */
    private static final int MAX_INDENTS = 5;
    private static final int STATUS_Y = 126;
    private static final int LABEL_COLOR = 0xFF404040;

    private final List<Row> rows = new ArrayList<>();
    private final Map<EnchantmentAction, IconRadioButton> actionButtons = new EnumMap<>(EnchantmentAction.class);
    private EnchantmentAction action = EnchantmentAction.UPGRADE;
    private ScrollableLayout list;

    private TieredEnchantingScreen(TieredEnchantingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, TieredEnchantingMenu.WIDTH, TieredEnchantingMenu.HEIGHT);
        this.inventoryLabelX = TieredEnchantingMenu.INVENTORY_X;
        this.inventoryLabelY = TieredEnchantingMenu.INVENTORY_Y - 11;
    }

    @Override
    protected void init() {
        super.init();
        for (EnchantmentAction choice : EnchantmentAction.values()) {
            actionButtons.put(choice, addRenderableWidget(createActionButton(choice)));
        }
        updateActionButtons();
        list = null;
        createRows(nodes());
    }

    private IconRadioButton createActionButton(EnchantmentAction choice) {
        ItemStack icon = new ItemStack(switch (choice) {
            case UPGRADE -> Items.ENCHANTED_BOOK;
            case RECOVER -> Items.EXPERIENCE_BOTTLE;
            case TRANSFER -> Items.HOPPER;
        });
        Component name = Component.translatable(KEY + "action." + choice.id());
        IconRadioButton button = new IconRadioButton(16, 18, name, ACTION_SPRITES, new IconRadioButton.ItemIcon(icon),
                SoundEvents.UI_STONECUTTER_SELECT_RECIPE, pressed -> select(choice), narration -> narration.get(),
                () -> Tooltip.create(name), () -> action == choice);
        button.setPosition(leftPos + TieredEnchantingMenu.ITEM_X, topPos + ACTIONS_Y + choice.ordinal() * ACTION_SPACING);
        return button;
    }

    private void select(EnchantmentAction choice) {
        action = choice;
        createRows(nodes());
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
        rows.forEach(Row::tick);
        List<TreeNode<Offer>> nodes = nodes();
        // Rows are updated in place where possible, which keeps the scroll position and keyboard focus.
        if (nodes.stream().map(node -> node.value().enchantment()).toList().equals(shownEnchantments())) {
            for (int i = 0; i < nodes.size(); i++) {
                rows.get(i).update(nodes.get(i).value());
            }
        } else {
            createRows(nodes);
        }
    }

    /** Upgrades are arranged by what they need. The other actions are about single enchantments, so they get a plain list. */
    private List<TreeNode<Offer>> nodes() {
        UpgradeRules rules = rules();
        return TreeNode.arrange(menu.offers(action), (offer, other) -> action == EnchantmentAction.UPGRADE
                && rules.requirements(menu.item(), offer.enchantment()).stream()
                        .anyMatch(requirement -> requirement.enchantment().equals(other.enchantment())));
    }

    private UpgradeRules rules() {
        return EnchantmentUpgrader.rules(minecraft.player.registryAccess());
    }

    private List<Holder<Enchantment>> shownEnchantments() {
        return rows.stream().map(row -> row.offer.enchantment()).toList();
    }

    private void createRows(List<TreeNode<Offer>> nodes) {
        if (list != null) {
            list.visitWidgets(this::removeWidget);
        }
        rows.clear();
        LinearLayout content = LinearLayout.vertical();
        for (TreeNode<Offer> node : nodes) {
            rows.add(content.addChild(new Row(node), LayoutSettings::alignHorizontallyRight));
        }
        rows.forEach(Row::updateTooltip);
        list = new ScrollableLayout(minecraft, content, LIST_HEIGHT, AbstractScrollArea.defaultSettings(SCROLLBAR_WIDTH), 2,
                ScrollableLayout.ReserveStrategy.RIGHT, null);
        list.setPosition(leftPos + LIST_X, topPos + LIST_Y);
        list.setMinWidth(ROW_WIDTH);
        list.setMinHeight(LIST_HEIGHT);
        list.arrangeElements();
        list.visitWidgets(this::addRenderableWidget);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        graphics.blit(GuiPipeline.TEXTURED, BACKGROUND, leftPos, topPos, 0.0F, 0.0F, imageWidth, imageHeight, 256, 256);
        if (menu.capabilities().allowsTransfer()) {
            graphics.blitSprite(GuiPipeline.TEXTURED, SLOT_SPRITE, leftPos + TieredEnchantingMenu.ITEM_X - 1, topPos + TieredEnchantingMenu.TARGET_Y - 1, 18, 18);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        super.extractLabels(graphics);
        if (rows.isEmpty()) {
            graphics.textWithWordWrap(font, Component.translatable(KEY + (menu.item().isEmpty() ? "insert_item" : "no_enchantments")), LIST_X + 6, LIST_Y + 6, ROW_WIDTH - 12, LABEL_COLOR, false);
        }
        graphics.text(font, Component.translatable(KEY + "experience", PlayerExperience.points(minecraft.player)), TieredEnchantingMenu.ITEM_X, STATUS_Y, LABEL_COLOR, false);
        Bookshelves bookshelves = menu.capabilities().bookshelves();
        if (bookshelves.forMaxLevel() > 0) {
            Component text = Component.translatable(KEY + "bookshelves",
                    Math.min(bookshelves.power(), bookshelves.forMaxLevel()), bookshelves.forMaxLevel());
            graphics.text(font, text, LIST_X + ROW_WIDTH - font.width(text), STATUS_Y, LABEL_COLOR, false);
        }
    }

    /** One enchantment: its next level and price, or why it cannot be bought. */
    private final class Row extends Button {
        private static final int PADDING = 5;
        private static final int BRANCH_COLOR = 0xFF383838;
        private static final int SQUARE_SPACING = 5;
        /** Enchantments with more levels, from other mods, only show the number in the tooltip. */
        private static final int MAX_SQUARES = 10;

        private final TreeNode<Offer> node;
        private Offer offer;
        private List<Component> tooltip = List.of();
        private int level;
        private Component detail;
        private int confirmTicks;

        Row(TreeNode<Offer> node) {
            super(0, 0, ROW_WIDTH - Math.min(node.depth(), MAX_INDENTS) * INDENT, ROW_HEIGHT, Component.empty(),
                    button -> ((Row) button).click(), DEFAULT_NARRATION);
            this.node = node;
            updateOffer(node.value());
        }

        void update(Offer newOffer) {
            updateOffer(newOffer);
            updateTooltip();
        }

        /** Can change while the offer stays the same, for example when a requirement is met but the table is too weak. */
        void updateTooltip() {
            List<Component> newTooltip = EnchantmentTooltip.lines(offer, menu.item(), shownEnchantments(), rules(), detail);
            if (!newTooltip.equals(tooltip)) {
                tooltip = newTooltip;
                // This kind stays inside the window, unlike normal button tooltips.
                setTooltip(Tooltip.createForObject(tooltip, CommonComponents.joinLines(tooltip.subList(1, tooltip.size())),
                        ItemStack.EMPTY, Optional.empty(), null, TooltipDisplay.DEFAULT));
            }
        }

        private void updateOffer(Offer newOffer) {
            level = EnchantmentHelper.getEnchantmentsForCrafting(menu.item()).getLevel(newOffer.enchantment());
            if (newOffer.equals(offer)) {
                return;
            }
            offer = newOffer;
            confirmTicks = 0;
            switch (offer.result()) {
                case Allowed allowed -> {
                    active = true;
                    detail = describe(allowed);
                    setMessage(Enchantment.getFullname(offer.enchantment(), allowed.level()));
                }
                case Refused refused -> {
                    active = false;
                    detail = refused.message();
                    setMessage(level > 0 ? Enchantment.getFullname(offer.enchantment(), level) : offer.enchantment().value().description());
                }
            }
        }

        private Component describe(Allowed allowed) {
            MutableComponent text = Component.translatable(KEY + switch (action) {
                case UPGRADE -> "price";
                case RECOVER -> "recover";
                case TRANSFER -> "transfer";
            }, allowed.points());
            allowed.items().forEach(item -> text.append(" + ").append(item.describe()));
            return text;
        }

        void tick() {
            if (confirmTicks > 0 && --confirmTicks == 0 && offer.result() instanceof Allowed allowed) {
                detail = describe(allowed);
            }
        }

        private void click() {
            // Removing cannot be undone, so it takes two clicks.
            if (action == EnchantmentAction.RECOVER && confirmTicks == 0) {
                confirmTicks = CONFIRM_TICKS;
                detail = Component.translatable(KEY + "confirm");
                return;
            }
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, menu.buttonId(action, offer.enchantment()));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            extractBranches(graphics);
            extractDefaultSprite(graphics);
            Component tier = Component.translatable(KEY + "tier", offer.tier());
            int tierWidth = font.width(tier);
            int textWidth = getWidth() - 2 * PADDING;
            graphics.text(font, shorten(getMessage(), textWidth - tierWidth - PADDING), getX() + PADDING, getY() + 4, active ? 0xFFFFFFFF : 0xFFA0A0A0);
            graphics.text(font, tier, getRight() - PADDING - tierWidth, getY() + 4, 0xFFA0A0A0);
            graphics.text(font, shorten(detail, textWidth - extractLevels(graphics)), getX() + PADDING, getY() + 14, active ? (confirmTicks > 0 ? 0xFFFFD040 : 0xFF80FF20) : 0xFFFF8080);
        }

        /** Draws the lines from this row to the one it needs, in the free space on the left. */
        private void extractBranches(GuiGraphicsExtractor graphics) {
            int middle = getY() + getHeight() / 2;
            int depth = Math.min(node.depth(), MAX_INDENTS);
            for (int i = 0; i < depth; i++) {
                boolean own = i == depth - 1;
                boolean goesOn = node.continues().get(own ? node.depth() - 1 : i);
                int x = getX() - (depth - i) * INDENT + INDENT / 2;
                if (own || goesOn) {
                    graphics.fill(x, getY(), x + 2, goesOn ? getBottom() : middle + 1, BRANCH_COLOR);
                }
                if (own) {
                    graphics.fill(x, middle - 1, getX(), middle + 1, BRANCH_COLOR);
                }
            }
        }

        /** Draws one small square per level, filled for the ones the item has. Returns the width they take. */
        private int extractLevels(GuiGraphicsExtractor graphics) {
            int maxLevel = offer.enchantment().value().getMaxLevel();
            if (maxLevel > MAX_SQUARES) {
                return 0;
            }
            int x = getRight() - PADDING - maxLevel * SQUARE_SPACING + 1;
            for (int i = 0; i < maxLevel; i++) {
                int left = x + i * SQUARE_SPACING;
                graphics.fill(left, getY() + 16, left + 4, getY() + 20, i < level ? 0xFFFFD040 : 0xFF202020);
            }
            return maxLevel * SQUARE_SPACING + 2;
        }

        /** Long texts are cut off here; the tooltip shows them in full. */
        private String shorten(Component text, int width) {
            String full = text.getString();
            return font.width(full) <= width ? full : font.plainSubstrByWidth(full, width - font.width("...")) + "...";
        }
    }
}
