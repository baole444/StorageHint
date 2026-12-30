package io.github.storagehint.client;

import io.github.storagehint.client.config.TitleTemplate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkyBlockCheckTest {
    private final SkyBlockCheck check = new SkyBlockCheck(new TitleTemplate("SKYBLOCK*"));

    @Test
    @DisplayName("Sidebar decides while Hypixel has not answered")
    void sidebar() {
        assertTrue(check.test("SKYBLOCK CO-OP"));
        assertFalse(check.test("HOUSING"));
        assertFalse(check.test(null), "no sidebar");
    }

    @Test
    @DisplayName("Hypixel's answer overrides the sidebar")
    void reported() {
        check.reported = true;
        assertTrue(check.test("Renamed"));
        assertTrue(check.test(null), "no sidebar");

        check.reported = false;
        assertFalse(check.test("SKYBLOCK"));
    }
}
