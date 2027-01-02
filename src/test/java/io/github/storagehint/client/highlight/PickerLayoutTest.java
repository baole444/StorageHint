package io.github.storagehint.client.highlight;

import io.github.storagehint.client.highlight.PanelLayout.Area;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.*;

class PickerLayoutTest {
    private static final List<Area> Containers = List.of(
            new Area(339, 129, 176, 222),
            new Area(197, 49, 176, 222),
            new Area(125, 9, 176, 222),
            new Area(72, 9, 176, 222),
            new Area(72, 54, 176, 132)
    );
    private static final List<Integer> ScreenHeights = List.of(480, 320, 240, 240, 240);

    @Test
    @DisplayName("Picker never covers the container or corner")
    void place() {
        forEach((picker, container, screenHeight, _, _) -> {
            assertTrue(picker.area().x() >= 0);
            assertTrue(picker.area().y() >= 0);
            assertTrue(picker.area().right() < container.x());
            assertTrue(picker.area().bottom() <= screenHeight - 27);
        });
    }

    @Test
    @DisplayName("Picker is beside the panel if there is room")
    void beside() {
        Area container = Containers.getFirst();
        PanelLayout panel = Objects.requireNonNull(PanelLayout.of(container, 480, true, 9, 0));
        PickerLayout picker = PickerLayout.of(panel, 2, container.x() - 4, 480);

        assertTrue(picker.area().x() >= panel.area().right());
        assertEquals(panel.row(2).y(), picker.area().y());
        assertFalse(picker.stacked());
    }

    @Test
    @DisplayName("Picker parts stay inside and apart")
    void parts() {
        forEach((picker, _, _, _, _) -> {
            List<Area> parts = new ArrayList<>(List.of(picker.square(), picker.strip()));
            for (int i = 0; i < HighlightColors.Starting.size(); i++) parts.add(picker.swatch(i));
            for (int i = 0; i < PickerLayout.Fields; i++) parts.add(picker.field(i));

            for (Area part : parts) {
                assertTrue(part.width() >= 8 && part.height() >= 8, part::toString);
                assertTrue(part.x() > picker.area().x() && part.right() < picker.area().right(), part::toString);
                assertTrue(part.y() > picker.area().y() && part.bottom() < picker.area().bottom(), part::toString);
                assertEquals(1, parts.stream().filter(other -> overlap(part, other)).count(), part::toString);
            }
        });
    }

    private static boolean overlap(Area a, Area b) {
        return a.x() < b.right() && b.x() < a.right() && a.y() < b.bottom() && b.y() < a.bottom();
    }

    private interface Check {
        void run(PickerLayout picker, Area container, int screenHeight, PanelLayout panel, int row);
    }

    private static void forEach(Check check) {
        for (int i = 0; i < Containers.size(); i++) {
            Area container = Containers.get(i);
            int screenHeight = ScreenHeights.get(i);
            PanelLayout panel = Objects.requireNonNull(PanelLayout.of(container, screenHeight, true, 64, 0));
            for (int row = 0; row < panel.shown(); row++) check.run(PickerLayout.of(panel, row, container.x() - 4, screenHeight), container, screenHeight, panel, row);
        }
    }
}
