package io.github.storagehint.client.highlight;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HighlightStyleTest {
    private static final double Tolerance = 1e-9;

    @Test
    @DisplayName("Highlight that is off never shows")
    void off() {
        for (long time = 0; time < 3000; time += 50) assertEquals(0, HighlightStyle.Off.strength(time, 1000));
    }

    @Test
    @DisplayName("Steady highlight never changes")
    void steady() {
        for (long time = 0; time < 3000; time += 50) assertEquals(1, HighlightStyle.Steady.strength(time, 1000));
    }

    @Test
    @DisplayName("Blinking highlight hides for half the interval")
    void blink() {
        for (int interval : new int[]{HighlightStyle.MinInterval, 1000, HighlightStyle.MaxInterval}) {
            assertEquals(1, HighlightStyle.Blink.strength(0, interval));
            assertEquals(1, HighlightStyle.Blink.strength(interval / 2 - 1, interval));
            assertEquals(0, HighlightStyle.Blink.strength(interval / 2, interval));
            assertEquals(0, HighlightStyle.Blink.strength(interval - 1, interval));
            assertEquals(1, HighlightStyle.Blink.strength(interval, interval));
        }
    }

    @Test
    @DisplayName("Pulsing highlight is strongest at half time")
    void pulse() {
        for (int interval : new int[]{HighlightStyle.MinInterval, 1500, HighlightStyle.MaxInterval}) {
            assertEquals(0.25, HighlightStyle.Pulse.strength(0, interval), Tolerance);
            assertEquals(0.625, HighlightStyle.Pulse.strength(interval / 4, interval), 0.01);
            assertEquals(1, HighlightStyle.Pulse.strength(interval / 2, interval), Tolerance);
            assertEquals(0.25, HighlightStyle.Pulse.strength(interval, interval), Tolerance);
        }
    }
}
