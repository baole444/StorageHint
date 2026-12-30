package io.github.storagehint.client.config;

import java.util.Locale;

/**
 * How a storage page preview is drawn.
 */
public enum PreviewStyle {
    /**
     * Every slot, laid out as in the real page.
     */
    Grid,
    /**
     * Item icons in a flowing row, without empty slots.
     */
    Compact;

    /**
     * The lower-case name, as used in commands and translation keys.
     */
    public final String id = name().toLowerCase(Locale.ROOT);
}
