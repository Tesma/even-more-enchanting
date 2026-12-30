package io.github.tesma.evenmoreenchanting.neoforge.client;

import io.github.tesma.evenmoreenchanting.EvenMoreEnchanting;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** A square stone button with an item in the middle. Of several such buttons, one is selected. */
final class ActionButton extends Button {
    static final int SIZE = 20;
    private static final int ICON_SIZE = 16;
    private static final WidgetSprites SPRITES = new WidgetSprites(
            sprite("button_selected"), sprite("button"), sprite("button_selected"), sprite("button_highlighted"));

    private final ItemStack icon;
    private final BooleanSupplier selected;

    ActionButton(int x, int y, Component name, ItemStack icon, BooleanSupplier selected, Runnable onPress) {
        super(x, y, SIZE, SIZE, name, button -> onPress.run(), DEFAULT_NARRATION);
        this.icon = icon;
        this.selected = selected;
        setTooltip(Tooltip.create(name));
    }

    private static Identifier sprite(String name) {
        return Identifier.fromNamespaceAndPath(EvenMoreEnchanting.MOD_ID, "enchanting_table/" + name);
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics) {
        graphics.blitSprite(GuiPipeline.TEXTURED, SPRITES.get(selected.getAsBoolean(), isHighlighted()), getX(), getY(), getWidth(), getHeight());
        graphics.item(icon, getX() + (getWidth() - ICON_SIZE) / 2, getY() + (getHeight() - ICON_SIZE) / 2);
    }

    @Override
    protected MutableComponent createNarrationMessage() {
        MutableComponent narration = super.createNarrationMessage();
        return selected.getAsBoolean() ? Component.translatable("narrator.select", narration) : narration;
    }
}
