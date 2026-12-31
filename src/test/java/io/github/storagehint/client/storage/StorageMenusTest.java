package io.github.storagehint.client.storage;

import io.github.storagehint.client.config.StorageHintConfig;
import io.github.storagehint.client.storage.StoragePage.Kind;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class StorageMenusTest {
    private final StorageMenus menus = new StorageMenus(StorageHintConfig.Default, () -> true);

    @Test
    @DisplayName("Menu titles name their page")
    void pageTitles() {
        assertEquals(new StoragePage(Kind.EnderChest, 2), menus.page("Ender Chest (2/9)"));
        assertEquals(new StoragePage(Kind.Backpack, 18), menus.page("Jumbo Backpack (Slot #18)"));
        assertNull(menus.page("Ender Chest"), "vanilla ender chest");
        assertNull(menus.page("Storage"));
        assertNull(menus.page("SkyBlock Menu"));
    }

    @Test
    @DisplayName("Symbols after a menu name are ignored")
    void symbols() {
        assertEquals(new StoragePage(Kind.EnderChest, 2), menus.page("Ender Chest ✦ (2/9)"));
        assertEquals(new StoragePage(Kind.Backpack, 9), menus.page("Small Backpack ✦ (Slot #9)"));
        assertEquals(new StoragePage(Kind.RiftStorage, 1), menus.page("Rift Storage ✦"));
        assertEquals(new StoragePage(Kind.RiftStorage, 2), menus.page("Rift Storage ✦ (2/2)"));
    }

    @Test
    @DisplayName("Rift Storage title may lack a page number")
    void riftStorageTitles() {
        assertEquals(new StoragePage(Kind.RiftStorage, 1), menus.page("Rift Storage"));
        assertEquals(new StoragePage(Kind.RiftStorage, 1), menus.page("Rift Storage (1/2)"));
        assertEquals(new StoragePage(Kind.RiftStorage, 2), menus.page("Rift Storage (2/2)"));
        assertNull(menus.page("Rift Storage (3/3)"), "page out of range");
        assertNull(menus.page("My Rift Storage (1/2)"), "text before the title");
    }
}
