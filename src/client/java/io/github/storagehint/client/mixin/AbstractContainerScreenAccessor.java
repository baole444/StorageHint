package io.github.storagehint.client.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Reads where a container is on the screen and which slot is hovered.
 */
@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
    @Accessor("leftPos")
    int storagehint$left();

    @Accessor("topPos")
    int storagehint$top();

    @Accessor("imageWidth")
    int storagehint$width();

    @Accessor("imageHeight")
    int storagehint$height();

    @Accessor("hoveredSlot")
    @Nullable Slot storagehint$hoveredSlot();
}
