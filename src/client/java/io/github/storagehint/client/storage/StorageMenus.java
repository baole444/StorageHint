package io.github.storagehint.client.storage;

import io.github.storagehint.client.config.StorageHintConfig;
import io.github.storagehint.client.config.TitleTemplate;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.function.BooleanSupplier;

/**
 * Recognises SkyBlock storage menus by their title and reads what they contain.
 */
public final class StorageMenus {
    private final BooleanSupplier onHypixel;

    private TitleTemplate storage;
    private TitleTemplate enderChest;
    private TitleTemplate backpack;

    /**
     * Creates a recogniser.
     *
     * @param config    supplies the menu titles
     * @param onHypixel whether the player is connected to Hypixel
     */
    public StorageMenus(StorageHintConfig config, BooleanSupplier onHypixel) {
        this.onHypixel = onHypixel;
        titles(config);
    }

    /**
     * Changes the menu titles.
     *
     * @param config supplies the menu titles
     */
    public void titles(StorageHintConfig config) {
        storage = new TitleTemplate(config.storageTitle());
        enderChest = new TitleTemplate(config.enderChestTitle());
        backpack = new TitleTemplate(config.backpackTitle());
    }

    /**
     * Returns the text of a component without any formatting codes.
     *
     * @param text the component
     * @return the plain text, without surrounding spaces
     */
    public static String plain(Component text) {
        return ChatFormatting.stripFormatting(text.getString()).strip();
    }

    /**
     * Tests for the menu that lists every page.
     *
     * @param screen the screen
     * @return whether the screen is the storage menu
     */
    public boolean isStorage(Screen screen) {
        return screen instanceof ContainerScreen && onHypixel.getAsBoolean() && storage.matches(plain(screen.getTitle()));
    }

    /**
     * Finds the page that a screen shows.
     *
     * @param screen the screen
     * @return the page, or {@code null} if the screen does not show one
     */
    public @Nullable StoragePage page(Screen screen) {
        if (!(screen instanceof ContainerScreen) || !onHypixel.getAsBoolean()) return null;

        String title = plain(screen.getTitle());
        OptionalInt number = enderChest.page(title);
        if (number.isPresent()) return StoragePage.of(StoragePage.Kind.EnderChest, number.getAsInt());

        number = backpack.page(title);
        return number.isPresent() ? StoragePage.of(StoragePage.Kind.Backpack, number.getAsInt()) : null;
    }

    /**
     * Updates the store from a menu that is closing.
     *
     * @param screen the closing screen
     * @param store  the store to update
     */
    public void capture(Screen screen, SnapshotStore store) {
        if (!(screen instanceof ContainerScreen container)) return;

        Container slots = container.getMenu().getContainer();
        if (!isLoaded(slots)) return;

        if (isStorage(screen)) {
            removeMissingBackpacks(slots, store);
            return;
        }

        StoragePage page = page(screen);
        List<ItemStack> items = pageItems(slots);
        if (page != null && !items.isEmpty()) store.put(page, new PageSnapshot(items));
    }

    /**
     * Tests whether the storage menu marks a page as one the player does not have.
     *
     * @param page  the page
     * @param shown the item the storage menu shows for it
     * @return whether the page is locked or its backpack slot is empty
     */
    public static boolean isMissing(StoragePage page, ItemStack shown) {
        return switch (page.kind()) {
            case EnderChest -> shown.is(Items.STAINED_GLASS_PANE.red());
            case Backpack -> shown.is(Items.STAINED_GLASS_PANE.brown());
        };
    }

    /**
     * The first row of every storage menu holds buttons, so an empty one means the server has not sent the contents yet.
     */
    private static boolean isLoaded(Container slots) {
        for (int slot = 0; slot < Math.min(PageSnapshot.Columns, slots.getContainerSize()); slot++) {
            if (!slots.getItem(slot).isEmpty()) return true;
        }

        return false;
    }

    private static List<ItemStack> pageItems(Container slots) {
        List<ItemStack> items = new ArrayList<>();
        for (int slot = PageSnapshot.Columns; slot < slots.getContainerSize(); slot++) items.add(slots.getItem(slot));

        return items;
    }

    private static void removeMissingBackpacks(Container slots, SnapshotStore store) {
        for (int number = 1; number <= StoragePage.Kind.Backpack.count; number++) {
            StoragePage page = new StoragePage(StoragePage.Kind.Backpack, number);
            if (page.menuSlot() < slots.getContainerSize() && isMissing(page, slots.getItem(page.menuSlot()))) store.remove(page);
        }
    }
}
