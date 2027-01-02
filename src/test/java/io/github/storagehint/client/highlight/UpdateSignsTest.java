package io.github.storagehint.client.highlight;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class UpdateSignsTest {
    private static final long Day = 24 * 60 * 60 * 1000;
    private static final long Start = 1000 * Day;
    private static final String Prefix = "Update: v";

    private final UpdateSigns signs = new UpdateSigns();

    @Test
    @DisplayName("First request is due without a sign")
    void first() {
        assertTrue(signs.isFirst());
        assertTrue(signs.isRequestDue(Start));

        request(Start);
        assertFalse(signs.isFirst());
        assertFalse(signs.isRequestDue(Start + 100 * Day));
    }

    @Test
    @DisplayName("Only a newer version is a sign of an update")
    void versions() {
        request(Start);
        assertTrue(signs.readVersion("Update: v0.9.1 CLICK", Prefix));
        assertEquals("0.9.1", signs.version());
        assertTrue(signs.isRequestDue(Start + Day));
        request(Start + Day);

        for (String line : new String[]{"Update: v0.9.1", "Update: v0.9", "Update: v0.8.20", "Update: vNext", "Update: v", "Someone: Update: v2.0", ""}) {
            assertFalse(signs.readVersion(line, Prefix), line);
        }
        assertFalse(signs.isRequestDue(Start + 9 * Day));

        assertTrue(signs.readVersion("  Update: v0.10", Prefix));
        assertTrue(signs.isRequestDue(Start + 9 * Day));
    }

    @Test
    @DisplayName("Unknown item is a sign only once")
    void unknownItems() {
        request(Start);
        signs.met("NEW");
        assertTrue(signs.isRequestDue(Start + Day));

        request(Start + Day);
        signs.met("NEW");
        assertFalse(signs.isRequestDue(Start + 9 * Day));
        signs.met("NEWER");
        assertTrue(signs.isRequestDue(Start + 9 * Day));
    }

    @Test
    @DisplayName("Failed request is tried again after a day")
    void failure() {
        signs.tried(Start);
        assertFalse(signs.isRequestDue(Start + Day - 1));
        assertTrue(signs.isRequestDue(Start + Day));
        assertTrue(signs.isRequestDue(Start - Day), "the clock was set back");
    }

    private void request(long time) {
        signs.tried(time);
        signs.loaded(_ -> false);
    }
}
