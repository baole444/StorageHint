package io.github.storagehint.client.storage;

import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProfileTrackerTest {
    private static final String Prefix = "Profile ID:";
    private static final UUID Id = UUID.fromString("00000000-1111-2222-3333-444444444444");

    private final ProfileTracker tracker = new ProfileTracker();

    @Test
    @DisplayName("Coloured profile message sets the profile")
    void colouredMessage() {
        String plain = StorageMenus.plain(Component.literal("§eProfile ID: ").append("§a" + Id));

        assertTrue(tracker.read(plain, Prefix));
        assertEquals(Id, tracker.profile());
        assertTrue(tracker.read(plain, Prefix), "repeated message still names the profile");
    }

    @Test
    @DisplayName("Other messages leave the profile unknown")
    void otherMessages() {
        assertFalse(tracker.read("Player: Profile ID: " + Id, Prefix));
        assertFalse(tracker.read("Profile ID: ../../elsewhere", Prefix));
        assertNull(tracker.profile());
    }

    @Test
    @DisplayName("Reset forgets the profile")
    void reset() {
        tracker.read("Profile ID: " + Id, Prefix);
        tracker.reset();

        assertNull(tracker.profile());
    }
}
