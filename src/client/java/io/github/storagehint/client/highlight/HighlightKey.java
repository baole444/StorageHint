package io.github.storagehint.client.highlight;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.storagehint.client.StorageHintClient;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;

/**
 * The key that highlights the item under the mouse. The menu still receives the key press.
 */
final class HighlightKey {
    private final KeyMapping key = new KeyMapping("key.storagehint.highlight", InputConstants.KEY_H, StorageHintClient.KeyCategory);

    /**
     * Adds the key to the game's controls. This must happen while the game starts.
     */
    void register() {
        KeyMappingHelper.registerKeyMapping(key, KeyMappingContext.forScreen(ContainerScreen.class));
    }

    /**
     * Returns the name of the key that the player chose.
     */
    Component label() {
        return key.getTranslatedKeyMessage();
    }

    /**
     * Returns how to add an item with the key.
     */
    Component hint() {
        return key.isUnbound() ? Component.translatable("storagehint.highlight.empty.no_key", Component.translatable(key.getName())) : Component.translatable("storagehint.highlight.empty", key.getTranslatedKeyMessage());
    }

    /**
     * Listens for the key in a menu.
     * @param screen the opened menu
     * @param action runs when the key is pressed
     */
    void listen(Screen screen, Runnable action) {
        ScreenKeyboardEvents.afterKeyPress(screen).register((_, event) -> {
            if (KeyMappingHelper.isActiveAndMatches(key, event)) action.run();
        });
        ScreenMouseEvents.afterMouseClick(screen).register((_, event, consumed) -> {
            if (KeyMappingHelper.isActiveAndMatches(key, event)) action.run();
            return consumed;
        });
    }
}
