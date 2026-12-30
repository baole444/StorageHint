package io.github.storagehint.client.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StorageHintConfigTest {
    @TempDir
    Path folder;

    @Test
    @DisplayName("Config survives saving and loading")
    void roundTrip() throws IOException {
        StorageHintConfig config = new StorageHintConfig(PreviewStyle.Compact, true, true, "Vault", "EC {page}", "BP {page}", "ID:", "SB*");
        Path file = folder.resolve("new/config.json");
        config.save(file);

        assertEquals(config, StorageHintConfig.load(file));
    }

    @Test
    @DisplayName("Missing config file gives defaults")
    void missingFile() throws IOException {
        assertEquals(StorageHintConfig.Default, StorageHintConfig.load(folder.resolve("none.json")));
    }

    @Test
    @DisplayName("Invalid config values fall back to defaults")
    void invalidValues() throws IOException {
        Path file = folder.resolve("config.json");
        Files.writeString(file, "{\"previewStyle\":\"Unknown\",\"viewAll\":true,\"enderChestTitle\":\"no page\",\"profileIdPrefix\":\"\",\"sidebarTitle\":\"*a*a*a*a*\"}");

        StorageHintConfig d = StorageHintConfig.Default;
        assertEquals(
                new StorageHintConfig(d.previewStyle(), true, d.itemNames(), d.storageTitle(), d.enderChestTitle(), d.backpackTitle(), d.profileIdPrefix(), d.sidebarTitle()),
                StorageHintConfig.load(file)
        );
    }

    @Test
    @DisplayName("Broken config file is reported")
    void brokenFile() throws IOException {
        Path file = folder.resolve("config.json");
        Files.writeString(file, "{ not json");

        assertThrows(IOException.class, () -> StorageHintConfig.load(file));
    }
}
