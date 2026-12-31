package io.github.storagehint.client.preview;

import io.github.storagehint.client.StorageHintClient;
import io.github.storagehint.client.storage.StoragePage;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Finds out which pages another mod already previews, so that this mod can give way.
 */
public final class OtherPreviews {
    /**
     * The pages that the storage menu lists. No known mod previews Rift Storage from its menu entry.
     */
    private static final Set<StoragePage.Kind> StorageMenuPages = EnumSet.of(StoragePage.Kind.EnderChest, StoragePage.Kind.Backpack);

    /**
     * The storage features of other mods that this mod gives way to.
     */
    public static final List<Feature> Known = List.of(
            new Feature("skyblocker", StorageMenuPages, List.of(
                    new Setting("de.hysky.skyblocker.config.SkyblockerConfigManager", "get", "uiAndVisuals", "storageOverlay", "enabled")
            )),
            new Feature("skyblocker", StorageMenuPages, List.of(
                    new Setting("de.hysky.skyblocker.config.SkyblockerConfigManager", "get", "uiAndVisuals", "backpackPreviewWithoutShift")
            )),
            new Feature("skyocean", StorageMenuPages, List.of(
                    new Setting("me.owdding.skyocean.config.features.lorecleanup.LoreModifierConfig", "INSTANCE", "getEnableStoragePreview")
            )),
            new Feature("enhanced_storage", StorageMenuPages, List.of(
                    new Setting("com.github.kdgaming0.enhancedstorage.config.EnhancedStorageConfig", "enableOverlay")
            )),
            new Feature("skysoft", StorageMenuPages, List.of(
                    skysoft("storageOverlay", "enabled")
            )),
            new Feature("skysoft", EnumSet.of(StoragePage.Kind.EnderChest), List.of(
                    skysoft("storagePreviews", "enabled"),
                    skysoft("storagePreviews", "settings", "enderChests")
            )),
            new Feature("skysoft", EnumSet.of(StoragePage.Kind.Backpack), List.of(
                    skysoft("storagePreviews", "enabled"),
                    skysoft("storagePreviews", "settings", "backpacks")
            ))
    );

    private final List<Feature> features;
    private final Set<Feature> unreadable = new HashSet<>();

    /**
     * A feature of another mod that previews storage pages.
     * @param modId the ID of the mod
     * @param kinds the kinds of page it previews
     * @param settings the settings that must all be on for the feature to be active
     */
    public record Feature(String modId, Set<StoragePage.Kind> kinds, List<Setting> settings) {}

    /**
     * An on/off setting of another mod.
     * @param owner the class to start from
     * @param members the public fields or methods without parameters that lead to the setting, the first one static
     */
    public record Setting(String owner, String... members) {
        private boolean read() throws ReflectiveOperationException {
            Class<?> type = Class.forName(owner);
            Object value = null;
            for (String member : members) {
                value = readMember(type, value, member);
                type = value.getClass();
            }
            return value != null && (boolean) value;
        }

        private static Object readMember(Class<?> type, @Nullable Object owner, String member) throws ReflectiveOperationException {
            try {
                return type.getField(member).get(owner);
            } catch (NoSuchFieldException e) {
                return type.getMethod(member).invoke(owner);
            }
        }
    }

    /**
     * Creates a check for the given features.
     * @param features the features to give way to
     * @param isModLoaded tests whether a mod is installed, by its ID
     */
    public OtherPreviews(List<Feature> features, Predicate<String> isModLoaded) {
        this.features = features.stream().filter(feature -> isModLoaded.test(feature.modId)).toList();
    }

    /**
     * Reads the other mods' current settings. A setting that cannot be read counts as off.
     * @return the kinds of page that another mod previews
     */
    public Set<StoragePage.Kind> activeKinds() {
        Set<StoragePage.Kind> kinds = EnumSet.noneOf(StoragePage.Kind.class);
        for (Feature feature : features) {
            if (isActive(feature)) kinds.addAll(feature.kinds);
        }
        return kinds;
    }

    private boolean isActive(Feature feature) {
        if (unreadable.contains(feature)) return false;
        try {
            for (Setting setting : feature.settings) {
                if (!setting.read()) return false;
            }
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            unreadable.add(feature);
            StorageHintClient.Log.warn("Cannot tell whether {} previews storage pages, both mods may show a preview", feature.modId, e);
            return false;
        }
    }

    private static Setting skysoft(String... members) {
        String[] path = new String[members.length + 3];
        path[0] = "INSTANCE";
        path[1] = "config";
        path[2] = "storageFeatures";
        System.arraycopy(members, 0, path, 3, members.length);
        return new Setting("com.skysoft.config.SkysoftConfigGui", path);
    }
}
