package io.github.storagehint.client.preview;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RowScrollTest {
    private final RowScroll scroll = new RowScroll();

    @Test
    @DisplayName("Wheel step scrolls one row")
    void fullSteps() {
        scroll.scroll(-1);
        scroll.scroll(-1);
        assertEquals(2, scroll.firstRow);

        scroll.scroll(1);
        assertEquals(1, scroll.firstRow);
    }

    @Test
    @DisplayName("Small movements add up to one row")
    void smallMovements() {
        for (int i = 0; i < 3; i++) scroll.scroll(-0.25);
        assertEquals(0, scroll.firstRow);

        scroll.scroll(-0.25);
        assertEquals(1, scroll.firstRow);
    }

    @Test
    @DisplayName("Scrolling stops at the first row")
    void firstRow() {
        scroll.scroll(3);

        assertEquals(0, scroll.firstRow);
    }

    @Test
    @DisplayName("Hidden preview does not scroll")
    void hidden() {
        scroll.scroll(-1);
        scroll.visible = false;
        for (int i = 0; i < 8; i++) scroll.scroll(-1);
        scroll.visible = true;

        assertEquals(1, scroll.firstRow);
    }

    @Test
    @DisplayName("Reset forgets the row and small movements")
    void reset() {
        scroll.scroll(-1.75);
        scroll.reset();
        assertEquals(0, scroll.firstRow);

        scroll.scroll(-0.25);
        assertEquals(0, scroll.firstRow);
    }
}
