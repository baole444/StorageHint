package io.github.storagehint.client.highlight;

import io.github.storagehint.client.StorageHintClient;
import io.github.storagehint.client.config.ConfigScreen;
import io.github.storagehint.client.config.StorageHintConfig;
import io.github.storagehint.client.mixin.AbstractContainerScreenAccessor;
import io.github.storagehint.client.preview.PreviewColors;
import io.github.storagehint.client.storage.PageSnapshot;
import io.github.storagehint.client.storage.StorageMenus;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Util;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Lets the player choose items, and highlights them in containers while playing SkyBlock.
 */
public final class ItemHighlight {
    /**
     * Comes after other mods that draw at the same point.
     */
    private static final Identifier LastPhase = Identifier.fromNamespaceAndPath(StorageHintClient.ModId, "highlight");

    /**
     * The list beside a container.
     */
    public final HighlightPanel panel;

    private final Path file;
    private final BooleanSupplier isShown;
    private final Supplier<StorageHintConfig> config;
    private final BooleanSupplier isInSkyBlock;
    private final ItemData items;
    private final Function<ContainerScreen, Map<Slot, List<PageSnapshot>>> savedPages;
    private final HighlightList list = new HighlightList();
    private final SavedHighlights saved;
    private final HighlightKey key = new HighlightKey();
    private boolean loaded;

    /**
     * Creates the feature.
     * @param file where the chosen items are saved
     * @param isInSkyBlock tells whether the player is in SkyBlock
     * @param config gives the settings in use
     * @param items the known SkyBlock items
     * @param savedPages finds the saved storage pages that the slots of a menu open
     */
    public ItemHighlight(Path file, BooleanSupplier isInSkyBlock, Supplier<StorageHintConfig> config, ItemData items, Function<ContainerScreen, Map<Slot, List<PageSnapshot>>> savedPages) {
        this.file = file;
        this.isInSkyBlock = isInSkyBlock;
        this.items = items;
        this.savedPages = savedPages;
        this.saved = new SavedHighlights(list, items::list);
        this.config = config;
        this.isShown = () -> config.get().highlightStyle() != HighlightStyle.Off && isInSkyBlock.getAsBoolean();
        this.panel = new HighlightPanel(list, isShown, this::save, key::hint, screen -> Minecraft.getInstance().gui.setScreen(ConfigScreen.highlight(screen)));
    }

    /**
     * Returns whether a mod is installed from which items can be picked.
     * @param isModLoaded tests whether a mod is installed, by its ID
     * @return whether the feature can be used
     */
    public static boolean isSupported(Predicate<String> isModLoaded) {
        return ItemViewer.ModIds.stream().anyMatch(isModLoaded);
    }

    /**
     * Adds the key to the game's controls. This must happen while the game starts.
     */
    public void register() {
        key.register();
    }

    /**
     * Returns the name of the key that highlights an item.
     * @return the name, which says so if the player removed the key
     */
    public Component keyLabel() {
        return key.label();
    }

    /**
     * Loads the chosen items the first time the player joins a world or server, because items cannot be read before.
     * @param listener the new connection
     */
    public void joined(ClientPacketListener listener) {
        if (loaded) return;
        loaded = true;
        try {
            list.load(file, listener.registryAccess());
        } catch (IOException e) {
            StorageHintClient.Log.error("Could not read the highlighted items", e);
        }
    }

    /**
     * Shows the highlights and the list in a container, and listens for the key.
     * @param screen the opened container
     */
    public void watch(ContainerScreen screen) {
        HighlightOverlay overlay = new HighlightOverlay(screen, list, saved);
        Event<ScreenEvents.AfterForeground> foreground = ScreenEvents.afterForeground(screen);
        foreground.addPhaseOrdering(Event.DEFAULT_PHASE, LastPhase);
        foreground.register(LastPhase, (_, graphics, mouseX, mouseY, _) -> {
            if (!list.isEmpty() && isShown.getAsBoolean()) overlay.draw(graphics, (float) config.get().highlightOpacity(Util.getMillis()), config.get().highlightPreviews() ? savedPages.apply(screen) : Map.of());
            panel.draw(graphics, mouseX, mouseY);
        });
        ScreenEvents.remove(screen).register(_ -> readItems(screen));
        panel.watch(screen);
        key.listen(screen, () -> addHovered(screen));
    }

    /**
     * Returns the parts of a screen that the list covers.
     * @param screen the screen
     * @return the covered parts, if any
     */
    public List<Rect2i> covered(Screen screen) {
        return panel.areas(screen).stream().map(area -> new Rect2i(area.x(), area.y(), area.width(), area.height())).toList();
    }

    /**
     * Returns which items to highlight in a storage preview.
     * @return the colours for the current frame
     */
    public PreviewColors previewColors() {
        if (list.isEmpty() || !config.get().highlightPreviews() || !isShown.getAsBoolean()) return PreviewColors.None;
        float opacity = (float) config.get().previewOpacity(Util.getMillis());
        return stack -> {
            HighlightEntry entry = saved.find(stack);
            return entry == null ? 0 : ARGB.color(opacity, entry.color());
        };
    }

    /**
     * The player's own items can have any name, so they say nothing about the menu.
     */
    private void readItems(ContainerScreen screen) {
        if (!isInSkyBlock.getAsBoolean()) return;
        List<Slot> slots = screen.getMenu().slots;
        items.meet(slots.stream().map(Slot::getItem).toList());
        items.readMenu(StorageMenus.plain(screen.getTitle()), slots.stream()
                .filter(slot -> slot.container == screen.getMenu().getContainer())
                .map(slot -> StorageMenus.plain(slot.getItem().getHoverName()))
                .toList());
    }

    private void addHovered(ContainerScreen screen) {
        if (!isShown.getAsBoolean() || isTyping(screen)) return;
        ItemStack picked = ItemViewer.Active.stream().map(ItemViewer::hovered).filter(Objects::nonNull).findFirst().orElse(null);
        Slot slot = ((AbstractContainerScreenAccessor) screen).storagehint$hoveredSlot();
        if (picked == null && slot == null) return;
        ItemStack stack = picked == null ? slot.getItem() : picked;
        String id = items.list().id(stack);
        if (id == null && picked == null) return;
        if (list.add(id == null ? HighlightList.minecraftId(stack) : id, stack)) save();
    }

    private static boolean isTyping(ContainerScreen screen) {
        return screen.getFocused() instanceof EditBox || ItemViewer.Active.stream().anyMatch(ItemViewer::isTyping);
    }

    private void save() {
        ClientPacketListener listener = Minecraft.getInstance().getConnection();
        if (listener == null) return;
        try {
            list.save(file, listener.registryAccess());
        } catch (IOException e) {
            StorageHintClient.Log.error("Could not save the highlighted items", e);
        }
    }
}
