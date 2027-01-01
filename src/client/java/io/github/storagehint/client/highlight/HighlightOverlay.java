package io.github.storagehint.client.highlight;

import io.github.storagehint.client.mixin.AbstractContainerScreenAccessor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.util.ARGB;
import net.minecraft.util.Util;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws the highlights over the slots of one container.
 */
final class HighlightOverlay {
    private static final int SlotSize = 16;

    private final AbstractContainerScreen<?> screen;
    private final HighlightList list;
    /**
     * What was found for each slot, so that an item is only looked up again when it changes.
     */
    private final List<Match> matches = new ArrayList<>();
    private int revision;

    private record Match(ItemStack stack, @Nullable HighlightEntry entry) {}

    /**
     * Creates the overlay.
     * @param screen the container
     * @param list the items to highlight
     */
    HighlightOverlay(AbstractContainerScreen<?> screen, HighlightList list) {
        this.screen = screen;
        this.list = list;
    }

    /**
     * Draws the highlights.
     * @param graphics where to draw
     * @param style how to show them
     */
    void draw(GuiGraphicsExtractor graphics, HighlightStyle style) {
        if (list.isEmpty()) return;
        if (revision != list.revision()) matches.clear();
        revision = list.revision();

        float opacity = (float) style.opacity(Util.getMillis());
        AbstractContainerScreenAccessor position = (AbstractContainerScreenAccessor) screen;
        List<Slot> slots = screen.getMenu().slots;
        for (int i = 0; i < slots.size(); i++) {
            Slot slot = slots.get(i);
            HighlightEntry entry = slot.isActive() ? entry(i, slot.getItem()) : null;
            if (entry == null) continue;
            int x = position.storagehint$left() + slot.x;
            int y = position.storagehint$top() + slot.y;
            graphics.fill(x, y, x + SlotSize, y + SlotSize, ARGB.color(opacity, entry.colour()));
        }
    }

    private @Nullable HighlightEntry entry(int index, ItemStack stack) {
        while (matches.size() <= index) matches.add(new Match(ItemStack.EMPTY, null));
        Match known = matches.get(index);
        if (known.stack == stack) return known.entry;

        String id = SkyBlockItems.bundled().id(stack);
        HighlightEntry entry = id == null ? null : list.find(id, stack);
        matches.set(index, new Match(stack, entry));
        return entry;
    }
}
