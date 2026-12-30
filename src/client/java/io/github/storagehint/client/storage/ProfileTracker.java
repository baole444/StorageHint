package io.github.storagehint.client.storage;

import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * Learns the active SkyBlock profile from chat, without asking the server for it.
 */
public final class ProfileTracker {
    private @Nullable UUID profile;

    /**
     * Returns the active profile.
     *
     * @return the profile ID, or {@code null} while it is unknown
     */
    public @Nullable UUID profile() {
        return profile;
    }

    /**
     * Forgets the active profile until a message names one again.
     */
    public void reset() {
        profile = null;
    }

    /**
     * Reads a chat message.
     *
     * @param message the message, without formatting codes
     * @param prefix  the text that comes before a profile ID
     * @return whether the message names the active profile, changed or not
     */
    public boolean read(String message, String prefix) {
        if (!message.startsWith(prefix)) return false;

        UUID found = parse(message.substring(prefix.length()).strip());
        if (found == null) return false;

        profile = found;
        return true;
    }

    private static @Nullable UUID parse(String text) {
        try {
            return UUID.fromString(text);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
