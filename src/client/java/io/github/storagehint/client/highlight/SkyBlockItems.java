package io.github.storagehint.client.highlight;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import io.github.storagehint.client.StorageHintClient;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A list of SkyBlock items.
 */
public final class SkyBlockItems {
    /**
     * Where the list that comes with the mod is found.
     */
    public static final String BundledFile = "/assets/storagehint/skyblock_items.json";

    private static final int FormatVersion = 1;
    private static final Gson Json = new GsonBuilder().disableHtmlEscaping().create();

    /**
     * The items, in the order they are listed.
     */
    public final List<SkyBlockItem> items;
    /**
     * When the items were up to date, or {@link Instant#EPOCH} if that is unknown.
     */
    public final Instant updated;

    /**
     * The checksums of the files the list was made from, by the name of the file. Empty if they are unknown.
     */
    final Map<String, String> checksums;

    private final Set<String> ids = new HashSet<>();
    private final Map<String, String> shards = new HashMap<>();

    /**
     * The layout of the file.
     * @param version the version of the layout
     * @param source where the items come from
     * @param updated when the items were up to date
     * @param checksums the checksums of the files the list was made from
     * @param items the items
     */
    private record Content(int version, String source, @Nullable String updated, @Nullable Map<String, String> checksums, @Nullable List<SkyBlockItem> items) {}

    /**
     * Reads the bundled list when it is first needed.
     */
    private static final class Bundled {
        private static final SkyBlockItems List = load();

        private static SkyBlockItems load() {
            try (InputStream file = SkyBlockItems.class.getResourceAsStream(BundledFile)) {
                if (file == null) throw new IOException("Missing " + BundledFile);
                return read(new InputStreamReader(file, StandardCharsets.UTF_8));
            } catch (IOException e) {
                StorageHintClient.Log.error("Could not read the list of SkyBlock items", e);
                return new SkyBlockItems(java.util.List.of());
            }
        }
    }

    /**
     * Creates a list.
     * @param items the items
     */
    public SkyBlockItems(List<SkyBlockItem> items) {
        this(items, Instant.EPOCH, Map.of());
    }

    /**
     * Creates a list.
     * @param items the items
     * @param updated when the items were up to date
     * @param checksums the checksums of the files the list was made from, by the name of the file
     */
    public SkyBlockItems(List<SkyBlockItem> items, Instant updated, Map<String, String> checksums) {
        this.items = List.copyOf(items);
        this.updated = updated;
        this.checksums = Map.copyOf(checksums);
        for (SkyBlockItem item : items) {
            ids.add(item.id());
            if (item.id().startsWith(SkyBlockId.Shard + "_")) shards.put(SkyBlockItem.formatted(item.name()).getString(), item.id());
        }
    }

    /**
     * Returns the list that comes with the mod.
     * @return the list, which is empty if it cannot be read
     */
    public static SkyBlockItems bundled() {
        return Bundled.List;
    }

    /**
     * Reads a list.
     * @param file the content of the file
     * @return the list
     * @throws IOException if the content is not a list of items in a known layout
     */
    @SuppressWarnings("ConstantValue") // Gson can return null for the content and for an item.
    public static SkyBlockItems read(Reader file) throws IOException {
        try {
            Content content = Json.fromJson(file, Content.class);
            if (content == null || content.version != FormatVersion || content.items == null) throw new IOException("Unknown layout of the SkyBlock item list");
            if (!content.items.stream().allMatch(item -> item != null && item.isComplete())) throw new IOException("Incomplete item in the SkyBlock item list");
            Instant updated = content.updated == null ? Instant.EPOCH : Instant.parse(content.updated);
            return new SkyBlockItems(content.items, updated, content.checksums == null ? Map.of() : content.checksums);
        } catch (JsonParseException | DateTimeParseException | NullPointerException e) {
            throw new IOException("Invalid SkyBlock item list", e);
        }
    }

    /**
     * Writes this list with one item per line.
     * @param source where the items come from
     * @return the content of the file
     */
    public String write(String source) {
        return items.stream().map(Json::toJson).collect(Collectors.joining(
                ",\n",
                "{\"version\":" + FormatVersion + ",\"source\":" + Json.toJson(source) + ",\"updated\":\"" + updated + "\",\"checksums\":" + Json.toJson(new TreeMap<>(checksums)) + ",\"items\":[\n",
                "\n]}\n"
        ));
    }

    /**
     * Returns whether an item is in this list.
     * @param id the SkyBlock ID of the item
     * @return whether the list has it
     */
    public boolean contains(String id) {
        return ids.contains(id);
    }

    /**
     * Adds the items that this list does not have yet.
     * @param more the items to add
     * @return the longer list, with everything else unchanged
     */
    SkyBlockItems with(List<SkyBlockItem> more) {
        List<SkyBlockItem> all = Stream.concat(items.stream(), more.stream().filter(item -> !contains(item.id()))).toList();
        return new SkyBlockItems(all, updated, checksums);
    }

    /**
     * Finds the SkyBlock ID of an item. An attribute shard without details is recognised by its name.
     * @param stack the item
     * @return the ID, or {@code null} if this is not a SkyBlock item
     */
    public @Nullable String id(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        String id = data == null ? null : SkyBlockId.of(data.copyTag());
        return SkyBlockId.Shard.equals(id) ? shards.getOrDefault(plainName(stack), id) : id;
    }

    private static String plainName(ItemStack stack) {
        return SkyBlockItem.formatted(stack.getHoverName().getString()).getString().strip();
    }
}
