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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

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

    private final Map<String, String> shards = new HashMap<>();

    /**
     * The layout of the file.
     * @param version the version of the layout
     * @param source where the items come from
     * @param items the items
     */
    private record Content(int version, String source, List<SkyBlockItem> items) {}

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
        this.items = List.copyOf(items);
        for (SkyBlockItem item : items) {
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
    public static SkyBlockItems read(Reader file) throws IOException {
        try {
            Content content = Json.fromJson(file, Content.class);
            if (content == null || content.version != FormatVersion || content.items == null) throw new IOException("Unknown layout of the SkyBlock item list");
            return new SkyBlockItems(content.items);
        } catch (JsonParseException e) {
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
                "{\"version\":" + FormatVersion + ",\"source\":" + Json.toJson(source) + ",\"items\":[\n",
                "\n]}\n"
        ));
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
