package io.github.storagehint.client.storage;

import io.github.storagehint.client.storage.StoragePage.Kind;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class StoragePageTest {
    @Test
    @DisplayName("Storage menu slots map to pages")
    void menuSlots() {
        assertNull(StoragePage.atMenuSlot(0));
        assertNull(StoragePage.atMenuSlot(8));
        assertEquals(new StoragePage(Kind.EnderChest, 1), StoragePage.atMenuSlot(9));
        assertEquals(new StoragePage(Kind.EnderChest, 9), StoragePage.atMenuSlot(17));
        assertNull(StoragePage.atMenuSlot(18));
        assertNull(StoragePage.atMenuSlot(26));
        assertEquals(new StoragePage(Kind.Backpack, 1), StoragePage.atMenuSlot(27));
        assertEquals(new StoragePage(Kind.Backpack, 18), StoragePage.atMenuSlot(44));
        assertNull(StoragePage.atMenuSlot(45));
    }

    @Test
    @DisplayName("Page numbers out of range give no page")
    void numberRange() {
        assertNull(StoragePage.of(Kind.EnderChest, 0));
        assertNull(StoragePage.of(Kind.EnderChest, 10));
        assertNull(StoragePage.of(Kind.Backpack, 19));
        assertNull(StoragePage.of(Kind.RiftStorage, 3));
    }
}
