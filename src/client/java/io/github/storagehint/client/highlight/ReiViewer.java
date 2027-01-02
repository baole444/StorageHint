package io.github.storagehint.client.highlight;

import io.github.storagehint.client.StorageHintClient;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.REIRuntime;
import me.shedaniel.rei.api.client.gui.widgets.TextField;
import me.shedaniel.rei.api.client.overlay.OverlayListWidget;
import me.shedaniel.rei.api.client.overlay.ScreenOverlay;
import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.entry.EntryRegistry;
import me.shedaniel.rei.api.client.registry.screen.ExclusionZones;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.entry.type.VanillaEntryTypes;
import me.shedaniel.rei.api.common.plugins.PluginManager;
import me.shedaniel.rei.api.common.util.EntryStacks;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Picks items from Roughly Enough Items, and adds the SkyBlock items to it. Only that mod uses this class.
 */
public final class ReiViewer implements REIClientPlugin, ItemViewer {
    /**
     * Plugins with a higher priority go later. This one must come after those that list items, or remove them all to list
     * their own.
     */
    private static final double Priority = 100;

    private volatile ViewerItems items = new ViewerItems();

    /**
     * Creates the plugin.
     */
    public ReiViewer() {
        Active.add(this);
    }

    @Override
    public double getPriority() {
        return Priority;
    }

    @Override
    public void registerEntries(EntryRegistry registry) {
        items = new ViewerItems();
        update(registry);
    }

    @Override
    public void registerExclusionZones(ExclusionZones zones) {
        zones.register(ContainerScreen.class, screen -> StorageHintClient.covered(screen).stream().map(area -> new Rectangle(area.getX(), area.getY(), area.getWidth(), area.getHeight())).toList());
    }

    @Override
    public @Nullable ItemStack hovered() {
        REIRuntime runtime = REIRuntime.getInstance();
        ScreenOverlay overlay = runtime.isOverlayVisible() ? runtime.getOverlay().orElse(null) : null;
        if (overlay == null) return null;
        return Stream.concat(Stream.of(overlay.getEntryList()), overlay.getFavoritesList().stream())
                .map(OverlayListWidget::getFocusedStack)
                .flatMap(ReiViewer::item)
                .findFirst()
                .orElse(null);
    }

    @Override
    public boolean isTyping() {
        TextField search = REIRuntime.getInstance().getSearchTextField();
        return search != null && search.isFocused();
    }

    @Override
    public boolean isOutdated() {
        return items.isOutdated();
    }

    @Override
    public boolean reload() {
        if (PluginManager.areAnyReloading()) return false;
        update(EntryRegistry.getInstance());
        REIRuntime.getInstance().getOverlay().ifPresent(ScreenOverlay::queueReloadSearch);
        return true;
    }

    private void update(EntryRegistry registry) {
        ViewerItems.Change change = items.update(registry.getEntryStacks().flatMap(ReiViewer::item).toList());
        Set<Long> removed = change.removed().stream().map(stack -> EntryStacks.hashExact(entry(stack))).collect(Collectors.toSet());
        if (!removed.isEmpty()) registry.removeEntryIf((EntryStack<?> entry) -> removed.contains(EntryStacks.hashExact(entry)));
        registry.addEntries(change.added().stream().map(ReiViewer::entry).toList());
    }

    private static EntryStack<ItemStack> entry(ItemStack stack) {
        return EntryStack.of(VanillaEntryTypes.ITEM, stack);
    }

    private static Stream<ItemStack> item(EntryStack<?> entry) {
        return entry.getValue() instanceof ItemStack stack && !stack.isEmpty() ? Stream.of(stack) : Stream.empty();
    }
}
