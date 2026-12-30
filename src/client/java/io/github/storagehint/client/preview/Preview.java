package io.github.storagehint.client.preview;

import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

/**
 * A drawing of a storage page inside a tooltip.
 */
public sealed interface Preview extends TooltipComponent, ClientTooltipComponent permits GridPreview, CompactPreview {
    int SlotSize = 18;
    int Margin = 2;
}
