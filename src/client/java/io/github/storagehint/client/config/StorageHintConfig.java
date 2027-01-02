package io.github.storagehint.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import io.github.storagehint.client.highlight.HighlightStyle;
import io.github.storagehint.client.highlight.HypixelRequests;
import io.github.storagehint.client.highlight.ItemRepository;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Predicate;

/**
 * The player's settings.
 * @param previewStyle how previews are drawn
 * @param viewAll whether the compact preview shows as many rows as fit on the screen
 * @param itemNames whether the compact preview lists one item per row, with its name
 * @param highlightStyle how highlighted items are shown
 * @param highlightIntensity how strong highlights are in percent, from {@value HighlightStyle#MinIntensity} to {@value HighlightStyle#MaxIntensity}
 * @param blinkInterval how long a blinking highlight takes to hide and show again in milliseconds, from {@value HighlightStyle#MinInterval} to {@value HighlightStyle#MaxInterval}
 * @param pulseInterval how long a pulsing highlight takes to fade in and out in milliseconds, with the same limits
 * @param highlightPreviews whether highlights also show in storage previews, and on the menu entries of pages that hold a highlighted item
 * @param animateCompact whether highlights in compact previews blink or pulse like the others, instead of staying steady
 * @param skyBlockItems whether SkyBlock items are added to JEI and REI
 * @param hypixelRequests whether the mod may request Hypixel's list of SkyBlock items by itself
 * @param autoReload whether JEI and REI show changed SkyBlock items by themselves
 * @param itemRepository address of the folder from which a newer list of SkyBlock items is downloaded
 * @param allowHttp whether that address may use {@code http}, which is not encrypted
 * @param storageTitle title template of the menu that lists all pages
 * @param skyBlockMenuTitle title template of the menu that holds the Rift Storage entry
 * @param enderChestTitle title template of an ender chest page
 * @param backpackTitle title template of a backpack
 * @param riftStorageTitle title template of Rift Storage and of its entry in the SkyBlock Menu, without a page number
 * @param profileIdPrefix text that comes before the profile ID in chat
 * @param sidebarTitle title template of the sidebar that shows while playing SkyBlock
 * @param patchNotesTitle title template of the menu that lists the versions of SkyBlock
 * @param versionPrefix text that comes before the SkyBlock version in chat
 */
public record StorageHintConfig(
        PreviewStyle previewStyle,
        boolean viewAll,
        boolean itemNames,
        HighlightStyle highlightStyle,
        int highlightIntensity,
        int blinkInterval,
        int pulseInterval,
        boolean highlightPreviews,
        boolean animateCompact,
        boolean skyBlockItems,
        HypixelRequests hypixelRequests,
        boolean autoReload,
        String itemRepository,
        boolean allowHttp,
        String storageTitle,
        String skyBlockMenuTitle,
        String enderChestTitle,
        String backpackTitle,
        String riftStorageTitle,
        String profileIdPrefix,
        String sidebarTitle,
        String patchNotesTitle,
        String versionPrefix
) {
    public static final StorageHintConfig Default = new StorageHintConfig(
            PreviewStyle.Grid,
            false,
            false,
            HighlightStyle.Steady,
            50,
            1000,
            1500,
            true,
            false,
            true,
            HypixelRequests.Ask,
            false,
            "https://raw.githubusercontent.com/SkyblockAPI/Repo/main/cloudflare/1_21_5",
            false,
            "Storage",
            "SkyBlock Menu",
            "Ender Chest*({page}/*)",
            "*Backpack*(Slot #{page})",
            "Rift Storage*",
            "Profile ID:",
            "SK*BLOCK*",
            "Patch Notes",
            "Latest update: SkyBlock v"
    );

    /**
     * The version of the file layout. It only increases when older files need converting, not with every new setting.
     * A file without a version has the layout of version 1.
     */
    private static final int FormatVersion = 1;
    private static final String VersionKey = "version";
    private static final Gson Json = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    /**
     * Reads settings from a file. Missing or invalid values take their default, and numbers
     * beyond a limit take the limit.
     * <p>
     * A file that cannot be read is copied to a file of the same name ending in {@code .bak}, replacing any earlier copy.
     * @param file the file to read
     * @return the settings, or {@link #Default} if the file does not exist
     * @throws IOException if the file cannot be read or is not valid JSON
     */
    @SuppressWarnings("ConstantValue") // Gson returns null for an empty file.
    public static StorageHintConfig load(Path file) throws IOException {
        if (Files.notExists(file)) return Default;

        try {
            JsonObject saved = Json.fromJson(Files.readString(file), JsonObject.class);
            if (saved == null) return Default;
            JsonObject settings = Json.toJsonTree(Default).getAsJsonObject();
            saved.entrySet().forEach(setting -> settings.add(setting.getKey(), setting.getValue()));
            return Json.fromJson(settings, StorageHintConfig.class).withDefaults();
        } catch (IOException | JsonParseException e) {
            throw SafeFile.backUp(file, e);
        }
    }

    /**
     * Writes these settings to a file, creating its folder if needed. If this fails, an earlier file is kept.
     * @param file the file to write
     * @throws IOException if the file cannot be written
     */
    public void save(Path file) throws IOException {
        JsonObject content = new JsonObject();
        content.addProperty(VersionKey, FormatVersion);
        Json.toJsonTree(this).getAsJsonObject().entrySet().forEach(setting -> content.add(setting.getKey(), setting.getValue()));
        SafeFile.write(file, Json.toJson(content));
    }

    /**
     * Returns how opaque highlights are at a given time.
     * @param time the time in milliseconds
     * @return the opacity, from 0 to 1
     */
    public double highlightOpacity(long time) {
        return highlightIntensity / 100.0 * highlightStyle.strength(time, highlightStyle == HighlightStyle.Blink ? blinkInterval : pulseInterval);
    }

    /**
     * Returns how opaque highlights in storage previews are at a given time. In the compact view they only
     * blink or pulse if the player wants that, because they are behind text.
     * @param time the time in milliseconds
     * @return the opacity, from 0 to 1
     */
    public double previewOpacity(long time) {
        boolean isSteady = !animateCompact && previewStyle == PreviewStyle.Compact && highlightStyle != HighlightStyle.Off;
        return isSteady ? highlightIntensity / 100.0 : highlightOpacity(time);
    }

    /**
     * Changes how previews are drawn.
     * @param previewStyle the style to use
     * @return a copy of these settings with the change
     */
    public StorageHintConfig withPreviewStyle(PreviewStyle previewStyle) {
        return new StorageHintConfig(previewStyle, viewAll, itemNames, highlightStyle, highlightIntensity, blinkInterval, pulseInterval, highlightPreviews, animateCompact, skyBlockItems, hypixelRequests, autoReload, itemRepository, allowHttp, storageTitle, skyBlockMenuTitle, enderChestTitle, backpackTitle, riftStorageTitle, profileIdPrefix, sidebarTitle, patchNotesTitle, versionPrefix);
    }

    /**
     * Changes how many rows the compact preview shows.
     * @param viewAll whether to show as many rows as fit on the screen
     * @return a copy of these settings with the change
     */
    public StorageHintConfig withViewAll(boolean viewAll) {
        return new StorageHintConfig(previewStyle, viewAll, itemNames, highlightStyle, highlightIntensity, blinkInterval, pulseInterval, highlightPreviews, animateCompact, skyBlockItems, hypixelRequests, autoReload, itemRepository, allowHttp, storageTitle, skyBlockMenuTitle, enderChestTitle, backpackTitle, riftStorageTitle, profileIdPrefix, sidebarTitle, patchNotesTitle, versionPrefix);
    }

    /**
     * Changes whether the compact preview names its items.
     * @param itemNames whether to list one item per row, with its name
     * @return a copy of these settings with the change
     */
    public StorageHintConfig withItemNames(boolean itemNames) {
        return new StorageHintConfig(previewStyle, viewAll, itemNames, highlightStyle, highlightIntensity, blinkInterval, pulseInterval, highlightPreviews, animateCompact, skyBlockItems, hypixelRequests, autoReload, itemRepository, allowHttp, storageTitle, skyBlockMenuTitle, enderChestTitle, backpackTitle, riftStorageTitle, profileIdPrefix, sidebarTitle, patchNotesTitle, versionPrefix);
    }

    /**
     * Changes how highlighted items are shown.
     * @param highlightStyle the style to use
     * @return a copy of these settings with the change
     */
    public StorageHintConfig withHighlightStyle(HighlightStyle highlightStyle) {
        return new StorageHintConfig(previewStyle, viewAll, itemNames, highlightStyle, highlightIntensity, blinkInterval, pulseInterval, highlightPreviews, animateCompact, skyBlockItems, hypixelRequests, autoReload, itemRepository, allowHttp, storageTitle, skyBlockMenuTitle, enderChestTitle, backpackTitle, riftStorageTitle, profileIdPrefix, sidebarTitle, patchNotesTitle, versionPrefix);
    }

    /**
     * Changes how strong highlights are.
     * @param highlightIntensity the intensity in percent
     * @return a copy of these settings with the change
     */
    public StorageHintConfig withHighlightIntensity(int highlightIntensity) {
        return new StorageHintConfig(previewStyle, viewAll, itemNames, highlightStyle, highlightIntensity, blinkInterval, pulseInterval, highlightPreviews, animateCompact, skyBlockItems, hypixelRequests, autoReload, itemRepository, allowHttp, storageTitle, skyBlockMenuTitle, enderChestTitle, backpackTitle, riftStorageTitle, profileIdPrefix, sidebarTitle, patchNotesTitle, versionPrefix);
    }

    /**
     * Changes how fast highlights blink.
     * @param blinkInterval how long it takes to hide and show again, in milliseconds
     * @return a copy of these settings with the change
     */
    public StorageHintConfig withBlinkInterval(int blinkInterval) {
        return new StorageHintConfig(previewStyle, viewAll, itemNames, highlightStyle, highlightIntensity, blinkInterval, pulseInterval, highlightPreviews, animateCompact, skyBlockItems, hypixelRequests, autoReload, itemRepository, allowHttp, storageTitle, skyBlockMenuTitle, enderChestTitle, backpackTitle, riftStorageTitle, profileIdPrefix, sidebarTitle, patchNotesTitle, versionPrefix);
    }

    /**
     * Changes how fast highlights pulse.
     * @param pulseInterval how long it takes to fade in and out, in milliseconds
     * @return a copy of these settings with the change
     */
    public StorageHintConfig withPulseInterval(int pulseInterval) {
        return new StorageHintConfig(previewStyle, viewAll, itemNames, highlightStyle, highlightIntensity, blinkInterval, pulseInterval, highlightPreviews, animateCompact, skyBlockItems, hypixelRequests, autoReload, itemRepository, allowHttp, storageTitle, skyBlockMenuTitle, enderChestTitle, backpackTitle, riftStorageTitle, profileIdPrefix, sidebarTitle, patchNotesTitle, versionPrefix);
    }

    /**
     * Changes whether highlights also show for saved storage pages.
     * @param highlightPreviews whether they show in previews, and on the menu entries of pages
     * @return a copy of these settings with the change
     */
    public StorageHintConfig withHighlightPreviews(boolean highlightPreviews) {
        return new StorageHintConfig(previewStyle, viewAll, itemNames, highlightStyle, highlightIntensity, blinkInterval, pulseInterval, highlightPreviews, animateCompact, skyBlockItems, hypixelRequests, autoReload, itemRepository, allowHttp, storageTitle, skyBlockMenuTitle, enderChestTitle, backpackTitle, riftStorageTitle, profileIdPrefix, sidebarTitle, patchNotesTitle, versionPrefix);
    }

    /**
     * Changes whether highlights in compact previews blink or pulse.
     * @param animateCompact whether they follow the highlight style, instead of staying steady
     * @return a copy of these settings with the change
     */
    public StorageHintConfig withAnimateCompact(boolean animateCompact) {
        return new StorageHintConfig(previewStyle, viewAll, itemNames, highlightStyle, highlightIntensity, blinkInterval, pulseInterval, highlightPreviews, animateCompact, skyBlockItems, hypixelRequests, autoReload, itemRepository, allowHttp, storageTitle, skyBlockMenuTitle, enderChestTitle, backpackTitle, riftStorageTitle, profileIdPrefix, sidebarTitle, patchNotesTitle, versionPrefix);
    }

    /**
     * Changes whether JEI and REI list SkyBlock items.
     * @param skyBlockItems whether to add them
     * @return a copy of these settings with the change
     */
    public StorageHintConfig withSkyBlockItems(boolean skyBlockItems) {
        return new StorageHintConfig(previewStyle, viewAll, itemNames, highlightStyle, highlightIntensity, blinkInterval, pulseInterval, highlightPreviews, animateCompact, skyBlockItems, hypixelRequests, autoReload, itemRepository, allowHttp, storageTitle, skyBlockMenuTitle, enderChestTitle, backpackTitle, riftStorageTitle, profileIdPrefix, sidebarTitle, patchNotesTitle, versionPrefix);
    }

    /**
     * Changes whether the mod may request Hypixel's list of SkyBlock items.
     * @param hypixelRequests whether it may do so by itself
     * @return a copy of these settings with the change
     */
    public StorageHintConfig withHypixelRequests(HypixelRequests hypixelRequests) {
        return new StorageHintConfig(previewStyle, viewAll, itemNames, highlightStyle, highlightIntensity, blinkInterval, pulseInterval, highlightPreviews, animateCompact, skyBlockItems, hypixelRequests, autoReload, itemRepository, allowHttp, storageTitle, skyBlockMenuTitle, enderChestTitle, backpackTitle, riftStorageTitle, profileIdPrefix, sidebarTitle, patchNotesTitle, versionPrefix);
    }

    /**
     * Changes whether JEI and REI show changed SkyBlock items by themselves.
     * @param autoReload whether they do, so that the player is not asked to reload them
     * @return a copy of these settings with the change
     */
    public StorageHintConfig withAutoReload(boolean autoReload) {
        return new StorageHintConfig(previewStyle, viewAll, itemNames, highlightStyle, highlightIntensity, blinkInterval, pulseInterval, highlightPreviews, animateCompact, skyBlockItems, hypixelRequests, autoReload, itemRepository, allowHttp, storageTitle, skyBlockMenuTitle, enderChestTitle, backpackTitle, riftStorageTitle, profileIdPrefix, sidebarTitle, patchNotesTitle, versionPrefix);
    }

    @SuppressWarnings("ConstantValue") // Gson leaves an unknown enum value null.
    private StorageHintConfig withDefaults() {
        return new StorageHintConfig(
                previewStyle == null ? Default.previewStyle : previewStyle,
                viewAll,
                itemNames,
                highlightStyle == null ? Default.highlightStyle : highlightStyle,
                Math.clamp(highlightIntensity, HighlightStyle.MinIntensity, HighlightStyle.MaxIntensity),
                Math.clamp(blinkInterval, HighlightStyle.MinInterval, HighlightStyle.MaxInterval),
                Math.clamp(pulseInterval, HighlightStyle.MinInterval, HighlightStyle.MaxInterval),
                highlightPreviews,
                animateCompact,
                skyBlockItems,
                hypixelRequests == null ? Default.hypixelRequests : hypixelRequests,
                autoReload,
                validOr(itemRepository, address -> ItemRepository.isAddress(address, allowHttp), Default.itemRepository),
                allowHttp,
                validOr(storageTitle, TitleTemplate::isPlainTemplate, Default.storageTitle),
                validOr(skyBlockMenuTitle, TitleTemplate::isPlainTemplate, Default.skyBlockMenuTitle),
                validOr(enderChestTitle, TitleTemplate::isPageTemplate, Default.enderChestTitle),
                validOr(backpackTitle, TitleTemplate::isPageTemplate, Default.backpackTitle),
                validOr(riftStorageTitle, TitleTemplate::isPlainTemplate, Default.riftStorageTitle),
                validOr(profileIdPrefix, prefix -> !prefix.isBlank(), Default.profileIdPrefix),
                validOr(sidebarTitle, TitleTemplate::isPlainTemplate, Default.sidebarTitle),
                validOr(patchNotesTitle, TitleTemplate::isPlainTemplate, Default.patchNotesTitle),
                validOr(versionPrefix, prefix -> !prefix.isBlank(), Default.versionPrefix)
        );
    }

    private static String validOr(@Nullable String value, Predicate<String> valid, String fallback) {
        return value != null && valid.test(value) ? value : fallback;
    }
}
