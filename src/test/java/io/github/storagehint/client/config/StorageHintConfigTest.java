package io.github.storagehint.client.config;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class StorageHintConfigTest {
    @TempDir
    Path folder;

    @Test
    @DisplayName("Config survives saving and loading")
    void roundTrip() throws IOException {
        StorageHintConfig config = new StorageHintConfig(PreviewStyle.Compact, true, true, "Vault", "Menu", "EC {page}", "BP {page}", "Rift", "ID:", "SB*");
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
        Files.writeString(file, "{\"previewStyle\":\"Unknown\",\"viewAll\":true,\"skyBlockMenuTitle\":\" \",\"enderChestTitle\":\"no page\",\"riftStorageTitle\":\"Rift {page}\",\"profileIdPrefix\":\"\",\"sidebarTitle\":\"*a*a*a*a*\"}");

        StorageHintConfig d = StorageHintConfig.Default;
        assertEquals(
                new StorageHintConfig(d.previewStyle(), true, d.itemNames(), d.storageTitle(), d.skyBlockMenuTitle(), d.enderChestTitle(), d.backpackTitle(), d.riftStorageTitle(), d.profileIdPrefix(), d.sidebarTitle()),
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

    @Test
    @DisplayName("Config file starts with its version")
    void savedVersion() throws IOException {
        Path file = folder.resolve("config.json");
        StorageHintConfig.Default.save(file);

        JsonObject saved = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        assertEquals("version", saved.keySet().iterator().next());
        assertEquals(1, saved.get("version").getAsInt());
    }

    @Test
    @DisplayName("Config file without a version still loads")
    void unversionedFile() throws IOException {
        Path file = folder.resolve("config.json");
        Files.writeString(file, "{\"viewAll\":true,\"storageTitle\":\"Vault\"}");

        StorageHintConfig config = StorageHintConfig.load(file);
        assertTrue(config.viewAll());
        assertEquals("Vault", config.storageTitle());
        assertFalse(Files.exists(folder.resolve("config.json.bak")), "a readable file needs no backup");
    }

    @Test
    @DisplayName("Unreadable config file survives the next save")
    void backup() throws IOException {
        Path file = folder.resolve("config.json");
        byte[] invalidText = {'{', (byte) 0xE9, '}'};
        for (byte[] broken : List.of("{ not json".getBytes(), "{\"storageTitle\":{}}".getBytes(), invalidText)) {
            Files.write(file, broken);
            assertThrows(IOException.class, () -> StorageHintConfig.load(file));
            StorageHintConfig.Default.save(file);

            assertArrayEquals(broken, Files.readAllBytes(folder.resolve("config.json.bak")));
        }
    }

    @Test
    @DisplayName("Saving leaves only the config file")
    void onlyConfigFile() throws IOException {
        Path file = folder.resolve("config.json");
        StorageHintConfig.Default.save(file);
        StorageHintConfig.Default.withViewAll(true).save(file);

        assertTrue(StorageHintConfig.load(file).viewAll());
        try (Stream<Path> files = Files.list(folder)) {
            assertEquals(List.of(file), files.toList());
        }
    }

    @Test
    @DisplayName("Failed save keeps the previous config")
    void failedSave() throws IOException {
        Path file = folder.resolve("config.json");
        StorageHintConfig.Default.save(file);
        Files.createDirectory(folder.resolve("config.json.tmp"));

        assertThrows(IOException.class, () -> StorageHintConfig.Default.withViewAll(true).save(file));
        assertEquals(StorageHintConfig.Default, StorageHintConfig.load(file));
    }
}
