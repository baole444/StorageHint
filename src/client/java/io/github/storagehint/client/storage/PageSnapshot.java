package io.github.storagehint.client.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * The items a storage page held when it was last closed.
 */
public final class PageSnapshot {
    public static final int Columns = 9;

    private static final int FormatVersion = 1;
    private static final int MaxRows = 5;

    public static final Codec<PageSnapshot> FileCodec = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.validate(PageSnapshot::checkVersion).fieldOf("version").forGetter(_ -> FormatVersion),
            ItemStack.OPTIONAL_CODEC.listOf().validate(PageSnapshot::checkSize).fieldOf("items").forGetter(snapshot -> snapshot.items)
    ).apply(instance, (_, items) -> new PageSnapshot(items)));

    /**
     * Every slot in order, including empty ones.
     */
    public final List<ItemStack> items;
    /**
     * Each distinct item with its total count, in the order it first appears.
     */
    public final List<Entry> combined;

    /**
     * A distinct item in a page.
     *
     * @param stack a single one of the item
     * @param count how many the page holds in total
     */
    public record Entry(ItemStack stack, int count) {}

    /**
     * Creates a snapshot from copies of the given items.
     *
     * @param items every slot in order, including empty ones
     */
    public PageSnapshot(List<ItemStack> items) {
        this.items = items.stream().map(ItemStack::copy).toList();
        this.combined = combine(this.items);
    }

    /**
     * Returns the number of rows in the page.
     *
     * @return the number of rows
     */
    public int rows() {
        return Math.ceilDiv(items.size(), Columns);
    }

    private static List<Entry> combine(List<ItemStack> items) {
        List<Entry> entries = new ArrayList<>();
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) add(entries, stack);
        }

        return List.copyOf(entries);
    }

    private static void add(List<Entry> entries, ItemStack stack) {
        for (int i = 0; i < entries.size(); i++) {
            Entry entry = entries.get(i);
            if (!ItemStack.isSameItemSameComponents(entry.stack, stack)) continue;

            entries.set(i, new Entry(entry.stack, entry.count + stack.getCount()));
            return;
        }

        entries.add(new Entry(stack.copyWithCount(1), stack.getCount()));
    }

    private static DataResult<Integer> checkVersion(int version) {
        return version == FormatVersion ? DataResult.success(version) : DataResult.error(() -> "Unknown format version " + version);
    }

    private static DataResult<List<ItemStack>> checkSize(List<ItemStack> items) {
        boolean valid = !items.isEmpty() && items.size() % Columns == 0 && items.size() <= MaxRows * Columns;
        return valid ? DataResult.success(items) : DataResult.error(() -> "Unexpected page size " + items.size());
    }
}
