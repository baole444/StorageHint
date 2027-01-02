package io.github.storagehint.client.highlight;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import io.github.storagehint.client.config.SafeFile;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * What is saved of Hypixel's list of SkyBlock items.
 * @param asked whether the player was asked if the list may be requested
 * @param guided whether the player was told how the mod learns the SkyBlock version
 * @param signs decides when to request the list again
 * @param updated when the list was requested last, or {@code null} if there is none
 * @param items the items that the list in the mod does not have
 */
record HypixelFile(boolean asked, boolean guided, UpdateSigns signs, @Nullable Instant updated, List<SkyBlockItem> items) {
    private static final int FormatVersion = 1;
    private static final Gson Json = new GsonBuilder().disableHtmlEscaping().create();

    /**
     * The layout of the file.
     */
    private record Content(int version, boolean asked, boolean guided, @Nullable UpdateSigns signs, @Nullable String updated, @Nullable List<SkyBlockItem> items) {}

    /**
     * Creates the state before anything was requested.
     * @return the state
     */
    static HypixelFile empty() {
        return new HypixelFile(false, false, new UpdateSigns(), null, List.of());
    }

    /**
     * Reads a file.
     * @param file the file to read
     * @return its content, or {@link #empty()} if the file does not exist
     * @throws IOException if the file cannot be read or has an unknown layout
     * @apiNote Gson can return null for the content and for an item.
     */
    @SuppressWarnings("ConstantValue")
    static HypixelFile load(Path file) throws IOException {
        if (Files.notExists(file)) return empty();
        try {
            Content content = Json.fromJson(Files.readString(file), Content.class);
            if (content == null || content.version != FormatVersion || content.signs == null || content.items == null) throw new IOException("Unknown layout of " + file);
            if (!content.items.stream().allMatch(item -> item != null && item.isComplete())) throw new IOException("Incomplete item in " + file);
            return new HypixelFile(content.asked, content.guided, content.signs, content.updated == null ? null : Instant.parse(content.updated), List.copyOf(content.items));
        } catch (JsonParseException | DateTimeParseException e) {
            throw new IOException("Invalid file " + file);
        }
    }

    /**
     * Writes the file, creating its folder if needed.
     * @param file the file to write
     * @throws IOException if the file cannot be written
     */
    void save(Path file) throws IOException {
        SafeFile.write(file, Json.toJson(new Content(FormatVersion, asked, guided, signs, updated == null ? null : updated.toString(), items)));
    }

    HypixelFile withAsked(boolean asked) {
        return new HypixelFile(asked, guided, signs, updated, items);
    }

    HypixelFile withGuided() {
        return new HypixelFile(asked, true, signs, updated, items);
    }

    HypixelFile withItems(@Nullable Instant updated, List<SkyBlockItem> items) {
        return new HypixelFile(asked, guided, signs, updated, items);
    }
}
