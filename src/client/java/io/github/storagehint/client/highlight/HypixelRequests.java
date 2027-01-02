package io.github.storagehint.client.highlight;

import java.util.Locale;

/**
 * Whether the mod may request Hypixel's list of SkyBlock items by itself.
 */
public enum HypixelRequests {
    /**
     * Not yet. The player is asked once.
     */
    Ask,
    /**
     * Once at first, and then after a SkyBlock update.
     */
    On,
    /**
     * Never.
     */
    Off;

    /**
     * The lower-case name, as used in commands and translation keys.
     */
    public final String id = name().toLowerCase(Locale.ROOT);
}
