package io.github.storagehint.client.highlight;

import com.mojang.blaze3d.platform.TextInputManager;
import io.github.storagehint.client.highlight.PanelLayout.Area;
import io.github.storagehint.client.mixin.TextInputManagerAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.stream.IntStream;

/**
 * The popup that changes the colour of one highlighted item. It exists only while it is open. A choice applies at once.
 * <p>
 * It uses the keyboard only while the player types in one of its number fields.
 */
final class ColorPicker {
    private static final List<Component> Labels = List.of(Component.literal("R"), Component.literal("G"), Component.literal("B"));
    private static final List<Integer> LabelColours = List.of(0xFFFF7777, 0xFF77FF77, 0xFF8899FF);
    private static final int MaxDigits = 3;
    private static final int MaxChannel = 255;
    private static final int HueSections = 6;
    private static final int FieldPadding = 2;

    private static final int BackgroundColour = 0xFF101010;
    private static final int EdgeColour = 0xFF555555;
    private static final int FieldColour = 0xFF000000;
    private static final int Black = 0xFF000000;
    private static final int White = 0xFFFFFFFF;

    /**
     * The ID of the item whose colour is picked.
     */
    final String id;
    final Area area;

    private final PickerLayout layout;
    private final HighlightList list;
    private final Runnable save;
    private final List<EditBox> fields;

    private int rgb;
    private Hsv colour;
    private @Nullable EditBox typing;
    /**
     * The text field that received typed text before, such as a search field of another mod.
     */
    private @Nullable Object previousOwner;
    private @Nullable Dragged dragged;

    private enum Dragged {
        Square,
        Strip
    }

    /**
     * Opens the picker.
     * @param layout where its parts are
     * @param entry the item whose colour is picked
     * @param list the list to change
     * @param save runs when a change should be saved
     */
    ColorPicker(PickerLayout layout, HighlightEntry entry, HighlightList list, Runnable save) {
        this.layout = layout;
        this.list = list;
        this.save = save;
        id = entry.id();
        area = layout.area();
        rgb = entry.colour();
        colour = Hsv.of(rgb, new Hsv(0, 1, 1));
        fields = IntStream.range(0, PickerLayout.Fields).mapToObj(channel -> createField(box(channel), Labels.get(channel))).toList();
        showNumbers();
    }

    /**
     * Ends typing and dragging. This must happen before the picker is discarded.
     */
    void close() {
        leaveField();
        release();
    }

    /**
     * Uses what is under the mouse.
     * @param event the press of the left button inside the picker
     * @return whether a button was pressed, which makes a sound
     */
    boolean press(MouseButtonEvent event) {
        int channel = IntStream.range(0, PickerLayout.Fields).filter(i -> layout.field(i).contains(event.x(), event.y())).findFirst().orElse(-1);
        if (channel >= 0) {
            EditBox field = fields.get(channel);
            if (field == typing) field.onClick(event, false);
            else enterField(field);
            return false;
        }

        leaveField();
        if (layout.square().contains(event.x(), event.y())) dragged = Dragged.Square;
        else if (layout.strip().contains(event.x(), event.y())) dragged = Dragged.Strip;
        drag(event.x(), event.y());

        int swatch = swatchAt(event.x(), event.y());
        if (swatch < 0) return false;
        choose(HighlightColors.Starting.get(swatch));
        save.run();
        return true;
    }

    /**
     * Follows the mouse if it was pressed on the square or the strip.
     */
    void drag(double x, double y) {
        if (dragged == null) return;
        Area square = layout.square();
        Area strip = layout.strip();
        colour = switch (dragged) {
            case Square -> new Hsv(colour.hue(), fraction(x, square.x(), square.width()), 1 - fraction(y, square.y(), square.height()));
            case Strip -> new Hsv(fraction(y, strip.y(), strip.height()), colour.saturation(), colour.brightness());
        };
        apply(colour.rgb());
        showNumbers();
    }

    /**
     * Ends a drag.
     */
    void release() {
        if (dragged == null) return;
        dragged = null;
        save.run();
    }

    /**
     * Returns whether the keyboard is used by a number field.
     */
    boolean isTyping() {
        return typing != null;
    }

    /**
     * Takes a key press while the player types.
     * @return whether the key was used
     */
    boolean key(KeyEvent event) {
        if (typing == null) return false;
        if (event.isEscape() || event.isConfirmation()) {
            leaveField();
            return true;
        }
        if (event.isCycleFocus()) {
            int step = event.hasShiftDown() ? -1 : 1;
            enterField(fields.get(Math.floorMod(fields.indexOf(typing) + step, PickerLayout.Fields)));
            return true;
        }
        typing.keyPressed(event);
        readField(typing);
        return true;
    }

    /**
     * Takes a typed character while the player types. Only digits have an effect.
     * @return whether the character was used
     */
    boolean type(CharacterEvent event) {
        if (typing == null) return false;
        if (event.codepoint() < '0' || event.codepoint() > '9') return true;
        typing.charTyped(event);
        readField(typing);
        return true;
    }

    /**
     * Draws the picker.
     * @param graphics where to draw
     * @param mouseX the horizontal position of the mouse
     * @param mouseY the vertical position of the mouse
     */
    void draw(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.fill(area.x(), area.y(), area.right(), area.bottom(), BackgroundColour);
        outline(graphics, area, EdgeColour);
        drawSquare(graphics);
        drawStrip(graphics);

        int hovered = swatchAt(mouseX, mouseY);
        for (int i = 0; i < HighlightColors.Starting.size(); i++) {
            Area swatch = layout.swatch(i);
            graphics.fill(swatch.x(), swatch.y(), swatch.right(), swatch.bottom(), ARGB.opaque(HighlightColors.Starting.get(i)));
            outline(graphics, swatch, i == hovered ? White : Black);
        }

        Font font = Minecraft.getInstance().font;
        for (int channel = 0; channel < PickerLayout.Fields; channel++) {
            EditBox field = fields.get(channel);
            Area box = box(channel);
            graphics.text(font, Labels.get(channel), layout.field(channel).x(), field.getY(), LabelColours.get(channel));
            graphics.fill(box.x(), box.y(), box.right(), box.bottom(), FieldColour);
            outline(graphics, box, field == typing ? White : EdgeColour);
            field.extractRenderState(graphics, mouseX, mouseY, 0);
        }
    }

    /**
     * Keeps only the digits of a text, and limits their value to what a colour channel can hold.
     */
    static String channelText(String text) {
        String digits = text.replaceAll("[^0-9]", "");
        return digits.length() == MaxDigits && Integer.parseInt(digits) > MaxChannel ? String.valueOf(MaxChannel) : digits;
    }

    private void drawSquare(GuiGraphicsExtractor graphics) {
        Area square = layout.square();
        for (int column = 0; column < square.width(); column++) {
            int top = ARGB.opaque(new Hsv(colour.hue(), (float) column / (square.width() - 1), 1).rgb());
            graphics.fillGradient(square.x() + column, square.y(), square.x() + column + 1, square.bottom(), top, Black);
        }

        int x = square.x() + Math.round(colour.saturation() * (square.width() - 1));
        int y = square.y() + Math.round((1 - colour.brightness()) * (square.height() - 1));
        graphics.outline(x - 2, y - 2, 5, 5, Black);
        graphics.outline(x - 1, y - 1, 3, 3, White);
    }

    private void drawStrip(GuiGraphicsExtractor graphics) {
        Area strip = layout.strip();
        for (int section = 0; section < HueSections; section++) {
            int top = strip.y() + strip.height() * section / HueSections;
            int bottom = strip.y() + strip.height() * (section + 1) / HueSections;
            graphics.fillGradient(strip.x(), top, strip.right(), bottom, pureHue(section), pureHue(section + 1));
        }

        int y = strip.y() + Math.round(colour.hue() * (strip.height() - 1));
        graphics.outline(strip.x() - 1, y - 1, strip.width() + 2, 3, White);
    }

    private static int pureHue(int section) {
        return ARGB.opaque(new Hsv((float) section / HueSections, 1, 1).rgb());
    }

    private void choose(int chosen) {
        colour = Hsv.of(chosen, colour);
        apply(chosen);
        showNumbers();
    }

    private void apply(int chosen) {
        if (chosen == rgb) return;
        rgb = chosen;
        list.recolour(id, chosen);
    }

    private void enterField(EditBox field) {
        leaveField();
        previousOwner = ((TextInputManagerAccessor) Minecraft.getInstance().textInputManager()).storagehint$owner();
        typing = field;
        field.setFocused(true);
        field.moveCursorToEnd(false);
        field.setHighlightPos(0);
    }

    /**
     * Ends typing. A field that was left empty shows its number again. The field used before can be typed in again: it still
     * has the focus, so it would not ask for the text itself.
     */
    private void leaveField() {
        if (typing == null) return;
        typing.setFocused(false);
        typing = null;
        TextInputManager textInput = Minecraft.getInstance().textInputManager();
        if (previousOwner != null) textInput.startTextInput(previousOwner);
        previousOwner = null;
        showNumbers();
    }

    /**
     * Applies the number in a field. An empty field changes nothing yet.
     */
    private void readField(EditBox field) {
        String text = channelText(field.getValue());
        if (!text.equals(field.getValue())) field.setValue(text);
        if (text.isEmpty()) return;

        int shift = shift(fields.indexOf(field));
        int chosen = rgb & ~(0xFF << shift) | Integer.parseInt(text) << shift;
        if (chosen == rgb) return;
        colour = Hsv.of(chosen, colour);
        apply(chosen);
        save.run();
    }

    private void showNumbers() {
        for (int channel = 0; channel < PickerLayout.Fields; channel++) fields.get(channel).setValue(String.valueOf(rgb >> shift(channel) & 0xFF));
    }

    private static int shift(int channel) {
        return 16 - channel * 8;
    }

    private Area box(int channel) {
        Area field = layout.field(channel);
        return new Area(field.x() + PickerLayout.LabelWidth, field.y(), field.width() - PickerLayout.LabelWidth, field.height());
    }

    private static EditBox createField(Area box, Component label) {
        EditBox field = new EditBox(Minecraft.getInstance().font, box.x() + FieldPadding, box.y() + FieldPadding, box.width() - FieldPadding, box.height() - FieldPadding * 2, label);
        field.setBordered(false);
        field.setMaxLength(MaxDigits);
        return field;
    }

    private int swatchAt(double x, double y) {
        return IntStream.range(0, HighlightColors.Starting.size()).filter(i -> layout.swatch(i).contains(x, y)).findFirst().orElse(-1);
    }

    private static float fraction(double position, int start, int size) {
        return (float) Mth.clamp((position - start) / (size - 1), 0, 1);
    }

    private static void outline(GuiGraphicsExtractor graphics, Area place, int colour) {
        graphics.outline(place.x(), place.y(), place.width(), place.height(), colour);
    }
}
