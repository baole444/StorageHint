package io.github.storagehint.client.preview;

import java.util.ArrayList;
import java.util.List;

/**
 * Arranges entries of different widths in rows, wrapping when a row is full.
 *
 * @param rows  the rows, from top to bottom
 * @param width the width of the widest row
 */
public record CompactLayout(List<Row> rows, int width) {
    /**
     * A run of entries placed side by side.
     *
     * @param first the index of the first entry
     * @param end   the index after the last entry
     */
    public record Row(int first, int end) {}

    /**
     * Arranges entries.
     *
     * @param widths   the width of each entry
     * @param gap      the space between two entries in a row
     * @param maxWidth the width at which a row wraps; a wider entry gets its own row
     * @return the layout
     */
    public static CompactLayout of(List<Integer> widths, int gap, int maxWidth) {
        List<Row> rows = new ArrayList<>();
        int first = 0;
        int rowWidth = 0;
        int widest = 0;

        for (int i = 0; i < widths.size(); i++) {
            int extended = i == first ? widths.get(i) : rowWidth + gap + widths.get(i);
            if (i > first && extended > maxWidth) {
                rows.add(new Row(first, i));
                first = i;
                extended = widths.get(i);
            }

            rowWidth = extended;
            widest = Math.max(widest, rowWidth);
        }

        if (!widths.isEmpty()) rows.add(new Row(first, widths.size()));
        return new CompactLayout(List.copyOf(rows), widest);
    }
}
