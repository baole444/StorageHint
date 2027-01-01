package io.github.storagehint.client.highlight;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HighlightStyleTest {
    private static final double Tolerance = 1e-9;

    @Test
    @DisplayName("Steady highlight never changes")
    void steady() {
        for (long time = 0; time < 3000; time += 50) assertEquals(0.5, HighlightStyle.Steady.opacity(time));
    }

    @Test
    @DisplayName("Blinking highlight turns off and on again")
    void blink() {
        assertEquals(0.5, HighlightStyle.Blink.opacity(0));
        assertEquals(0.5, HighlightStyle.Blink.opacity(499));
        assertEquals(0, HighlightStyle.Blink.opacity(500));
        assertEquals(0, HighlightStyle.Blink.opacity(999));
        assertEquals(0.5, HighlightStyle.Blink.opacity(1000));
    }

    @Test
    @DisplayName("Pulsing highlight fades between its limits")
    void pulse() {
        assertEquals(0.15, HighlightStyle.Pulse.opacity(0), Tolerance);
        assertEquals(0.4, HighlightStyle.Pulse.opacity(375), Tolerance);
        assertEquals(0.65, HighlightStyle.Pulse.opacity(750), Tolerance);
        assertEquals(0.15, HighlightStyle.Pulse.opacity(1500), Tolerance);
    }
}
