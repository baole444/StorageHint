package io.github.storagehint.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.storagehint.client.StorageHintClient;
import io.github.storagehint.client.highlight.HighlightPanel;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Offers the mouse to the highlight panel before the screen and other mods. REI reads the mouse at the same place, and its
 * favourites have a scrollbar below the panel. The high priority puts this mixin first.
 */
@Mixin(value = MouseHandler.class, priority = 2000)
abstract class MouseHandlerMixin {
    @WrapOperation(method = "onButton", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;mouseClicked(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z"))
    private boolean storagehint$click(Screen screen, MouseButtonEvent event, boolean isDoubleClick, Operation<Boolean> original) {
        HighlightPanel panel = StorageHintClient.panel();
        return panel != null && panel.press(screen, event) || original.call(screen, event, isDoubleClick);
    }

    @WrapOperation(method = "onButton", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;mouseReleased(Lnet/minecraft/client/input/MouseButtonEvent;)Z"))
    private boolean storagehint$release(Screen screen, MouseButtonEvent event, Operation<Boolean> original) {
        HighlightPanel panel = StorageHintClient.panel();
        return panel != null && panel.release(screen, event) || original.call(screen, event);
    }

    @WrapOperation(method = "handleAccumulatedMovement", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;mouseDragged(Lnet/minecraft/client/input/MouseButtonEvent;DD)Z"))
    private boolean storagehint$drag(Screen screen, MouseButtonEvent event, double dragX, double dragY, Operation<Boolean> original) {
        HighlightPanel panel = StorageHintClient.panel();
        return panel != null && panel.drag(screen, event) || original.call(screen, event, dragX, dragY);
    }

    @WrapOperation(method = "onScroll", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;mouseScrolled(DDDD)Z"))
    private boolean storagehint$scroll(Screen screen, double x, double y, double horizontal, double vertical, Operation<Boolean> original) {
        HighlightPanel panel = StorageHintClient.panel();
        return panel != null && panel.scroll(screen, x, y, vertical) || original.call(screen, x, y, horizontal, vertical);
    }
}
