package io.github.storagehint.client.highlight;

import io.github.storagehint.client.highlight.PanelLayout.Area;
import io.github.storagehint.client.highlight.PanelLayout.Hit;
import io.github.storagehint.client.highlight.PanelLayout.Part;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@SuppressWarnings("DataFlowIssue") // A missing result fails the test anyway.
class PanelLayoutTest {
    private static final int ScreenHeight = 270;
    private static final Area Wide = new Area(200, 20, 176, 222);
    private static final Area Narrow = new Area(72, 9, 176, 222);
    private static final Area OneRow = new Area(200, 50, 176, 132);

    @Test
    @DisplayName("Panel stays clear of the container")
    void width() {
        assertEquals(20, PanelLayout.of(Wide, ScreenHeight, false, 3, 0).area().width());
        assertEquals(140, PanelLayout.of(Wide, ScreenHeight, true, 3, 0).area().width());
        assertEquals(68, PanelLayout.of(Narrow, ScreenHeight, true, 3, 0).area().width());
    }

    @Test
    @DisplayName("Panel without enough room stays collapsed or hidden")
    void noRoom() {
        assertFalse(PanelLayout.of(new Area(50, 0, 176, 222), ScreenHeight, true, 3, 0).expanded());
        assertNull(PanelLayout.of(new Area(23, 0, 176, 222), ScreenHeight, false, 3, 0));
    }

    @Test
    @DisplayName("Panel ends above the corner of the screen")
    void corner() {
        assertEquals(Wide.bottom(), PanelLayout.of(Wide, ScreenHeight, true, 3, 0).area().bottom());
        assertEquals(213, PanelLayout.of(Narrow, 240, true, 3, 0).area().bottom());
    }

    @Test
    @DisplayName("Collapsed panel counts what does not fit")
    void hidden() {
        int rows = PanelLayout.of(Wide, ScreenHeight, false, 0, 0).rows();
        PanelLayout full = PanelLayout.of(Wide, ScreenHeight, false, rows, 0);
        assertEquals(rows, full.shown());
        assertEquals(0, full.hidden());

        PanelLayout over = PanelLayout.of(Wide, ScreenHeight, false, rows + 1, 0);
        assertEquals(rows - 1, over.shown());
        assertEquals(2, over.hidden());
        assertEquals(new Hit(Part.Background, -1), over.hit(5, over.row(rows - 1).y() + 5));
    }

    @Test
    @DisplayName("Expanded panel scrolls to the last entry")
    void scrolling() {
        PanelLayout end = PanelLayout.of(Wide, ScreenHeight, true, 64, 1000);

        assertEquals(64, end.firstRow() + end.shown());
        assertEquals(end.rows(), end.shown());
        assertEquals(0, PanelLayout.of(Wide, ScreenHeight, true, 3, 1000).firstRow());
        assertEquals(0, PanelLayout.of(Wide, ScreenHeight, false, 64, 1000).firstRow());
    }

    @Test
    @DisplayName("Parts are found where they are placed")
    void hits() {
        for (Area container : new Area[]{Wide, Narrow, OneRow}) {
            PanelLayout layout = PanelLayout.of(container, ScreenHeight, true, 64, 5);

            assertEquals(new Hit(Part.Toggle, -1), middle(layout, layout.toggle()));
            assertEquals(new Hit(Part.ClearAll, -1), middle(layout, layout.clearAll()));
            assertEquals(new Hit(Part.Settings, -1), middle(layout, layout.settings()));
            assertTrue(layout.clearAll().right() <= layout.settings().x(), "The buttons do not overlap");
            for (int row = 0; row < layout.shown(); row++) {
                assertEquals(new Hit(Part.Entry, 5 + row), middle(layout, layout.name(row)));
                assertEquals(new Hit(Part.Delete, 5 + row), middle(layout, layout.delete(row)));
                assertEquals(new Hit(Part.Color, 5 + row), middle(layout, layout.swatch(row)));
                assertTrue(layout.name(row).width() > 0);
                assertTrue(layout.row(row).bottom() <= layout.clearAll().y(), "Rows end above the button");
            }
        }
    }

    @Test
    @DisplayName("Collapsed panel has its settings below the list")
    void collapsedSettings() {
        for (Area container : new Area[]{Wide, Narrow, OneRow}) {
            for (int count : new int[]{0, 3, 64}) {
                PanelLayout layout = PanelLayout.of(container, ScreenHeight, false, count, 0);
                int rows = layout.shown() + (layout.hidden() > 0 ? 1 : 0);

                assertEquals(new Hit(Part.Settings, -1), middle(layout, layout.settings()));
                assertTrue(layout.row(rows).y() <= layout.settings().y(), "Entries end above the button");
                assertTrue(layout.settings().bottom() <= layout.area().bottom());
            }
        }
    }

    @Test
    @DisplayName("Every point of the panel belongs to it")
    void edges() {
        PanelLayout layout = PanelLayout.of(Wide, ScreenHeight, true, 2, 0);
        Area area = layout.area();

        for (int x = area.x(); x < area.right(); x++) {
            for (int y = area.y(); y < area.bottom(); y++) assertNotNull(layout.hit(x + 0.5, y + 0.5));
        }
        assertNull(layout.hit(area.right(), area.y()));
        assertNull(layout.hit(area.x(), area.bottom()));
        assertNull(layout.hit(-0.5, area.y()));
    }

    @Test
    @DisplayName("Empty list has nothing to clear or delete")
    void empty() {
        PanelLayout layout = PanelLayout.of(Wide, ScreenHeight, true, 0, 0);

        assertEquals(new Hit(Part.Background, -1), middle(layout, layout.clearAll()));
        assertEquals(new Hit(Part.Background, -1), middle(layout, layout.delete(0)));
        assertEquals(new Hit(Part.Settings, -1), middle(layout, layout.settings()));
    }

    private static Hit middle(PanelLayout layout, Area area) {
        return layout.hit(area.x() + area.width() / 2.0, area.y() + area.height() / 2.0);
    }
}
