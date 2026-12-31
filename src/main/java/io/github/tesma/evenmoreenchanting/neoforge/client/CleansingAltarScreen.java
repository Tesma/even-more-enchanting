package io.github.tesma.evenmoreenchanting.neoforge.client;

import io.github.tesma.evenmoreenchanting.core.tree.TreeNode;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Allowed;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Reason;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Refused;
import io.github.tesma.evenmoreenchanting.core.upgrade.Offer;
import io.github.tesma.evenmoreenchanting.neoforge.Payment;
import io.github.tesma.evenmoreenchanting.neoforge.ProgressionData;
import io.github.tesma.evenmoreenchanting.neoforge.cleansing.CleansingMenu;
import io.github.tesma.evenmoreenchanting.neoforge.cleansing.CurseCleansing;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/** The Cleansing Altar: the player's cursed items as buttons on the left, the curses of the chosen one on the right. */
final class CleansingAltarScreen extends RuneScreen<CleansingMenu> {
    static final MenuScreens.ScreenConstructor<CleansingMenu, CleansingAltarScreen> CONSTRUCTOR = CleansingAltarScreen::new;

    private static final int BUTTONS_Y = 21;
    /** With more items than this, the last button turns the page instead. */
    private static final int MAX_BUTTONS = 5;
    private static final int ACCENT = 0xFFFFF0C8;
    private static final int CURSE_COLOR = 0xFFE05050;

    private final List<ActionButton> buttons = new ArrayList<>();
    private List<Slot> cursed = List.of();
    private List<ItemStack> shown = List.of();
    private @Nullable Slot selected;
    private int page;

    private CleansingAltarScreen(CleansingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, CleansingMenu.WIDTH, CleansingMenu.HEIGHT, "cleansing_altar");
    }

    @Override
    protected int accentColor() {
        return ACCENT;
    }

    @Override
    protected void init() {
        super.init();
        // Resizing the window removes all buttons, so they are made again.
        cursed = List.of();
        shown = List.of();
        buttons.clear();
        updateTree();
    }

    @Override
    protected void updateTree() {
        updateItems();
        ItemStack item = selected == null ? ItemStack.EMPTY : selected.getItem();
        List<Offer> offers = CurseCleansing.cursesOn(item).stream()
                .map(curse -> new Offer(curse, ProgressionData.of(curse).tier(), CurseCleansing.check(minecraft.player, item, curse)))
                .sorted(Offer.ORDER)
                .toList();
        tree.show(TreeNode.arrange(offers, (offer, other) -> false), item, ACCENT);
    }

    private void updateItems() {
        List<Slot> slots = menu.cursedSlots();
        List<ItemStack> items = slots.stream().map(Slot::getItem).toList();
        if (slots.equals(cursed) && ItemStack.listMatches(items, shown)) {
            return;
        }
        cursed = slots;
        shown = items.stream().map(ItemStack::copy).toList();
        if (!cursed.contains(selected)) {
            select(cursed.isEmpty() ? null : cursed.getFirst());
        }
        createButtons();
    }

    private void createButtons() {
        buttons.forEach(this::removeWidget);
        buttons.clear();
        boolean paged = cursed.size() > MAX_BUTTONS;
        int perPage = paged ? MAX_BUTTONS - 1 : MAX_BUTTONS;
        if (page * perPage >= cursed.size()) {
            page = 0;
        }
        cursed.stream().skip((long) page * perPage).limit(perPage).forEach(slot -> {
            Component name = slot.getItem().getHoverName();
            addButton(CleansingMenu.isWorn(slot) ? Component.translatable(KEY + "cleansing.worn", name) : name, slot.getItem().copy(), slot);
        });
        if (paged) {
            addButton(Component.translatable(KEY + "cleansing.more"), new ItemStack(Items.ARROW), null);
        }
    }

    /** @param slot what the button selects, or null if it turns the page */
    private void addButton(Component name, ItemStack icon, @Nullable Slot slot) {
        int y = topPos + BUTTONS_Y + buttons.size() * ACTION_SPACING;
        buttons.add(addRenderableWidget(new ActionButton(leftPos + ACTIONS_X, y, name, icon, () -> slot != null && slot == selected, () -> {
            if (slot == null) {
                page++;
                createButtons();
            } else {
                select(slot);
                updateTree();
            }
        })));
    }

    private void select(@Nullable Slot slot) {
        selected = slot;
        setConfirming(null);
    }

    @Override
    protected List<Component> describe(Offer offer) {
        TooltipSections tooltip = new TooltipSections();
        tooltip.addName(offer.enchantment());
        if (CurseCleansing.checkIgnoringCost(minecraft.player, selected.getItem(), offer.enchantment()) instanceof Allowed price) {
            tooltip.addCost(price, Payment.budget(minecraft.player));
        }
        if (offer.result() instanceof Refused refused && refused.reason() != Reason.NOT_ENOUGH_EXPERIENCE && refused.reason() != Reason.MISSING_ITEMS) {
            tooltip.addSection(refused.message().copy().withStyle(ChatFormatting.RED));
        }
        if (isConfirming(offer.enchantment())) {
            tooltip.addConfirmation();
        }
        return tooltip.lines();
    }

    @Override
    protected boolean isRuledOut(Offer offer) {
        return false;
    }

    @Override
    protected void choose(Offer offer) {
        if (isConfirmed(offer.enchantment())) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, menu.buttonId(selected, offer.enchantment()));
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        super.extractLabels(graphics);
        if (selected == null) {
            extractHint(graphics, Component.translatable(KEY + "cleansing.nothing"));
        }
        int curses = cursed.stream().mapToInt(slot -> CurseCleansing.cursesOn(slot.getItem()).size()).sum();
        extractTablet(graphics, RIGHT_TABLET_X, new ItemStack(Items.SPIDER_EYE), Component.translatable(KEY + "cleansing.curses"),
                String.valueOf(curses), curses == 0 ? 0 : 1, CURSE_COLOR,
                Component.translatable(KEY + "cleansing.curses.tooltip", cursed.size(), curses));
    }
}
