package io.github.storagehint.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.function.Predicate;

/**
 * The player's settings.
 * @param previewStyle how previews are drawn
 * @param viewAll whether the compact preview shows as many rows as fit on the screen
 * @param itemNames whether the compact preview lists one item per row, with its name
 * @param storageTitle title template of the menu that lists all pages
 * @param skyBlockMenuTitle title template of the menu that holds the Rift Storage entry
 * @param enderChestTitle title template of an ender chest page
 * @param backpackTitle title template of a backpack
 * @param riftStorageTitle title template of Rift Storage and of its entry in the SkyBlock Menu, without a page number
 * @param profileIdPrefix text that comes before the profile ID in chat
 * @param sidebarTitle title template of the sidebar that shows while playing SkyBlock
 */
public record StorageHintConfig(
        PreviewStyle previewStyle,
        boolean viewAll,
        boolean itemNames,
        String storageTitle,
        String skyBlockMenuTitle,
        String enderChestTitle,
        String backpackTitle,
        String riftStorageTitle,
        String profileIdPrefix,
        String sidebarTitle
) {
    public static final StorageHintConfig Default = new StorageHintConfig(
            PreviewStyle.Grid,
            false,
            false,
            "Storage",
            "SkyBlock Menu",
            "Ender Chest*({page}/*)",
            "*Backpack*(Slot #{page})",
            "Rift Storage*",
            "Profile ID:",
            "SK*BLOCK*"
    );

    /**
     * The version of the file layout. It only increases when older files need converting, not with every new setting.
     * A file without a version has the layout of version 1.
     */
    private static final int FormatVersion = 1;
    private static final String VersionKey = "version";
    private static final Gson Json = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    /**
     * Reads settings from a file. Missing or invalid values take their default.
     * <p>
     * A file that cannot be read is copied to a file of the same name ending in {@code .bak}, replacing any earlier copy.
     * @param file the file to read
     * @return the settings, or {@link #Default} if the file does not exist
     * @throws IOException if the file cannot be read or is not valid JSON
     */
    public static StorageHintConfig load(Path file) throws IOException {
        if (Files.notExists(file)) return Default;

        try {
            StorageHintConfig config = Json.fromJson(Files.readString(file), StorageHintConfig.class);
            return config == null ? Default : config.withDefaults();
        } catch (IOException | JsonParseException e) {
            throw backUp(file, e);
        }
    }

    /**
     * Writes these settings to a file, creating its folder if needed. If this fails, an earlier file is kept.
     * @param file the file to write
     * @throws IOException if the file cannot be written
     */
    public void save(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        JsonObject content = new JsonObject();
        content.addProperty(VersionKey, FormatVersion);
        Json.toJsonTree(this).getAsJsonObject().entrySet().forEach(setting -> content.add(setting.getKey(), setting.getValue()));
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(temporary, Json.toJson(content));
        Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }

    /**
     * Changes how previews are drawn.
     * @param previewStyle the style to use
     * @return a copy of these settings with the change
     */
    public StorageHintConfig withPreviewStyle(PreviewStyle previewStyle) {
        return new StorageHintConfig(previewStyle, viewAll, itemNames, storageTitle, skyBlockMenuTitle, enderChestTitle, backpackTitle, riftStorageTitle, profileIdPrefix, sidebarTitle);
    }

    /**
     * Changes how many rows the compact preview shows.
     * @param viewAll whether to show as many rows as fit on the screen
     * @return a copy of these settings with the change
     */
    public StorageHintConfig withViewAll(boolean viewAll) {
        return new StorageHintConfig(previewStyle, viewAll, itemNames, storageTitle, skyBlockMenuTitle, enderChestTitle, backpackTitle, riftStorageTitle, profileIdPrefix, sidebarTitle);
    }

    /**
     * Changes whether the compact preview names its items.
     * @param itemNames whether to list one item per row, with its name
     * @return a copy of these settings with the change
     */
    public StorageHintConfig withItemNames(boolean itemNames) {
        return new StorageHintConfig(previewStyle, viewAll, itemNames, storageTitle, skyBlockMenuTitle, enderChestTitle, backpackTitle, riftStorageTitle, profileIdPrefix, sidebarTitle);
    }

    /**
     * Copies an unreadable file, so that the next save does not destroy the player's settings.
     * @return the error to report, which tells whether the copy was made
     */
    private static IOException backUp(Path file, Exception cause) {
        Path copy = file.resolveSibling(file.getFileName() + ".bak");
        try {
            Files.copy(file, copy, StandardCopyOption.REPLACE_EXISTING);
            return new IOException(String.format("Invalid config file %s , copied to %s", file, copy.getFileName()), cause);
        } catch (IOException e) {
            IOException failure = new IOException("Invalid config file " + file + ", which could not be copied", cause);
            failure.addSuppressed(e);
            return failure;
        }
    }

    private StorageHintConfig withDefaults() {
        return new StorageHintConfig(
                previewStyle == null ? Default.previewStyle : previewStyle,
                viewAll,
                itemNames,
                validOr(storageTitle, TitleTemplate::isPlainTemplate, Default.storageTitle),
                validOr(skyBlockMenuTitle, TitleTemplate::isPlainTemplate, Default.skyBlockMenuTitle),
                validOr(enderChestTitle, TitleTemplate::isPageTemplate, Default.enderChestTitle),
                validOr(backpackTitle, TitleTemplate::isPageTemplate, Default.backpackTitle),
                validOr(riftStorageTitle, TitleTemplate::isPlainTemplate, Default.riftStorageTitle),
                validOr(profileIdPrefix, prefix -> !prefix.isBlank(), Default.profileIdPrefix),
                validOr(sidebarTitle, TitleTemplate::isPlainTemplate, Default.sidebarTitle)
        );
    }

    private static String validOr(@Nullable String value, Predicate<String> valid, String fallback) {
        return value != null && valid.test(value) ? value : fallback;
    }
}
