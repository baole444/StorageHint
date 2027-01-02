package io.github.storagehint.client.preview;

import net.minecraft.world.item.ItemStack;

/**
 * Tells which items of a preview are highlighted.
 */
@FunctionalInterface
public interface PreviewColors {
    /**
     * Highlights nothing.
     */
    PreviewColors None = _ -> 0;

    /**
     * Returns how an item is highlighted now.
     * @param stack the item
     * @return the colour as ARGB, which is fully transparent if the item is not highlighted
     */
    int of(ItemStack stack);
}
