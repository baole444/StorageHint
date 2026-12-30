package io.github.storagehint.client.preview;

import io.github.storagehint.client.config.StorageHintConfig;
import io.github.storagehint.client.storage.PageSnapshot;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Draws the distinct items of a page with their counts, either as a flowing row of icons or as a list with names.
 */
public final class CompactPreview implements Preview {
    private static final int VisibleIconRows = 3;
    private static final int VisibleNameRows = 6;

    private static final Component EmptyText = Component.translatable("storagehint.preview.empty").withStyle(ChatFormatting.GRAY);
    private static final int IconSize = 16;
    private static final int LabelGap = 2;
    private static final int EntryGap = 4;
    private static final int MaxWidth = PageSnapshot.Columns * SlotSize;
    private static final int ScrollbarWidth = 2;
    private static final int TextColour = 0xFFFFFFFF;
    private static final int TrackColour = 0xFF3F3F3F;
    private static final int ThumbColour = 0xFFA0A0A0;

    /**
     * The first row to show, limited to the available rows.
     */
    public final int firstRow;

    private final List<PageSnapshot.Entry> entries;
    private final List<Component> labels;
    private final List<Integer> widths;
    private final CompactLayout layout;
    private final int shownRows;

    /**
     * Creates a preview.
     *
     * @param snapshot  the page contents
     * @param font      the font used for names and counts
     * @param config    the player's settings
     * @param maxHeight the height the preview may take, which limits how many rows show
     * @param firstRow  the first row to show when scrolling
     */
    public CompactPreview(PageSnapshot snapshot, Font font, StorageHintConfig config, int maxHeight, int firstRow) {
        boolean names = config.itemNames();
        this.entries = snapshot.combined;
        this.labels = entries.stream().map(entry -> label(entry, names)).toList();
        this.widths = labels.stream().map(label -> width(font, label)).toList();
        this.layout = CompactLayout.of(widths, EntryGap, names ? 0 : MaxWidth);

        int fitting = Math.max(1, (maxHeight - Margin * 2) / SlotSize);
        int wanted = config.viewAll() ? layout.rows().size() : names ? VisibleNameRows : VisibleIconRows;
        this.shownRows = Math.min(layout.rows().size(), Math.min(wanted, fitting));
        this.firstRow = Math.clamp(firstRow, 0, layout.rows().size() - shownRows);
    }

    @Override
    public int getHeight(Font font) {
        return entries.isEmpty() ? font.lineHeight + 1 : shownRows * SlotSize + Margin * 2;
    }

    @Override
    public int getWidth(Font font) {
        if (entries.isEmpty()) return font.width(EmptyText);

        return isScrollable() ? layout.width() + EntryGap + ScrollbarWidth : layout.width();
    }

    @Override
    public void extractImage(Font font, int x, int y, int width, int height, GuiGraphicsExtractor graphics) {
        if (entries.isEmpty()) {
            graphics.text(font, EmptyText, x, y, TextColour);
            return;
        }

        for (int row = 0; row < shownRows; row++) {
            extractRow(font, layout.rows().get(firstRow + row), x, y + Margin + row * SlotSize, graphics);
        }

        if (isScrollable()) extractScrollbar(x + layout.width() + EntryGap, y + Margin, graphics);
    }

    private void extractRow(Font font, CompactLayout.Row row, int x, int y, GuiGraphicsExtractor graphics) {
        int entryX = x;
        for (int i = row.first(); i < row.end(); i++) {
            ItemStack stack = entries.get(i).stack();
            graphics.item(stack, entryX, y + 1);
            graphics.itemDecorations(font, stack, entryX, y + 1);
            graphics.text(font, labels.get(i), entryX + IconSize + LabelGap, y + (SlotSize - font.lineHeight) / 2 + 1, TextColour);
            entryX += widths.get(i) + EntryGap;
        }
    }

    private void extractScrollbar(int x, int y, GuiGraphicsExtractor graphics) {
        int track = shownRows * SlotSize;
        int top = y + track * firstRow / layout.rows().size();
        int bottom = y + track * (firstRow + shownRows) / layout.rows().size();

        graphics.fill(x, y, x + ScrollbarWidth, y + track, TrackColour);
        graphics.fill(x, top, x + ScrollbarWidth, bottom, ThumbColour);
    }

    /**
     * Tests whether some rows are hidden.
     *
     * @return whether scrolling shows other rows
     */
    public boolean isScrollable() {
        return shownRows < layout.rows().size();
    }

    private static int width(Font font, Component label) {
        int labelWidth = font.width(label);
        return labelWidth == 0 ? IconSize : IconSize + LabelGap + labelWidth;
    }

    private static Component label(PageSnapshot.Entry entry, boolean named) {
        String count = entry.count() == 1 ? "" : "x" + entry.count();
        if (!named) return Component.literal(count);

        MutableComponent label = Component.empty().append(entry.stack().getStyledHoverName());
        return count.isEmpty() ? label : label.append(" " + count);
    }
}
