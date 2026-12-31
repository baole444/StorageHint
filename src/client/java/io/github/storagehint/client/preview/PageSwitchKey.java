package io.github.storagehint.client.preview;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.storagehint.client.StorageHintClient;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * The key that switches between the pages of a preview. It is only active while such a preview is shown, and the menu still
 * receives the key press.
 */
public final class PageSwitchKey {
    private static final KeyMappingContext InMenus = KeyMappingContext.forScreen(ContainerScreen.class);

    private final PreviewTooltip tooltip;
    private final KeyMapping key = new KeyMapping(
            "key.storagehint.switch_page",
            InputConstants.KEY_RIGHT,
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath(StorageHintClient.ModId, "main"))
    );

    /**
     * Active while a preview has another page. It conflicts with the same keys as any other key for menus.
     */
    private final class PreviewContext implements KeyMappingContext {
        @Override
        public boolean isActive(Minecraft client) {
            return InMenus.isActive(client) && tooltip.canSwitchPage();
        }

        @Override
        public boolean conflicts(KeyMappingContext other) {
            return KeyMappingContext.conflicts(InMenus, other);
        }
    }

    /**
     * Creates the key.
     * @param tooltip shows the preview whose page the key switches
     */
    public PageSwitchKey(PreviewTooltip tooltip) {
        this.tooltip = tooltip;
    }

    /**
     * Adds the key to the game's controls. This must happen while the game starts.
     */
    public void register() {
        KeyMappingHelper.registerKeyMapping(key, new PreviewContext());
    }

    /**
     * Listens for the key in a menu.
     * @param screen the opened menu
     */
    public void listen(Screen screen) {
        ScreenKeyboardEvents.afterKeyPress(screen).register((_, event) -> {
            if (KeyMappingHelper.isActiveAndMatches(key, event)) tooltip.switchPage();
        });
        ScreenMouseEvents.afterMouseClick(screen).register((_, event, consumed) -> {
            if (KeyMappingHelper.isActiveAndMatches(key, event)) tooltip.switchPage();
            return consumed;
        });
    }

    /**
     * Returns the name of the key that the player chose.
     * @return the name, or {@code null} if the player removed the key
     */
    public @Nullable Component label() {
        return key.isUnbound() ? null : key.getTranslatedKeyMessage();
    }
}
