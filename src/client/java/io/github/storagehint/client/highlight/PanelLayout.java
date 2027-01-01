package io.github.storagehint.client.highlight;

import org.jspecify.annotations.Nullable;

/**
 * Where the parts of the highlight panel are. All positions are on the screen.
 * @param area the whole panel
 * @param expanded whether names and buttons are shown, and not only icons
 * @param count the number of entries in the list
 * @param firstRow the entry in the top row
 */
record PanelLayout(Area area, boolean expanded, int count, int firstRow) {
    static final int RowHeight = 19;
    static final int IconBoxSize = 18;
    static final int CollapsedWidth = IconBoxSize + 2;
    static final int ExpandedWidth = 140;
    static final int ToggleHeight = 14;
    static final int DeleteSize = 14;
    static final int SwatchSize = 10;
    static final int SettingsSize = 14;
    static final int ContainerGap = 4;
    /**
     * The height of the corner at the bottom left of the screen, where JEI and REI always have buttons.
     */
    static final int CornerHeight = 27;

    private static final int MinExpandedWidth = 60;
    private static final int Padding = 2;
    /**
     * The height of the part below the entries.
     */
    private static final int FooterHeight = SettingsSize + Padding * 2;

    /**
     * A part of the screen.
     * @param x the left edge
     * @param y the top edge
     * @param width the width
     * @param height the height
     */
    record Area(int x, int y, int width, int height) {
        int right() {
            return x + width;
        }

        int bottom() {
            return y + height;
        }

        boolean contains(double pointX, double pointY) {
            return pointX >= x && pointX < right() && pointY >= y && pointY < bottom();
        }
    }

    /**
     * Something in the panel that can be pointed at.
     */
    enum Part {
        /**
         * The button that expands or collapses the panel.
         */
        Toggle,
        /**
         * An entry, except its buttons.
         */
        Entry,
        /**
         * The colour of an entry, which opens the colour picker.
         */
        Color,
        Delete,
        ClearAll,
        /**
         * The button that opens the settings.
         */
        Settings,
        /**
         * Any other place in the panel.
         */
        Background
    }

    /**
     * What is at a point of the panel.
     * @param part the kind of part
     * @param index the index of the entry, or -1 if the part does not belong to one
     */
    record Hit(Part part, int index) {}

    /**
     * Places the panel between the left edge of the screen and a container.
     * @param container where the container is
     * @param screenHeight the height of the screen
     * @param expanded whether the player expanded the panel; without enough room for that it stays collapsed
     * @param count the number of entries
     * @param firstRow the entry wanted in the top row, which is limited to what can be scrolled to
     * @return the layout, or {@code null} if there is no room for the panel
     */
    static @Nullable PanelLayout of(Area container, int screenHeight, boolean expanded, int count, int firstRow) {
        int room = container.x - ContainerGap;
        if (room < CollapsedWidth) return null;

        boolean expands = expanded && room >= MinExpandedWidth;
        int height = Math.min(container.bottom(), screenHeight - CornerHeight) - container.y;
        Area area = new Area(0, container.y, expands ? Math.min(room, ExpandedWidth) : CollapsedWidth, height);
        PanelLayout top = new PanelLayout(area, expands, count, 0);
        return new PanelLayout(area, expands, count, Math.clamp(firstRow, 0, top.maxFirstRow()));
    }

    /**
     * Returns the number of rows that fit.
     */
    int rows() {
        return Math.max(0, (area.height - ToggleHeight - FooterHeight) / RowHeight);
    }

    /**
     * Returns the last entry that can be scrolled to the top row. A collapsed panel does not scroll.
     */
    int maxFirstRow() {
        return expanded ? Math.max(0, count - rows()) : 0;
    }

    /**
     * Returns the number of entries that are shown.
     */
    int shown() {
        if (expanded || count <= rows()) return Math.min(rows(), count - firstRow);
        return Math.max(0, rows() - 1);
    }

    /**
     * Returns the number of entries that a collapsed panel has no room for. The row after the last entry tells it.
     */
    int hidden() {
        return expanded ? 0 : count - shown();
    }

    Area toggle() {
        return new Area(area.x, area.y, CollapsedWidth, ToggleHeight);
    }

    /**
     * Returns where a row is.
     * @param row the row, counted from the top one that is visible
     */
    Area row(int row) {
        return new Area(area.x, area.y + ToggleHeight + row * RowHeight, area.width, RowHeight);
    }

    Area delete(int row) {
        Area place = row(row);
        return new Area(place.right() - Padding * 2 - DeleteSize, place.y + (IconBoxSize - DeleteSize) / 2, DeleteSize, DeleteSize);
    }

    Area swatch(int row) {
        return new Area(delete(row).x - Padding - SwatchSize, row(row).y + (IconBoxSize - SwatchSize) / 2, SwatchSize, SwatchSize);
    }

    Area name(int row) {
        int x = area.x + CollapsedWidth + Padding;
        return new Area(x, row(row).y, swatch(row).x - Padding - x, IconBoxSize);
    }

    Area clearAll() {
        int x = area.x + Padding;
        return new Area(x, settings().y, settings().x - Padding - x, SettingsSize);
    }

    /**
     * Returns where the settings button is: below the delete buttons, or in the middle of a collapsed panel.
     */
    Area settings() {
        int x = expanded ? area.right() - Padding * 2 - SettingsSize : area.x + (area.width - SettingsSize) / 2;
        return new Area(x, area.bottom() - Padding - SettingsSize, SettingsSize, SettingsSize);
    }

    /**
     * Finds what is at a point.
     * @return the part, or {@code null} if the point is outside the panel
     */
    @Nullable Hit hit(double x, double y) {
        if (!area.contains(x, y)) return null;
        if (toggle().contains(x, y)) return new Hit(Part.Toggle, -1);
        if (settings().contains(x, y)) return new Hit(Part.Settings, -1);
        if (expanded && count > 0 && clearAll().contains(x, y)) return new Hit(Part.ClearAll, -1);
        int row = Math.floorDiv((int) y - row(0).y, RowHeight);
        if (row < 0 || row >= shown()) return new Hit(Part.Background, -1);
        Part part = Part.Entry;
        if (expanded && delete(row).contains(x, y)) part = Part.Delete;
        else if (expanded && swatch(row).contains(x, y)) part = Part.Color;
        return new Hit(part, firstRow + row);
    }
}
