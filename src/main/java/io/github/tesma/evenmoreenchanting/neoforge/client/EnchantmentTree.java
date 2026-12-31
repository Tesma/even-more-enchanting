package io.github.tesma.evenmoreenchanting.neoforge.client;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import io.github.tesma.evenmoreenchanting.EvenMoreEnchanting;
import io.github.tesma.evenmoreenchanting.core.table.TierText;
import io.github.tesma.evenmoreenchanting.core.tree.RuneCircle;
import io.github.tesma.evenmoreenchanting.core.tree.TreeNode;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Allowed;
import io.github.tesma.evenmoreenchanting.core.upgrade.ActionResult.Refused;
import io.github.tesma.evenmoreenchanting.core.upgrade.Offer;
import io.github.tesma.evenmoreenchanting.neoforge.ProgressionData;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.jspecify.annotations.Nullable;

/** The enchantments of an item as a tree around that item. Drag to move it, scroll to zoom, click to choose. */
final class EnchantmentTree extends AbstractWidget {
    private static final Identifier BACKGROUND = texture("textures/gui/container/enchanting_tree.png");
    private static final Identifier CENTER = texture("enchanting_table/center");
    private static final Identifier GLOW = texture("enchanting_table/glow");
    private static final Style RUNES = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.withDefaultNamespace("alt")));
    /** What the runes on the rings spell. */
    private static final String INSCRIPTION = "evenmoreenchanting";

    private static final int TILE = 64;
    private static final int NODE_SIZE = 28;
    private static final int CENTER_SIZE = 52;
    private static final int GLOW_SIZE = 48;
    private static final int MARGIN = 34;
    private static final double MIN_ZOOM = 0.5;
    private static final double MAX_ZOOM = 1.5;
    /** Moving the mouse less than this between pressing and releasing still counts as a click. */
    private static final double CLICK_TOLERANCE = 4;
    private static final int FLASH_MILLIS = 700;
    private static final int GOLD = 0xFFF0C04A;
    private static final int BLUE = 0xFF4FD0F0;
    private static final int GREEN = 0xFF6FDC3C;
    private static final int RED = 0xFFE05050;

    private enum State {
        /** At its maximum level. */
        COMPLETE,
        /** A curse the item has. */
        CURSED("locked"),
        /** Has some levels. */
        OWNED,
        /** Can be bought, or only the payment is missing. */
        AVAILABLE,
        /** Needs something first, such as another enchantment or a better table. */
        LOCKED,
        /** Another enchantment on the item rules it out. */
        RULED_OUT;

        private final Identifier sprite;

        State() {
            sprite = texture("enchanting_table/node_" + name().toLowerCase(Locale.ROOT));
        }

        State(String sprite) {
            this.sprite = texture("enchanting_table/node_" + sprite);
        }
    }

    private final Function<Offer, List<Component>> describe;
    private final Predicate<Offer> isRuledOut;
    private final Consumer<Offer> choose;
    private List<Node> nodes = List.of();
    private RuneCircle circle = new RuneCircle(List.of(), List.of());
    private ItemStack item = ItemStack.EMPTY;
    private int accent = GOLD;
    private double panX;
    private double panY;
    private double zoom = 1;
    private double dragged;
    private @Nullable Node selected;
    private @Nullable Holder<Enchantment> marked;

    EnchantmentTree(int x, int y, int width, int height, Function<Offer, List<Component>> describe,
            Predicate<Offer> isRuledOut, Consumer<Offer> choose) {
        super(x, y, width, height, Component.empty());
        this.describe = describe;
        this.isRuledOut = isRuledOut;
        this.choose = choose;
    }

    private static Identifier texture(String path) {
        return Identifier.fromNamespaceAndPath(EvenMoreEnchanting.MOD_ID, path);
    }

    /** One enchantment. Keeps its place while the offer changes. */
    private static final class Node {
        private final TreeNode<Offer> place;
        private final int x;
        private final int y;
        private final ItemStack icon;
        private Offer offer;
        private State state = State.LOCKED;
        private int level = -1;
        private long flashStart = -FLASH_MILLIS;
        private List<Component> description = List.of();
        private Tooltip tooltip;

        private Node(TreeNode<Offer> place, RuneCircle.Place position) {
            this.place = place;
            this.x = position.x();
            this.y = position.y();
            this.offer = place.value();
            this.icon = ProgressionData.of(offer.enchantment()).icon().map(ItemStack::new).orElse(ItemStack.EMPTY);
        }

        private boolean canBeChosen() {
            return offer.result() instanceof Allowed;
        }
    }

    /** Shows these enchantments. The view only jumps back to the centre if they are different ones than before. */
    void show(List<TreeNode<Offer>> tree, ItemStack newItem, int newAccent) {
        accent = newAccent;
        boolean sameItem = ItemStack.isSameItem(item, newItem);
        item = newItem;
        if (!tree.stream().map(node -> node.value().enchantment()).toList().equals(nodes.stream().map(node -> node.offer.enchantment()).toList())) {
            circle = RuneCircle.arrange(tree);
            List<Node> newNodes = new ArrayList<>();
            for (int i = 0; i < tree.size(); i++) {
                newNodes.add(new Node(tree.get(i), circle.places().get(i)));
            }
            nodes = newNodes;
            selected = null;
            if (!sameItem || nodes.isEmpty()) {
                panX = 0;
                panY = 0;
            }
            zoom = fittingZoom();
            limitPan();
        }
        for (int i = 0; i < nodes.size(); i++) {
            update(nodes.get(i), tree.get(i).value());
        }
        updateSelection();
    }

    /** Marks an enchantment in red, or none if null. */
    void mark(@Nullable Holder<Enchantment> enchantment) {
        marked = enchantment;
    }

    private void update(Node node, Offer offer) {
        node.offer = offer;
        int level = EnchantmentHelper.getEnchantmentsForCrafting(item).getLevel(offer.enchantment());
        if (node.level >= 0 && level > node.level) {
            node.flashStart = Util.getMillis();
        }
        node.level = level;
        if (level > 0 && offer.enchantment().is(EnchantmentTags.CURSE)) {
            node.state = State.CURSED;
        } else if (level > 0) {
            node.state = level >= offer.enchantment().value().getMaxLevel() ? State.COMPLETE : State.OWNED;
        } else if (isRuledOut.test(offer)) {
            node.state = State.RULED_OUT;
        } else {
            node.state = switch (offer.result()) {
                case Allowed allowed -> State.AVAILABLE;
                case Refused refused -> switch (refused.reason()) {
                    // Only the payment is missing.
                    case NOT_ENOUGH_EXPERIENCE, MISSING_ITEMS -> State.AVAILABLE;
                    default -> State.LOCKED;
                };
            };
        }
        List<Component> description = describe.apply(offer);
        if (!description.equals(node.description)) {
            node.description = description;
            node.tooltip = Tooltip.createForObject(description, CommonComponents.joinLines(description.subList(1, description.size())),
                    ItemStack.EMPTY, Optional.empty(), null, TooltipDisplay.DEFAULT);
        }
    }

    /** Shows as much of the tree as possible without making it too small to recognize. */
    private double fittingZoom() {
        double halfWidth = nodes.stream().mapToInt(node -> Math.abs(node.x)).max().orElse(0) + NODE_SIZE / 2.0 + 4;
        double halfHeight = nodes.stream().mapToInt(node -> Math.abs(node.y)).max().orElse(0) + NODE_SIZE / 2.0 + 4;
        return Math.clamp(Math.min(getWidth() / 2.0 / halfWidth, getHeight() / 2.0 / halfHeight), 0.6, 1.0);
    }

    /** Every enchantment can be dragged to the middle, but not further. */
    private void limitPan() {
        double limitX = nodes.stream().mapToInt(node -> Math.abs(node.x)).max().orElse(0) * zoom;
        double limitY = nodes.stream().mapToInt(node -> Math.abs(node.y)).max().orElse(0) * zoom;
        panX = Math.clamp(panX, -limitX, limitX);
        panY = Math.clamp(panY, -limitY, limitY);
    }

    private double centerX() {
        return getX() + getWidth() / 2.0 + panX;
    }

    private double centerY() {
        return getY() + getHeight() / 2.0 + panY;
    }

    private @Nullable Node nodeAt(double mouseX, double mouseY) {
        double x = (mouseX - centerX()) / zoom;
        double y = (mouseY - centerY()) / zoom;
        return nodes.stream().filter(node -> Math.hypot(node.x - x, node.y - y) <= NODE_SIZE / 2.0).findFirst().orElse(null);
    }

    private void select(@Nullable Node node) {
        selected = node;
        updateSelection();
    }

    private void updateSelection() {
        setTooltip(selected == null ? null : selected.tooltip);
        setMessage(selected == null ? Component.empty() : selected.offer.enchantment().value().description());
    }

    // Mouse

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        dragged = 0;
    }

    @Override
    protected void onDrag(MouseButtonEvent event, double dx, double dy) {
        dragged += Math.hypot(dx, dy);
        if (dragged >= CLICK_TOLERANCE) {
            panX += dx;
            panY += dy;
            limitPan();
        }
    }

    @Override
    public void onRelease(MouseButtonEvent event) {
        Node node = nodeAt(event.x(), event.y());
        if (dragged < CLICK_TOLERANCE && node != null && isMouseOver(event.x(), event.y())) {
            choose(node);
        }
    }

    private void choose(Node node) {
        if (node.canBeChosen()) {
            playButtonClickSound(Minecraft.getInstance().getSoundManager());
            choose.accept(node.offer);
        }
    }

    /** Pressing the mouse may only be the start of dragging, so the sound waits for the choice. */
    @Override
    public void playDownSound(SoundManager soundManager) {}

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        double oldZoom = zoom;
        zoom = Math.clamp(zoom * Math.pow(1.15, scrollY), MIN_ZOOM, MAX_ZOOM);
        // What is under the mouse stays there.
        panX += (mouseX - centerX()) * (1 - zoom / oldZoom);
        panY += (mouseY - centerY()) * (1 - zoom / oldZoom);
        limitPan();
        return true;
    }

    // Keyboard: arrows go from one enchantment to the next, Enter chooses it.

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (selected != null && event.isSelection()) {
            choose(selected);
            return true;
        }
        int directionX = event.isRight() ? 1 : event.isLeft() ? -1 : 0;
        int directionY = event.isDown() ? 1 : event.isUp() ? -1 : 0;
        if (directionX == 0 && directionY == 0) {
            return false;
        }
        Node next = neighbour(directionX, directionY);
        if (next == null) {
            return false;
        }
        select(next);
        panX = -next.x * zoom;
        panY = -next.y * zoom;
        return true;
    }

    private @Nullable Node neighbour(int directionX, int directionY) {
        int fromX = selected == null ? 0 : selected.x;
        int fromY = selected == null ? 0 : selected.y;
        Node best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Node node : nodes) {
            int forward = (node.x - fromX) * directionX + (node.y - fromY) * directionY;
            int sideways = Math.abs((node.x - fromX) * directionY) + Math.abs((node.y - fromY) * directionX);
            double distance = forward + 2.0 * sideways;
            if (node != selected && forward > 0 && distance < bestDistance) {
                best = node;
                bestDistance = distance;
            }
        }
        return best;
    }

    // Drawing

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
        if (Minecraft.getInstance().getLastInputType().isMouse()) {
            Node hovered = isHovered() ? nodeAt(graphics.mouseX(), graphics.mouseY()) : null;
            if (hovered != selected) {
                select(hovered);
            }
            if (hovered != null) {
                handleCursor(graphics, hovered);
            }
        }

        graphics.enableScissor(getX(), getY(), getRight(), getBottom());
        extractBackground(graphics);
        graphics.pose().pushMatrix();
        graphics.pose().translate((float) centerX(), (float) centerY());
        graphics.pose().scale((float) zoom);
        extractRings(graphics);
        nodes.forEach(node -> extractLine(graphics, node));
        extractCenter(graphics);
        nodes.forEach(node -> extractNode(graphics, node));
        graphics.pose().popMatrix();
        graphics.fillGradient(getX(), getY(), getRight(), getY() + 10, 0xB0100F15, 0x00100F15);
        graphics.fillGradient(getX(), getBottom() - 10, getRight(), getBottom(), 0x00100F15, 0xB0100F15);
        graphics.disableScissor();
    }

    private void handleCursor(GuiGraphicsExtractor graphics, Node node) {
        graphics.requestCursor(node.canBeChosen()
                ? CursorTypes.POINTING_HAND
                : CursorTypes.NOT_ALLOWED);
    }

    /** The stone moves at half the speed of the tree, which makes it look further away. */
    private void extractBackground(GuiGraphicsExtractor graphics) {
        int offsetX = Math.floorMod((int) (panX / 2), TILE);
        int offsetY = Math.floorMod((int) (panY / 2), TILE);
        for (int x = getX() + offsetX - TILE; x < getRight(); x += TILE) {
            for (int y = getY() + offsetY - TILE; y < getBottom(); y += TILE) {
                graphics.blit(GuiPipeline.TEXTURED, BACKGROUND, x, y, 0, 0, TILE, TILE, TILE, TILE);
            }
        }
    }

    /** The magic circle: thin ovals below the enchantments, and slowly moving runes around the item and outside. */
    private void extractRings(GuiGraphicsExtractor graphics) {
        int faint = ARGB.color(0x38, accent);
        for (RuneCircle.Ring ring : circle.rings()) {
            extractOval(graphics, ring.radiusX(), ring.radiusY(), faint);
        }
        extractRunes(graphics, 38, 38, 12, 1, 0x70);
        if (!circle.rings().isEmpty()) {
            RuneCircle.Ring last = circle.rings().getLast();
            double width = last.radiusX() + MARGIN;
            double height = last.radiusY() + MARGIN;
            extractOval(graphics, width - 9, height - 9, faint);
            extractOval(graphics, width + 9, height + 9, faint);
            extractRunes(graphics, width, height, (int) ((width + height) / 9), -1, 0x90);
        }
    }

    private static void extractOval(GuiGraphicsExtractor graphics, double radiusX, double radiusY, int color) {
        int pieces = 72;
        for (int i = 0; i < pieces; i++) {
            double from = 2 * Math.PI * i / pieces;
            double to = 2 * Math.PI * (i + 1) / pieces;
            extractStroke(graphics, radiusX * Math.cos(from), radiusY * Math.sin(from), radiusX * Math.cos(to), radiusY * Math.sin(to), 0, 0, 1, color);
        }
    }

    private void extractRunes(GuiGraphicsExtractor graphics, double radiusX, double radiusY, int count, int direction, int alpha) {
        var font = Minecraft.getInstance().font;
        double turn = direction * (Util.getMillis() % 240_000) / 240_000.0;
        for (int i = 0; i < count; i++) {
            double angle = 2 * Math.PI * ((double) i / count + turn);
            Component rune = Component.literal(String.valueOf(INSCRIPTION.charAt(i % INSCRIPTION.length()))).withStyle(RUNES);
            graphics.pose().pushMatrix();
            graphics.pose().translate((float) (radiusX * Math.cos(angle)), (float) (radiusY * Math.sin(angle)));
            graphics.pose().rotate((float) Math.atan2(radiusX * Math.sin(angle), radiusY * Math.cos(angle)) + Mth.HALF_PI);
            graphics.text(font, rune, -font.width(rune) / 2, -4, ARGB.color(alpha, accent), false);
            graphics.pose().popMatrix();
        }
    }

    /** Unbroken for enchantments the item has, flowing for ones within reach, broken for the rest. */
    private void extractLine(GuiGraphicsExtractor graphics, Node node) {
        boolean fromCenter = node.place.isRoot();
        Node parent = fromCenter ? null : nodes.get(node.place.parent());
        double fromX = fromCenter ? 0 : parent.x;
        double fromY = fromCenter ? 0 : parent.y;
        double length = Math.hypot(node.x - fromX, node.y - fromY);
        int start = (fromCenter ? CENTER_SIZE : NODE_SIZE) / 2 - 2;
        int end = (int) length - NODE_SIZE / 2 + 2;

        extractStroke(graphics, fromX, fromY, node.x, node.y, start, end, 6, 0xFF0C0B10);
        switch (node.state) {
            case COMPLETE, OWNED -> {
                boolean complete = node.state == State.COMPLETE;
                extractStroke(graphics, fromX, fromY, node.x, node.y, start, end, 4, complete ? 0xFF35701F : 0xFF8A6428);
                extractStroke(graphics, fromX, fromY, node.x, node.y, start, end, 2, complete ? GREEN : GOLD);
            }
            case CURSED -> {
                extractStroke(graphics, fromX, fromY, node.x, node.y, start, end, 4, 0xFF6B1F1F);
                extractStroke(graphics, fromX, fromY, node.x, node.y, start, end, 2, RED);
            }
            case AVAILABLE -> {
                extractStroke(graphics, fromX, fromY, node.x, node.y, start, end, 2, 0xFF23606F);
                int flow = (int) (Util.getMillis() / 60 % 12);
                for (int i = start + flow - 12; i < end; i += 12) {
                    extractStroke(graphics, fromX, fromY, node.x, node.y, Math.max(i, start), Math.min(i + 5, end), 2, BLUE);
                }
            }
            case LOCKED, RULED_OUT -> {
                for (int i = start; i < end; i += 6) {
                    extractStroke(graphics, fromX, fromY, node.x, node.y, i, Math.min(i + 3, end), 2, node.state == State.LOCKED ? 0xFFB03A3A : 0xFF4A4756);
                }
            }
        }
    }

    /** Draws the part from {@code start} to {@code end} of a line; an end of 0 means all of it. */
    private static void extractStroke(GuiGraphicsExtractor graphics, double fromX, double fromY, double toX, double toY, int start, int end, int thickness, int color) {
        int stop = end == 0 ? (int) Math.ceil(Math.hypot(toX - fromX, toY - fromY)) : end;
        if (stop <= start) {
            return;
        }
        graphics.pose().pushMatrix();
        graphics.pose().translate((float) fromX, (float) fromY);
        graphics.pose().rotate((float) Math.atan2(toY - fromY, toX - fromX));
        graphics.pose().translate(0, -thickness / 2.0F);
        graphics.fill(start, 0, stop, thickness, color);
        graphics.pose().popMatrix();
    }

    private void extractCenter(GuiGraphicsExtractor graphics) {
        extractGlow(graphics, 0, 0, CENTER_SIZE + 34, ARGB.color(item.isEmpty() ? 0x30 : 0x70, accent));
        graphics.blitSprite(GuiPipeline.TEXTURED, CENTER, -CENTER_SIZE / 2, -CENTER_SIZE / 2, CENTER_SIZE, CENTER_SIZE);
        if (!item.isEmpty()) {
            graphics.pose().pushMatrix();
            graphics.pose().scale(1.5F);
            graphics.item(item, -8, -8);
            graphics.pose().popMatrix();
        }
    }

    private static void extractGlow(GuiGraphicsExtractor graphics, int x, int y, int size, int color) {
        graphics.blitSprite(GuiPipeline.TEXTURED, GLOW, x - size / 2, y - size / 2, size, size, color);
    }

    private void extractNode(GuiGraphicsExtractor graphics, Node node) {
        boolean isMarked = node.offer.enchantment().equals(marked);
        if (node.canBeChosen() || isMarked) {
            double pulse = 0.5 + 0.5 * Math.sin(Util.getMillis() / 350.0);
            extractGlow(graphics, node.x, node.y, GLOW_SIZE, ARGB.color((int) (0x60 + 0x70 * pulse), isMarked ? RED : TierText.color(node.offer.tier())));
        }
        long flash = Util.getMillis() - node.flashStart;
        if (flash < FLASH_MILLIS) {
            double progress = (double) flash / FLASH_MILLIS;
            extractGlow(graphics, node.x, node.y, GLOW_SIZE + (int) (50 * progress), ARGB.color((int) (255 * (1 - progress)), GOLD));
        }

        int left = node.x - NODE_SIZE / 2;
        int top = node.y - NODE_SIZE / 2;
        graphics.blitSprite(GuiPipeline.TEXTURED, node.state.sprite, left, top, NODE_SIZE, NODE_SIZE);
        if (node.icon.isEmpty()) {
            extractRuneIcon(graphics, node);
        } else {
            graphics.item(node.icon, node.x - 8, node.y - 8);
        }
        if (node.state == State.LOCKED || node.state == State.RULED_OUT) {
            graphics.fill(node.x - 8, node.y - 8, node.x + 8, node.y + 8, node.state == State.LOCKED ? 0x7018171F : 0xC018171F);
        }
        if (node == selected) {
            graphics.fill(node.x - 8, node.y - 8, node.x + 8, node.y + 8, 0x30FFFFFF);
        }
        extractLevels(graphics, node);
    }

    /** Enchantments without a configured icon, such as those of other mods, show their first letter as a rune. */
    private static void extractRuneIcon(GuiGraphicsExtractor graphics, Node node) {
        String path = node.offer.enchantment().unwrapKey().orElseThrow().identifier().getPath();
        Component rune = Component.literal(path.substring(0, 1)).withStyle(RUNES);
        var font = Minecraft.getInstance().font;
        graphics.pose().pushMatrix();
        graphics.pose().translate(node.x, node.y);
        graphics.pose().scale(2);
        graphics.text(font, rune, -font.width(rune) / 2, -4, 0xFFC8B8FF, false);
        graphics.pose().popMatrix();
    }

    /** One small gem per level, filled for the ones the item has. */
    private static void extractLevels(GuiGraphicsExtractor graphics, Node node) {
        int maxLevel = node.offer.enchantment().value().getMaxLevel();
        if (maxLevel > 10) {
            return;
        }
        int left = node.x - (maxLevel * 5 + 1) / 2;
        int top = node.y + NODE_SIZE / 2 - 3;
        graphics.fill(left, top, left + maxLevel * 5 + 1, top + 6, 0xFF0C0B10);
        for (int i = 0; i < maxLevel; i++) {
            int x = left + 1 + i * 5;
            graphics.fill(x, top + 1, x + 4, top + 5, i >= node.level ? 0xFF3A3745 : node.state == State.COMPLETE ? GREEN : node.state == State.CURSED ? RED : GOLD);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, getMessage());
    }
}
