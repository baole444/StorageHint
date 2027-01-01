package io.github.storagehint.client.highlight;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.storagehint.client.highlight.PanelLayout.Area;
import io.github.storagehint.client.highlight.PanelLayout.Hit;
import io.github.storagehint.client.highlight.PanelLayout.Part;
import io.github.storagehint.client.mixin.AbstractContainerScreenAccessor;
import io.github.storagehint.client.preview.RowScroll;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * The list of highlighted items at the left of a container. It stays expanded or collapsed when another container opens.
 * <p>
 * A mouse button pressed on the panel is used by the panel until it is released, and so is the wheel. The game does not see
 * them: it would drop a held item, because the panel is outside the container. The same goes for the colour picker, which
 * opens from an entry.
 */
public final class HighlightPanel {
    private static final Identifier DeleteSprite = Identifier.withDefaultNamespace("widget/cross_button");
    private static final Identifier HoveredDeleteSprite = Identifier.withDefaultNamespace("widget/cross_button_highlighted");
    private static final Component ExpandText = Component.literal(">");
    private static final Component CollapseText = Component.literal("<");
    private static final Component ClearAllText = Component.translatable("storagehint.highlight.clear_all");
    private static final String Ellipsis = "...";

    /**
     * Dark enough to hide the scrollbar that REI draws below the panel.
     */
    private static final int BackgroundColour = 0xD0000000;
    private static final int HoverColour = 0x40FFFFFF;
    private static final int ButtonColour = 0x30FFFFFF;
    private static final int TextColour = 0xFFFFFFFF;
    private static final int QuietTextColour = 0xFFAAAAAA;
    private static final int FullColour = 0xFFFF5555;
    private static final int SwatchEdgeColour = 0xFF000000;
    private static final int TrackColour = 0x40FFFFFF;
    private static final int ThumbColour = 0xFFAAAAAA;
    private static final int ScrollbarWidth = 2;

    private final HighlightList list;
    private final BooleanSupplier isInSkyBlock;
    private final Runnable save;
    private final Supplier<Component> emptyText;
    private final RowScroll scroll = new RowScroll();
    private final Set<Integer> pressed = new HashSet<>();

    private @Nullable ContainerScreen screen;
    private boolean expanded;
    private @Nullable ColorPicker picker;

    /**
     * Creates the panel.
     * @param list the items to show
     * @param isInSkyBlock tells whether the panel is shown
     * @param save runs after the player changed the list
     * @param emptyText tells how to add an item
     */
    HighlightPanel(HighlightList list, BooleanSupplier isInSkyBlock, Runnable save, Supplier<Component> emptyText) {
        this.list = list;
        this.isInSkyBlock = isInSkyBlock;
        this.save = save;
        this.emptyText = emptyText;
    }

    /**
     * Moves the panel to a newly opened container.
     * @param opened the container
     */
    void watch(ContainerScreen opened) {
        closePicker();
        screen = opened;
        pressed.clear();
        scroll.reset();
        ScreenEvents.remove(opened).register(closed -> {
            if (screen != closed) return;
            closePicker();
            screen = null;
        });
    }

    /**
     * Takes a mouse button press on the panel. The left button uses what is there. A press outside the colour picker closes
     * the picker.
     * @param shown the open screen
     * @param event the press
     * @return whether it was on the panel
     */
    public boolean press(Screen shown, MouseButtonEvent event) {
        PanelLayout layout = shown == screen ? layout() : null;
        if (layout == null) return false;

        boolean isLeft = event.button() == InputConstants.MOUSE_BUTTON_LEFT;
        if (picker != null && picker.area.contains(event.x(), event.y())) {
            pressed.add(event.button());
            if (isLeft && picker.press(event)) playClick();
            return true;
        }

        String picked = picker == null ? null : picker.id;
        closePicker();
        Hit hit = layout.hit(event.x(), event.y());
        if (hit == null) return false;
        pressed.add(event.button());
        if (isLeft) use(layout, hit, picked);
        return true;
    }

    /**
     * Takes the release of a mouse button that was pressed on the panel.
     * @param shown the open screen
     * @param event the release
     * @return whether the button was pressed on the panel
     */
    public boolean release(Screen shown, MouseButtonEvent event) {
        if (shown != screen || !pressed.remove(event.button())) return false;
        if (picker != null && event.button() == InputConstants.MOUSE_BUTTON_LEFT) picker.release();
        return true;
    }

    /**
     * Takes a drag that started on the panel.
     * @param shown the open screen
     * @param event the drag
     * @return whether it started on the panel
     */
    public boolean drag(Screen shown, MouseButtonEvent event) {
        if (shown != screen || !pressed.contains(event.button())) return false;
        if (picker != null && event.button() == InputConstants.MOUSE_BUTTON_LEFT) picker.drag(event.x(), event.y());
        return true;
    }

    /**
     * Scrolls the list if the mouse is on the panel.
     * @param shown the open screen
     * @param x the horizontal position of the mouse
     * @param y the vertical position of the mouse
     * @param amount the wheel movement; positive scrolls up
     * @return whether the mouse is on the panel
     */
    public boolean scroll(Screen shown, double x, double y, double amount) {
        PanelLayout layout = shown == screen ? layout() : null;
        if (layout == null) return false;
        if (picker != null && picker.area.contains(x, y)) return true;
        if (!layout.area().contains(x, y)) return false;
        scroll.scroll(amount);
        return true;
    }

    /**
     * Takes a key press while the player types in the colour picker.
     * @param shown the open screen
     * @param event the key press
     * @return whether the key was used
     */
    public boolean key(Screen shown, KeyEvent event) {
        return isTyping(shown) && picker.key(event);
    }

    /**
     * Takes a typed character while the player types in the colour picker.
     * @param shown the open screen
     * @param event the character
     * @return whether the character was used
     */
    public boolean type(Screen shown, CharacterEvent event) {
        return isTyping(shown) && picker.type(event);
    }

    /**
     * Returns whether the player types in the colour picker.
     * @param shown the open screen
     * @return whether the keyboard is used here
     */
    public boolean isTyping(Screen shown) {
        return shown == screen && picker != null && picker.isTyping();
    }

    /**
     * Returns the parts of a screen that the panel and the colour picker cover.
     * @param shown the screen
     * @return the covered parts, which are none if the panel is not there
     */
    List<Area> areas(Screen shown) {
        PanelLayout layout = shown == screen ? layout() : null;
        if (layout == null) return List.of();
        return picker == null ? List.of(layout.area()) : List.of(layout.area(), picker.area);
    }

    /**
     * Draws the panel.
     * @param graphics where to draw
     * @param mouseX the horizontal position of the mouse
     * @param mouseY the vertical position of the mouse
     */
    void draw(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        PanelLayout layout = layout();
        if (layout == null) {
            closePicker();
            return;
        }

        Font font = Minecraft.getInstance().font;
        List<HighlightEntry> entries = list.entries();
        Hit hit = picker != null && picker.area.contains(mouseX, mouseY) ? null : layout.hit(mouseX, mouseY);
        fill(graphics, layout.area(), BackgroundColour);
        drawHeader(graphics, font, layout, hit);
        for (int row = 0; row < layout.shown(); row++) {
            int index = layout.firstRow() + row;
            if (layout.expanded()) drawRow(graphics, font, layout, row, entries.get(index), hit != null && hit.index() == index ? hit.part() : null);
            else drawIcon(graphics, layout.row(row), entries.get(index));
        }

        if (layout.expanded()) drawFooter(graphics, font, layout, hit);
        else if (layout.hidden() > 0) drawCentred(graphics, font, Component.literal("+" + layout.hidden()), layout.row(layout.shown()), QuietTextColour);
        if (hit != null && hit.part() == Part.Entry) drawName(graphics, font, layout, entries.get(hit.index()), mouseX, mouseY);
        if (picker == null) return;

        // Keeps the icons of the panel below the picker.
        graphics.nextStratum();
        picker.draw(graphics, mouseX, mouseY);
    }

    private @Nullable PanelLayout layout() {
        if (screen == null || !isInSkyBlock.getAsBoolean()) return null;
        PanelLayout layout = PanelLayout.of(container(screen), screen.height, expanded, list.size(), scroll.firstRow);
        if (layout != null) scroll.firstRow = layout.firstRow();
        return layout;
    }

    private static Area container(ContainerScreen screen) {
        AbstractContainerScreenAccessor position = (AbstractContainerScreenAccessor) screen;
        return new Area(position.storagehint$left(), position.storagehint$top(), position.storagehint$width(), position.storagehint$height());
    }

    /**
     * Uses a part of the panel.
     * @param picked the item whose colour picker this press closed, if any; its colour does not open it again
     */
    private void use(PanelLayout layout, Hit hit, @Nullable String picked) {
        switch (hit.part()) {
            case Toggle -> {
                expanded = !expanded;
                scroll.reset();
            }
            case Delete -> {
                list.remove(list.entries().get(hit.index()).id());
                save.run();
            }
            case ClearAll -> {
                list.clear();
                save.run();
            }
            case Colour -> {
                HighlightEntry entry = list.entries().get(hit.index());
                if (!entry.id().equals(picked)) openPicker(layout, hit.index() - layout.firstRow(), entry);
            }
            case Entry, Background -> {
                return;
            }
        }
        playClick();
    }

    private void openPicker(PanelLayout layout, int row, HighlightEntry entry) {
        if (screen == null) return;
        int room = container(screen).x() - PanelLayout.ContainerGap;
        picker = new ColorPicker(PickerLayout.of(layout, row, room, screen.height), entry, list, save);
    }

    private void closePicker() {
        if (picker != null) picker.close();
        picker = null;
    }

    private static void playClick() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
    }

    private void drawHeader(GuiGraphicsExtractor graphics, Font font, PanelLayout layout, @Nullable Hit hit) {
        // A collapsed panel only shows its button while the mouse is on it.
        if (layout.expanded() || hit != null) {
            boolean hovered = hit != null && hit.part() == Part.Toggle;
            fill(graphics, layout.toggle(), hovered ? HoverColour : ButtonColour);
            drawCentred(graphics, font, layout.expanded() ? CollapseText : ExpandText, layout.toggle(), TextColour);
        }
        if (!layout.expanded()) return;

        Component counter = Component.literal(list.size() + "/" + HighlightList.MaxEntries);
        int x = layout.area().right() - font.width(counter) - 4;
        graphics.text(font, counter, x, textY(font, layout.toggle()), list.isFull() ? FullColour : QuietTextColour);
    }

    private void drawRow(GuiGraphicsExtractor graphics, Font font, PanelLayout layout, int row, HighlightEntry entry, @Nullable Part hovered) {
        Area place = layout.row(row);
        boolean isPicked = picker != null && picker.id.equals(entry.id());
        if (hovered != null || isPicked) graphics.fill(place.x(), place.y(), place.right(), place.y() + PanelLayout.IconBoxSize, HoverColour);
        graphics.fakeItem(entry.icon(), place.x() + 2, place.y() + 1);

        Area name = layout.name(row);
        boolean fits = font.width(entry.name()) <= name.width();
        FormattedText text = fits ? entry.name() : FormattedText.composite(font.substrByWidth(entry.name(), Math.max(0, name.width() - font.width(Ellipsis))), FormattedText.of(Ellipsis));
        graphics.text(font, Language.getInstance().getVisualOrder(text), name.x(), textY(font, name), TextColour);

        Area swatch = layout.swatch(row);
        fill(graphics, swatch, ARGB.opaque(entry.colour()));
        graphics.outline(swatch.x(), swatch.y(), swatch.width(), swatch.height(), hovered == Part.Colour || isPicked ? TextColour : SwatchEdgeColour);
        Area delete = layout.delete(row);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, hovered == Part.Delete ? HoveredDeleteSprite : DeleteSprite, delete.x(), delete.y(), delete.width(), delete.height());
    }

    private static void drawIcon(GuiGraphicsExtractor graphics, Area place, HighlightEntry entry) {
        graphics.fakeItem(entry.icon(), place.x() + 2, place.y() + 1);
        graphics.outline(place.x() + 1, place.y(), PanelLayout.IconBoxSize, PanelLayout.IconBoxSize, ARGB.opaque(entry.colour()));
    }

    private void drawFooter(GuiGraphicsExtractor graphics, Font font, PanelLayout layout, @Nullable Hit hit) {
        if (list.isEmpty()) {
            Area place = layout.row(0);
            graphics.textWithWordWrap(font, emptyText.get(), place.x() + 4, place.y() + 2, place.width() - 8, QuietTextColour);
            return;
        }

        fill(graphics, layout.clearAll(), hit != null && hit.part() == Part.ClearAll ? HoverColour : ButtonColour);
        drawCentred(graphics, font, ClearAllText, layout.clearAll(), TextColour);
        if (layout.maxFirstRow() == 0) return;

        int x = layout.area().right() - ScrollbarWidth;
        int top = layout.row(0).y();
        int track = layout.rows() * PanelLayout.RowHeight;
        int thumb = top + track * layout.firstRow() / layout.count();
        graphics.fill(x, top, x + ScrollbarWidth, top + track, TrackColour);
        graphics.fill(x, thumb, x + ScrollbarWidth, thumb + track * layout.rows() / layout.count(), ThumbColour);
    }

    /**
     * Shows the name of a hovered entry, unless the panel already shows all of it.
     */
    private static void drawName(GuiGraphicsExtractor graphics, Font font, PanelLayout layout, HighlightEntry entry, int mouseX, int mouseY) {
        if (layout.expanded() && font.width(entry.name()) <= layout.name(0).width()) return;
        graphics.setTooltipForNextFrame(font, entry.name(), mouseX, mouseY);
    }

    private static void drawCentred(GuiGraphicsExtractor graphics, Font font, Component text, Area place, int colour) {
        graphics.text(font, text, place.x() + (place.width() - font.width(text)) / 2 + 1, textY(font, place), colour);
    }

    private static int textY(Font font, Area place) {
        return place.y() + (place.height() - font.lineHeight) / 2 + 1;
    }

    private static void fill(GuiGraphicsExtractor graphics, Area area, int colour) {
        graphics.fill(area.x(), area.y(), area.right(), area.bottom(), colour);
    }
}
