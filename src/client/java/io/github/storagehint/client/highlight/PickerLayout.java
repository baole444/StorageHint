package io.github.storagehint.client.highlight;

import io.github.storagehint.client.highlight.PanelLayout.Area;

/**
 * Where the parts of the colour picker are. It never covers the container, where the keys and the mouse have other uses.
 * @param area the whole picker
 * @param stacked whether the three number fields are below each other, for lack of room
 */
record PickerLayout(Area area, boolean stacked) {
    static final int Fields = 3;
    static final int LabelWidth = 8;

    private static final int FullWidth = 106;
    private static final int Padding = 4;
    private static final int Gap = 4;
    private static final int FieldGap = 2;
    private static final int PanelGap = 2;
    private static final int StripWidth = 10;
    private static final int SquareHeight = 60;
    private static final int StackedSquareHeight = 46;
    private static final int MaxSwatchSize = 12;
    private static final int SwatchGap = 2;
    private static final int FieldHeight = 12;

    /**
     * Places the picker beside the panel, or over the panel if there is no room beside it.
     * @param panel the panel
     * @param row the visible row whose colour is picked
     * @param room the width from the left edge of the screen that can be used
     * @param screenHeight the height of the screen
     */
    static PickerLayout of(PanelLayout panel, int row, int room, int screenHeight) {
        int width = Math.min(room, FullWidth);
        boolean stacked = width < FullWidth;
        int height = new PickerLayout(new Area(0, 0, width, 0), stacked).field(Fields - 1).bottom() + Padding;

        Area place = panel.row(row);
        int beside = panel.area().right() + PanelGap;
        int lowest = Math.max(0, screenHeight - PanelLayout.CornerHeight - height);
        if (beside + width <= room) return new PickerLayout(new Area(beside, Math.min(place.y(), lowest), width, height), stacked);

        // Keep the row in view if possible.
        int y = place.bottom() > lowest && place.y() >= height ? place.y() - height : Math.min(place.bottom(), lowest);
        return new PickerLayout(new Area(room - width, y, width, height), stacked);
    }

    /**
     * Returns where saturation, from left to right, and brightness, from bottom to top, are picked.
     */
    Area square() {
        return new Area(area.x() + Padding, area.y() + Padding, area.width() - Padding * 2 - Gap - StripWidth, stacked ? StackedSquareHeight : SquareHeight);
    }

    /**
     * Returns where the hue is picked, from top to bottom.
     */
    Area strip() {
        Area square = square();
        return new Area(square.right() + Gap, square.y(), StripWidth, square.height());
    }

    /**
     * Returns where a starting colour is.
     */
    Area swatch(int index) {
        int count = HighlightColors.Starting.size();
        int width = area.width() - Padding * 2;
        int size = Math.min(MaxSwatchSize, (width - SwatchGap * (count - 1)) / count);
        return new Area(area.x() + Padding + index * (width - size) / (count - 1), square().bottom() + Gap, size, size);
    }

    /**
     * Returns where the number field of a colour channel is, with its label.
     */
    Area field(int channel) {
        int top = swatch(0).bottom() + Gap;
        int width = area.width() - Padding * 2;
        if (stacked) return new Area(area.x() + Padding, top + channel * (FieldHeight + FieldGap), width, FieldHeight);
        int column = (width - Gap * (Fields - 1)) / Fields;
        return new Area(area.x() + Padding + channel * (column + Gap), top, column, FieldHeight);
    }
}
