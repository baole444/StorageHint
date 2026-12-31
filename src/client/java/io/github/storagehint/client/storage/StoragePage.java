package io.github.storagehint.client.storage;

import org.jspecify.annotations.Nullable;

/**
 * One ender chest page, backpack or Rift Storage page.
 * @param kind the kind of page
 * @param number the page number, starting at 1
 */
public record StoragePage(Kind kind, int number) {
    /**
     * The kinds of page and where the storage menu lists them. It does not list Rift Storage.
     */
    public enum Kind {
        EnderChest("ender_chest", 9, 9),
        Backpack("backpack", 18, 27),
        RiftStorage("rift_storage", 2, Kind.NotListed);

        private static final int NotListed = -1;

        public final String id;
        public final int count;
        public final int firstSlot;

        Kind(String id, int count, int firstSlot) {
            this.id = id;
            this.count = count;
            this.firstSlot = firstSlot;
        }
    }

    /**
     * Finds a page by its number.
     * @param kind the kind of page
     * @param number the page number, starting at 1
     * @return the page, or {@code null} if there is no such page
     */
    public static @Nullable StoragePage of(Kind kind, int number) {
        return number < 1 || number > kind.count ? null : new StoragePage(kind, number);
    }

    /**
     * Finds the page listed in a slot of the storage menu.
     * @param slot the slot index in the storage menu
     * @return the page, or {@code null} if the slot does not list one
     */
    public static @Nullable StoragePage atMenuSlot(int slot) {
        for (Kind kind : Kind.values()) {
            if (kind.firstSlot == Kind.NotListed) continue;
            StoragePage page = of(kind, slot - kind.firstSlot + 1);
            if (page != null) return page;
        }
        return null;
    }

    /**
     * Returns where the storage menu lists this page. It must not be a Rift Storage page.
     * @return the slot index in the storage menu
     */
    public int menuSlot() {
        return kind.firstSlot + number - 1;
    }

    /**
     * Returns a name for this page that is safe to use in a file name.
     * @return the name, for example {@code ender_chest_2}
     */
    public String id() {
        return kind.id + "_" + number;
    }
}
