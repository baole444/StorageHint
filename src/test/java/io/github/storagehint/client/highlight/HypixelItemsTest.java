package io.github.storagehint.client.highlight;

import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * All answers are made up. They follow the documented layout of Hypixel's list.
 */
class HypixelItemsTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    @DisplayName("Listed and shared IDs are skipped")
    void skipped() throws RequestException {
        HypixelItems items = read("{'id':'KNOWN','material':'STONE','name':'Known'},{'id':'PET','material':'SKULL_ITEM','name':'Pet'},{'id':'NEW:2','material':'STONE','name':'New'}");

        assertEquals(3, items.total());
        assertEquals(List.of("NEW-2"), items.missing().stream().map(SkyBlockItem::id).toList());
        assertEquals(List.of(), items.failed());
    }

    @Test
    @DisplayName("Item keeps its look")
    void look() throws RequestException {
        String skin = Base64.getEncoder().encodeToString("{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/abc1\"}}}".getBytes(StandardCharsets.UTF_8));
        List<SkyBlockItem> items = read(
                "{'id':'A','material':'SKULL_ITEM','durability':3,'name':'Head','tier':'EPIC','skin':{'value':'" + skin + "','signature':'x'}},"
                        + "{'id':'B','material':'LEATHER_BOOTS','name':'%%red%%Boots','tier':'RARE','color':'1,2,255','glowing':true},"
                        + "{'id':'C','material':'STICK','name':'Wand','item_model':'pack:wand'}"
        ).missing();

        assertEquals(List.of(
                new SkyBlockItem("A", "§5Head", "minecraft:player_head", null, "abc1", null, false, false),
                new SkyBlockItem("B", "§9§cBoots", "minecraft:leather_boots", null, null, 0x0102FF, true, false),
                new SkyBlockItem("C", "§fWand", "minecraft:stick", "pack:wand", null, null, false, false)
        ), items);
    }

    @Test
    @DisplayName("Item that cannot be converted becomes paper")
    void failed() throws RequestException {
        HypixelItems items = read("{'id':'A','material':'NO_SUCH_THING','name':'Odd'},{'id':'B','material':'not an id!','name':'Odd'},{'id':'C'},{'id':'D','material':'STONE','skin':{'value':'?'},'color':'red'}");

        assertEquals(List.of("A", "B", "C", "D"), items.failed());
        assertEquals(List.of("minecraft:paper", "minecraft:paper", "minecraft:paper", "minecraft:stone"), items.missing().stream().map(SkyBlockItem::item).toList());
        assertEquals("§fC", items.missing().get(2).name());
    }

    @Test
    @DisplayName("Incomplete answer is refused")
    void refused() {
        for (String answer : List.of("", "[]", "{}", "{ broken", "{\"success\":false,\"items\":[{\"id\":\"A\"}]}", "{\"success\":true,\"items\":[]}", "{\"success\":true,\"items\":[{\"name\":\"A\"}]}", "{\"success\":true,\"items\":[{\"id\":\"A\",\"durability\":\"x\"}]}", "{\"success\":true,\"items\":{}}")) {
            RequestException error = assertThrows(RequestException.class, () -> HypixelItems.read(answer.getBytes(StandardCharsets.UTF_8), _ -> false), answer);
            assertEquals("Content", error.getMessage());
        }
    }

    @Test
    @DisplayName("Old material names give today's items")
    void oldNames() {
        OldItems items = new OldItems();
        Map<String, String> expected = Map.ofEntries(
                Map.entry("INK_SACK:4", "lapis_lazuli"), Map.entry("WOOD:5", "dark_oak_planks"), Map.entry("WOOL:14", "red_wool"), Map.entry("STAINED_GLASS_PANE:15", "black_stained_glass_pane"),
                Map.entry("MELON:0", "melon_slice"), Map.entry("MELON_BLOCK:0", "melon"), Map.entry("RAW_FISH:3", "pufferfish"), Map.entry("LOG_2:1", "dark_oak_log"),
                Map.entry("GOLD_HELMET:0", "golden_helmet"), Map.entry("WOOD_SPADE:0", "wooden_shovel"), Map.entry("GOLD_SWORD:9", "golden_sword"), Map.entry("MONSTER_EGG:90", "pig_spawn_egg"),
                Map.entry("BRICK:0", "bricks"), Map.entry("CLAY_BRICK:0", "brick"), Map.entry("SKULL_ITEM:1", "wither_skeleton_skull"), Map.entry("SNOW_BLOCK:0", "snow_block"),
                Map.entry("SAPLING:3", "jungle_sapling"), Map.entry("DOUBLE_PLANT:0", "sunflower"), Map.entry("POTION:16385", "splash_potion"), Map.entry("GREEN_RECORD:0", "music_disc_cat"),
                Map.entry("WIND_CHARGE:0", "wind_charge"), Map.entry("PLAYER_HEAD:0", "player_head"), Map.entry("NETHER_STALK:0", "nether_wart"), Map.entry("SUGAR_CANE:0", "sugar_cane")
        );
        expected.forEach((old, now) -> {
            String[] parts = old.split(":");
            assertEquals("minecraft:" + now, items.find(parts[0], Integer.parseInt(parts[1])), old);
        });
    }

    @Test
    @DisplayName("Every renamed material gives an item")
    void renamedMaterials() {
        OldItems items = new OldItems();
        for (String material : OldItems.Names.keySet()) {
            String item = items.find(material, 0);
            assertNotNull(item, material);
            assertTrue(BuiltInRegistries.ITEM.containsKey(Identifier.parse(item)), material);
        }
    }

    private static HypixelItems read(String items) throws RequestException {
        return HypixelItems.read(("{'success':true,'lastUpdated':1,'items':[" + items + "]}").replace('\'', '"').getBytes(StandardCharsets.UTF_8), "KNOWN"::equals);
    }
}
