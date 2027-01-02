package io.github.storagehint.client.highlight;

import io.github.storagehint.client.storage.PageSnapshot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import java.util.function.Supplier;

/**
 * Finds the highlighted items in saved storage pages. Those items never change, so their IDs are only read once.
 */
final class SavedHighlights {
    private final HighlightList list;
    private final Supplier<SkyBlockItems> items;
    private final Map<ItemStack, Ids> ids = new WeakHashMap<>();
    private @Nullable SkyBlockItems known;

    /**
     * The IDs of an item.
     * @param skyBlock its SkyBlock ID, or {@code null} if it has none
     * @param minecraft the ID of the Minecraft item it is made of
     */
    private record Ids(@Nullable String skyBlock, String minecraft) {}

    /**
     * Creates the search.
     * @param list the items to highlight
     * @param items gives the known SkyBlock items
     */
    SavedHighlights(HighlightList list, Supplier<SkyBlockItems> items) {
        this.list = list;
        this.items = items;
    }

    /**
     * Finds the entry that a saved item matches.
     * @param stack the item, which must not change any more
     * @return the entry, or {@code null} if there is none
     */
    @Nullable HighlightEntry find(ItemStack stack) {
        if (stack.isEmpty()) return null;
        SkyBlockItems current = items.get();
        if (current != known) ids.clear();
        known = current;
        Ids own = ids.computeIfAbsent(stack, item -> new Ids(current.id(item), HighlightList.minecraftId(item)));
        return own.skyBlock == null ? null : list.find(own.skyBlock, own.minecraft);
    }

    /**
     * Finds the first highlighted item of some pages.
     * @param pages the pages, in order
     * @return the entry that the item matches, or {@code null} if no page holds one
     */
    @Nullable HighlightEntry first(List<PageSnapshot> pages) {
        return pages.stream().flatMap(page -> page.items.stream()).map(this::find).filter(Objects::nonNull).findFirst().orElse(null);
    }
}
