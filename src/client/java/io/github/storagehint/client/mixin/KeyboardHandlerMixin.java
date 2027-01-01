package io.github.storagehint.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.storagehint.client.StorageHintClient;
import io.github.storagehint.client.highlight.HighlightPanel;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Gives the keyboard to the colour picker while the player types a number there. Otherwise, number keys would swap items
 * in the container. The high priority puts this mixin before other mods that read keys at the same place.
 */
@Mixin(value = KeyboardHandler.class, priority = 2000)
abstract class KeyboardHandlerMixin {
    @WrapOperation(method = "keyPress", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;keyPressed(Lnet/minecraft/client/input/KeyEvent;)Z"))
    private boolean storagehint$press(Screen screen, KeyEvent event, Operation<Boolean> original) {
        HighlightPanel panel = StorageHintClient.panel();
        return panel != null && panel.key(screen, event) || original.call(screen, event);
    }

    @WrapOperation(method = "keyPress", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;keyReleased(Lnet/minecraft/client/input/KeyEvent;)Z"))
    private boolean storagehint$release(Screen screen, KeyEvent event, Operation<Boolean> original) {
        HighlightPanel panel = StorageHintClient.panel();
        return panel != null && panel.isTyping(screen) || original.call(screen, event);
    }

    @WrapOperation(method = "charTyped", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;charTyped(Lnet/minecraft/client/input/CharacterEvent;)Z"))
    private boolean storagehint$type(Screen screen, CharacterEvent event, Operation<Boolean> original) {
        HighlightPanel panel = StorageHintClient.panel();
        return panel != null && panel.type(screen, event) || original.call(screen, event);
    }
}
