package io.github.storagehint.client.config;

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
    Compact
}
