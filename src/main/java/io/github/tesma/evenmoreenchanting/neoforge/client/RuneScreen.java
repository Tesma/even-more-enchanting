package io.github.tesma.evenmoreenchanting.neoforge.client;

import io.github.tesma.evenmoreenchanting.EvenMoreEnchanting;
import io.github.tesma.evenmoreenchanting.core.upgrade.Offer;
import io.github.tesma.evenmoreenchanting.core.xp.PlayerExperience;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import org.jspecify.annotations.Nullable;

/** What the screens of the tables and the altar share: stone frame, rune circle, two tablets, and asking before removing. */
abstract class RuneScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {
    static final String KEY = "gui." + EvenMoreEnchanting.MOD_ID + ".";
    /** Left edge of the column of buttons. */
    protected static final int ACTIONS_X = 12;
    protected static final int ACTION_SPACING = 23;
    protected static final int LEFT_TABLET_X = 8;
    protected static final int RIGHT_TABLET_X = 236;
    private static final int TREE_X = 40;
    private static final int TREE_Y = 18;
    private static final int TREE_WIDTH = 250;
    private static final int TREE_HEIGHT = 120;
    private static final int TABLET_Y = 146;
    private static final int TABLET_WIDTH = 56;
    private static final int TABLET_HEIGHT = 80;
    private static final int BAR_WIDTH = 40;
    /** How long a click on something that cannot be undone waits for the second click, in ticks. */
    private static final int CONFIRM_TICKS = 60;
    private static final int TITLE_COLOR = 0xFFE8D3A0;
    private static final int LABEL_COLOR = 0xFF9A93AD;

    private final Identifier background;
    protected EnchantmentTree tree;
    private @Nullable Holder<Enchantment> confirming;
    private int confirmTicks;

    protected RuneScreen(T menu, Inventory inventory, Component title, int width, int height, String background) {
        super(menu, inventory, title, width, height);
        this.background = id("textures/gui/container/" + background + ".png");
    }

    protected static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(EvenMoreEnchanting.MOD_ID, path);
    }

    /** Colour of the title and the rune circle. */
    protected abstract int accentColor();

    protected abstract void updateTree();

    protected abstract List<Component> describe(Offer offer);

    protected abstract boolean isRuledOut(Offer offer);

    protected abstract void choose(Offer offer);

    @Override
    protected void init() {
        super.init();
        tree = addRenderableWidget(new EnchantmentTree(leftPos + TREE_X, topPos + TREE_Y, TREE_WIDTH, TREE_HEIGHT, this::describe, this::isRuledOut, this::choose));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (confirmTicks > 0 && --confirmTicks == 0) {
            setConfirming(null);
        }
        updateTree();
    }

    /** For what cannot be undone: returns false for the first click, and true if a second one follows soon. */
    protected final boolean isConfirmed(Holder<Enchantment> enchantment) {
        boolean confirmed = isConfirming(enchantment);
        setConfirming(confirmed ? null : enchantment);
        updateTree();
        return confirmed;
    }

    protected final boolean isConfirming(Holder<Enchantment> enchantment) {
        return enchantment.equals(confirming);
    }

    protected final void setConfirming(@Nullable Holder<Enchantment> enchantment) {
        confirming = enchantment;
        confirmTicks = enchantment == null ? 0 : CONFIRM_TICKS;
        tree.mark(enchantment);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        graphics.blit(GuiPipeline.TEXTURED, background, leftPos, topPos, 0.0F, 0.0F, imageWidth, imageHeight, 512, 256);
    }

    /** Replaces the dark labels of normal containers, which could not be read on dark stone. */
    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        graphics.text(font, title, 13, 6, accentColor());
        long points = PlayerExperience.points(minecraft.player);
        extractTablet(graphics, LEFT_TABLET_X, new ItemStack(Items.EXPERIENCE_BOTTLE), Component.translatable(KEY + "experience"),
                shortNumber(points), minecraft.player.experienceProgress, 0xFF8BE04A,
                Component.translatable(KEY + "experience.tooltip", points, minecraft.player.experienceLevel));
    }

    /** A text at the lower edge of the rune circle. */
    protected final void extractHint(GuiGraphicsExtractor graphics, Component text) {
        List<FormattedCharSequence> lines = font.split(text, TREE_WIDTH - 20);
        int y = TREE_Y + TREE_HEIGHT - 4 - lines.size() * font.lineHeight;
        for (FormattedCharSequence line : lines) {
            graphics.text(font, line, TREE_X + (TREE_WIDTH - font.width(line)) / 2, y, TITLE_COLOR);
            y += font.lineHeight;
        }
    }

    /** One of the two carved stones beside the inventory: icon, name, value and a bar. */
    protected final void extractTablet(GuiGraphicsExtractor graphics, int x, ItemStack icon, Component name, String value, float filled, int color, Component tooltip) {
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
