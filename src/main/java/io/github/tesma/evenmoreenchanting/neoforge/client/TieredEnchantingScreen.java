package io.github.tesma.evenmoreenchanting.neoforge.client;

import io.github.tesma.evenmoreenchanting.EvenMoreEnchanting;
import io.github.tesma.evenmoreenchanting.core.table.Bookshelves;
import io.github.tesma.evenmoreenchanting.core.upgrade.EnchantmentAction;
import io.github.tesma.evenmoreenchanting.core.upgrade.Offer;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Allowed;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Refused;
import io.github.tesma.evenmoreenchanting.core.xp.PlayerExperience;
import io.github.tesma.evenmoreenchanting.neoforge.table.TieredEnchantingMenu;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractScrollArea;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ScrollableLayout;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.components.inventory.IconRadioButton;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** The screen of all four tables: the item on the left and a list of its enchantments on the right. */
final class TieredEnchantingScreen extends AbstractContainerScreen<TieredEnchantingMenu> {
    static final MenuScreens.ScreenConstructor<TieredEnchantingMenu, TieredEnchantingScreen> CONSTRUCTOR = TieredEnchantingScreen::new;

    private static final String KEY = "gui." + EvenMoreEnchanting.MOD_ID + ".";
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
        createRows(menu.offers(action));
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
        createRows(menu.offers(action));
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
        List<Offer> offers = menu.offers(action);
        // Rows are updated in place where possible, which keeps the scroll position and keyboard focus.
        if (offers.stream().map(Offer::enchantment).toList().equals(rows.stream().map(row -> row.offer.enchantment()).toList())) {
            for (int i = 0; i < offers.size(); i++) {
                rows.get(i).update(offers.get(i));
            }
        } else {
            createRows(offers);
        }
    }

    private void createRows(List<Offer> offers) {
        if (list != null) {
            list.visitWidgets(this::removeWidget);
        }
        rows.clear();
        LinearLayout content = LinearLayout.vertical();
        for (Offer offer : offers) {
            rows.add(content.addChild(new Row(offer)));
        }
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

        private Offer offer;
        private Component detail;
        private int confirmTicks;

        Row(Offer offer) {
            super(0, 0, ROW_WIDTH, ROW_HEIGHT, Component.empty(), button -> ((Row) button).click(), DEFAULT_NARRATION);
            update(offer);
        }

        void update(Offer newOffer) {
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
                    setTooltip(allowed.items().isEmpty() ? null : Tooltip.create(detail));
                }
                case Refused refused -> {
                    active = false;
                    detail = refused.message();
                    int level = EnchantmentHelper.getEnchantmentsForCrafting(menu.item()).getLevel(offer.enchantment());
                    setMessage(level > 0 ? Enchantment.getFullname(offer.enchantment(), level) : offer.enchantment().value().description());
                    setTooltip(Tooltip.create(detail));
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
            extractDefaultSprite(graphics);
            Component tier = Component.translatable(KEY + "tier", offer.tier());
            int tierWidth = font.width(tier);
            int textWidth = getWidth() - 2 * PADDING;
            graphics.text(font, shorten(getMessage(), textWidth - tierWidth - PADDING), getX() + PADDING, getY() + 4, active ? 0xFFFFFFFF : 0xFFA0A0A0);
            graphics.text(font, tier, getRight() - PADDING - tierWidth, getY() + 4, 0xFFA0A0A0);
            graphics.text(font, shorten(detail, textWidth), getX() + PADDING, getY() + 14, active ? (confirmTicks > 0 ? 0xFFFFD040 : 0xFF80FF20) : 0xFFFF8080);
        }

        /** Long texts are cut off here; the tooltip shows them in full. */
        private String shorten(Component text, int width) {
            String full = text.getString();
            return font.width(full) <= width ? full : font.plainSubstrByWidth(full, width - font.width("...")) + "...";
        }
    }
}
