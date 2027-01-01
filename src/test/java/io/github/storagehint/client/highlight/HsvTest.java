package io.github.storagehint.client.highlight;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HsvTest {
    private static final Hsv Fallback = new Hsv(0.3F, 0.7F, 0.9F);

    @Test
    @DisplayName("Colour survives conversion to HSV and back")
    void roundTrip() {
        for (int red = 0; red < 256; red += 15) {
            for (int green = 0; green < 256; green += 15) {
                for (int blue = 0; blue < 256; blue += 15) assertClose(red << 16 | green << 8 | blue);
            }
        }
    }

    @Test
    @DisplayName("Known colours have the right hue")
    void hue() {
        assertEquals(new Hsv(0, 1, 1), Hsv.of(0xFF0000, Fallback));
        assertEquals(1 / 3F, Hsv.of(0x00FF00, Fallback).hue(), 1e-6);
        assertEquals(2 / 3F, Hsv.of(0x0000FF, Fallback).hue(), 1e-6);
        assertEquals(5 / 6F, Hsv.of(0xFF00FF, Fallback).hue(), 1e-6);
    }

    @Test
    @DisplayName("Hue starts and ends with red")
    void ends() {
        assertEquals(0xFF0000, new Hsv(0, 1, 1).rgb());
        assertEquals(0xFF0000, new Hsv(1, 1, 1).rgb());
    }

    @Test
    @DisplayName("Grey and black keep the earlier hue")
    void grey() {
        assertEquals(new Hsv(0.3F, 0, 1), Hsv.of(0xFFFFFF, Fallback));
        assertEquals(new Hsv(0.3F, 0.7F, 0), Hsv.of(0x000000, Fallback));
    }

    private static void assertClose(int colour) {
        int result = Hsv.of(colour, Fallback).rgb();
        for (int shift = 0; shift <= 16; shift += 8) {
            assertEquals(colour >> shift & 0xFF, result >> shift & 0xFF, 1, () -> Integer.toHexString(colour));
        }
    }
}
