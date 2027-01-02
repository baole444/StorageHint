package io.github.storagehint.client.highlight;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The repository is made up.
 */
class ItemRepositoryTest {
    static final String Address = "https://example.com/data/1_2";
    private static final Map<String, String> Files = Map.of(
            "items", "[{\"id\":\"minecraft:stick\",\"components\":{\"minecraft:custom_data\":{\"id\":\"WAND\"},\"minecraft:custom_name\":{\"text\":\"Wand\"}}}]",
            "pets", "{}",
            "enchantments", "{}",
            "attributes", "[]",
            "runes", "{}",
            "potions", "{}"
    );

    private final FakeWeb web = new FakeWeb();

    @BeforeEach
    void fill() {
        fill(web);
    }

    @Test
    @DisplayName("Repository gives its items and checksums")
    void download() throws RequestException {
        SkyBlockItems list = download(Address, Map.of());

        assertNotNull(list);
        assertEquals(List.of("WAND"), list.items.stream().map(SkyBlockItem::id).toList());
        assertEquals(6, list.checksums.size());
        assertEquals(7, web.requested.size());
        assertNotNull(download(Address + "/", Map.of("items", "other")));
    }

    @Test
    @DisplayName("Unchanged checksums download nothing else")
    void unchanged() throws RequestException {
        SkyBlockItems list = download(Address, Map.of());
        assertNotNull(list);
        web.requested.clear();

        assertNull(download(Address, list.checksums));
        assertEquals(List.of("https://example.com/data/shas.json"), web.requested);
    }

    @Test
    @DisplayName("Copy without checksums is downloaded in full")
    void noChecksums() throws RequestException {
        web.files.remove("https://example.com/data/shas.json");
        SkyBlockItems list = download(Address, Map.of());

        assertNotNull(list);
        assertEquals(Map.of(), list.checksums);
        assertNotNull(download(Address, list.checksums), "missing checksums do not count as equal");
    }

    @Test
    @DisplayName("One bad file drops the whole download")
    void badFile() {
        web.files.put(Address + "/runes.min.json", "{} ");
        assertEquals("Checksum", assertThrows(RequestException.class, () -> download(Address, Map.of())).getMessage());

        web.files.remove("https://example.com/data/shas.json");
        for (String broken : List.of("", "{ broken", "{\"A\":[{}]}")) {
            web.files.put(Address + "/runes.min.json", broken);
            assertEquals("Content", assertThrows(RequestException.class, () -> download(Address, Map.of()), broken).getMessage());
        }

        web.files.put(Address + "/runes.min.json", "{}");
        web.files.put(Address + "/items.min.json", "[]");
        assertEquals("Content", assertThrows(RequestException.class, () -> download(Address, Map.of()), "no items at all").getMessage());

        web.files.remove(Address + "/runes.min.json");
        assertEquals(404, assertThrows(RequestException.class, () -> download(Address, Map.of())).status);
    }

    @Test
    @DisplayName("Only an https folder is an address by default")
    void addresses() {
        for (String valid : List.of(Address, Address + "/", " https://example.com ", "HTTPS://example.com/a")) assertTrue(ItemRepository.isAddress(valid, false), valid);
        for (String invalid : List.of("", "http://example.com/a", "example.com/a", "https://", "https:///a", "file:///c:/a", "https://a b", "https://me:secret@example.com", "https://example.com/?a=b", "https://example.com/#a")) {
            assertFalse(ItemRepository.isAddress(invalid, false), invalid);
            assertEquals(invalid.equals("http://example.com/a"), ItemRepository.isAddress(invalid, true), invalid);
        }
        assertTrue(ItemRepository.isAddress(Address, true));
    }

    static void fill(FakeWeb web) {
        Files.forEach((name, content) -> web.files.put(Address + "/" + name + ".min.json", content));
        String checksums = Files.entrySet().stream().map(file -> "\"" + file.getKey() + "\":\"" + checksum(file.getValue()) + "\"").collect(Collectors.joining(","));
        web.files.put("https://example.com/data/shas.json", "{\"1_2\":{" + checksums + ",\"mobs\":\"x\"}}");
    }

    private SkyBlockItems download(String address, Map<String, String> known) throws RequestException {
        return ItemRepository.download(address, false, known, web, new ItemListConverter(Map.of()));
    }

    private static String checksum(String content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(content.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }
}
