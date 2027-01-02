package io.github.storagehint.client.highlight;

import com.google.gson.*;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import io.github.storagehint.client.config.SafeFile;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.SequencedMap;

/**
 * The items the player chose to highlight.
 * @apiNote The list is not saved by itself after a change. Methods must be called from the client thread.
 */
public final class HighlightList {
    /**
     * The most items the list can hold.
     */
    public static final int MaxEntries = 64;

    private static final int FormatVersion = 1;
    private static final Gson Json = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private final SequencedMap<String, HighlightEntry> entries = new LinkedHashMap<>();
    private int revision;

    /**
     * Returns the items.
     * @return the items, the newest first
     */
    public List<HighlightEntry> entries() {
        return List.copyOf(entries.sequencedValues().reversed());
    }

    /**
     * Returns a number that is different after each change.
     * @return the number
     */
    public int revision() {
        return revision;
    }

    /**
     * Returns whether there is nothing to highlight.
     * @return whether the list is empty
     */
    public boolean isEmpty() {
        return entries.isEmpty();
    }

    /**
     * Returns the number of items.
     * @return the number
     */
    public int size() {
        return entries.size();
    }

    /**
     * Returns whether no more items can be added.
     * @return whether the list is full
     */
    public boolean isFull() {
        return entries.size() >= MaxEntries;
    }

    /**
     * Adds an item with a colour of its own.
     * @param id the SkyBlock ID, or the ID of a Minecraft item
     * @param stack the item to show in the list
     * @return whether it was added, which it is not if it is already listed or the list is full
     */
    public boolean add(String id, ItemStack stack) {
        if (entries.containsKey(id) || isFull()) return false;
        int color = HighlightColors.next(entries.values().stream().map(HighlightEntry::color).toList());
        entries.put(id, HighlightEntry.of(id, stack, color));
        revision++;
        return true;
    }

    /**
     * Changes the colour of an item, if it is listed.
     * @param id the ID of the item
     * @param color the new colour as RGB
     */
    public void recolor(String id, int color) {
        if (entries.computeIfPresent(id, (_, entry) -> new HighlightEntry(id, entry.icon(), color)) != null) revision++;
    }

    /**
     * Removes an item, if it is listed.
     * @param id the ID of the item
     */
    public void remove(String id) {
        if (entries.remove(id) != null) revision++;
    }

    /**
     * Removes every item.
     */
    public void clear() {
        entries.clear();
        revision++;
    }

    /**
     * Finds the entry that an item matches. Its own SkyBlock ID counts before the Minecraft item it is made of.
     * @param id the item's SkyBlock ID
     * @param stack the item
     * @return the entry, or {@code null} if there is none
     */
    public @Nullable HighlightEntry find(String id, ItemStack stack) {
        return find(id, minecraftId(stack));
    }

    /**
     * Finds the entry that an item matches.
     * @param id the item's SkyBlock ID, which counts first
     * @param minecraftId the ID of the Minecraft item it is made of
     * @return the entry, or {@code null} if there is none
     */
    @Nullable HighlightEntry find(String id, String minecraftId) {
        HighlightEntry exact = entries.get(id);
        return exact == null ? entries.get(minecraftId) : exact;
    }

    /**
     * Returns the ID of the Minecraft item that an item is made of.
     * @param stack the item
     * @return the ID, such as {@code minecraft:diamond}
     */
    public static String minecraftId(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    /**
     * Replaces the list with a saved one.
     * <p>
     * A file that cannot be read leaves the list empty, and is copied to a file of the same name ending in {@code .bak}.
     * @param file the file to read; if it does not exist, the list becomes empty
     * @param registries the registries of the current connection
     * @throws IOException if the file cannot be read or is not a list of highlights
     */
    public void load(Path file, HolderLookup.Provider registries) throws IOException {
        clear();
        if (Files.notExists(file)) return;
        DynamicOps<JsonElement> ops = registries.createSerializationContext(JsonOps.INSTANCE);
        try {
            if (!(JsonParser.parseString(Files.readString(file)) instanceof JsonObject content) || !(content.get("entries") instanceof JsonArray saved)) {
                throw new JsonParseException("No entries");
            }
            List<HighlightEntry> loaded = saved.asList().stream().map(entry -> HighlightEntry.read(entry, ops)).limit(MaxEntries).toList();
            loaded.forEach(entry -> entries.put(entry.id(), entry));
        } catch (IOException | JsonParseException e) {
            throw SafeFile.backUp(file, e);
        }
    }

    /**
     * Saves the list, creating the file's folder if needed. If this fails, an earlier file is kept.
     * @param file the file to write
     * @param registries the registries of the current connection
     * @throws IOException if the file cannot be written
     */
    public void save(Path file, HolderLookup.Provider registries) throws IOException {
        DynamicOps<JsonElement> ops = registries.createSerializationContext(JsonOps.INSTANCE);
        JsonArray saved = new JsonArray();
        entries.values().forEach(entry -> saved.add(entry.write(ops)));
        JsonObject content = new JsonObject();
        content.addProperty("version", FormatVersion);
        content.add("entries", saved);
        SafeFile.write(file, Json.toJson(content));
    }
}
