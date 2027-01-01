package io.github.storagehint.client.preview;

import io.github.storagehint.client.storage.StoragePage;
import io.github.storagehint.client.storage.StoragePage.Kind;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class PageSwitchTest {
    private static final StoragePage First = new StoragePage(Kind.RiftStorage, 1);
    private static final StoragePage Second = new StoragePage(Kind.RiftStorage, 2);

    private final PageSwitch pages = new PageSwitch(Kind.RiftStorage);

    @Test
    @DisplayName("Switching goes through both pages and back")
    void switching() {
        assertEquals(First, pages.shown(_ -> true));
        pages.next();
        assertEquals(Second, pages.shown(_ -> true));
        pages.next();
        assertEquals(First, pages.shown(_ -> true));
    }

    @Test
    @DisplayName("Switching does nothing while hidden")
    void hidden() {
        pages.shown(_ -> true);
        pages.visible = false;
        pages.next();

        assertEquals(First, pages.shown(_ -> true));
    }

    @Test
    @DisplayName("Pages without a preview are skipped")
    void unsavedPages() {
        assertEquals(First, pages.shown(_ -> false));
        assertFalse(pages.visible);
        assertEquals(Second, pages.shown(Second::equals));
        assertFalse(pages.visible, "nothing to switch to");
    }

    @Test
    @DisplayName("Reset returns to the first page")
    void reset() {
        pages.shown(_ -> true);
        pages.next();
        pages.reset();

        assertFalse(pages.visible);
        assertEquals(First, pages.shown(_ -> true));
    }
}
