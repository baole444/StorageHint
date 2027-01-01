package io.github.storagehint.client.highlight;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class SkyBlockItemsTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        HolderLookup.Provider registries = VanillaRegistries.createWorldLookup();
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(registries).forEach(DataComponentInitializers.PendingComponents::apply);
    }

    @Test
    @DisplayName("Every bundled item becomes a stack with its ID")
    void bundledStacks() {
        SkyBlockItems list = SkyBlockItems.bundled();

        assertTrue(list.items.size() > 8000);
        assertEquals(list.items.size(), list.items.stream().map(SkyBlockItem::id).distinct().count());
        for (SkyBlockItem item : list.items) {
            ItemStack stack = item.createStack(_ -> true);
            assertEquals(item.id(), list.id(stack));
            assertFalse(stack.getItem() == Items.PAPER && !item.item().equals("minecraft:paper"), item.id());
            assertFalse(stack.getHoverName().getString().isBlank(), item.id());
        }
    }

    @Test
    @DisplayName("Only the ordinary version of an item is plain")
    void plainItems() {
        Map<String, SkyBlockItem> items = SkyBlockItems.bundled().items.stream().collect(Collectors.toMap(SkyBlockItem::id, Function.identity()));

        assertTrue(items.get("DIAMOND").plain());
        assertFalse(items.get("ENCHANTED_DIAMOND").plain());
        assertFalse(items.get("HYPERION").plain());
    }

    @Test
    @DisplayName("Attribute shard is recognised by its name")
    void shardName() {
        SkyBlockItems list = new SkyBlockItems(List.of(new SkyBlockItem("ATTRIBUTE_SHARD_ALMIGHTY;1", "§6Molthorn Shard", "minecraft:player_head", null, null, null, false, false)));

        assertEquals("ATTRIBUTE_SHARD_ALMIGHTY;1", list.id(shard("Molthorn Shard")));
        assertEquals("ATTRIBUTE_SHARD_ALMIGHTY;1", list.id(shard("§6Molthorn Shard")));
        assertEquals("ATTRIBUTE_SHARD", list.id(shard("New Shard")));
        assertNull(list.id(new ItemStack(Items.DIAMOND)));
    }

    @Test
    @DisplayName("Model that is not loaded is left out")
    void missingModel() {
        SkyBlockItem item = new SkyBlockItem("HYPERION", "§6Hyperion", "minecraft:iron_sword", "hypixel_skyblock:item/hyperion", null, null, false, false);

        assertEquals("hypixel_skyblock:item/hyperion", String.valueOf(item.createStack(_ -> true).get(DataComponents.ITEM_MODEL)));
        assertEquals("minecraft:iron_sword", String.valueOf(item.createStack(_ -> false).get(DataComponents.ITEM_MODEL)));
    }

    @Test
    @DisplayName("Item list survives writing and reading")
    void roundTrip() throws IOException {
        SkyBlockItem item = new SkyBlockItem("A;1", "§6A \"quoted\" name", "minecraft:stone", "a:b", "abc", 0x123456, true, false);
        String written = new SkyBlockItems(List.of(item, item)).write("here");

        assertEquals(List.of(item, item), SkyBlockItems.read(new StringReader(written)).items);
    }

    @Test
    @DisplayName("Unknown item list layout is refused")
    void unknownLayout() {
        for (String content : List.of("", "{}", "{ broken", "{\"version\":2,\"items\":[]}")) {
            assertThrows(IOException.class, () -> SkyBlockItems.read(new StringReader(content)), content);
        }
    }

    @Test
    @DisplayName("Converter names books and pets and reads textures")
    void converter() {
        String texture = Base64.getEncoder().encodeToString("{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/abc1\"}}}".getBytes(StandardCharsets.UTF_8));
        Map<String, String> files = Map.of(
                "items", "[" + stack("minecraft:diamond", "{id:\"DIAMOND\"}", "§fDiamond", "") + "," + stack("minecraft:diamond", "{id:\"ENCHANTED_DIAMOND\"}", "§aEnchanted Diamond", ",\"minecraft:enchantment_glint_override\":true") + "]",
                "pets", "{\"BAT\":{\"tiers\":{\"RARE\":{\"item\":" + stack("minecraft:player_head", "{id:\"PET\",petInfo:\"{\\\"type\\\":\\\"BAT\\\",\\\"tier\\\":\\\"RARE\\\"}\"}", "§7[Lvl {LVL}] §9Bat",
                        ",\"minecraft:profile\":{\"properties\":[{\"name\":\"textures\",\"value\":\"" + texture.replace("=", "") + "=" + texture + "\"}]}") + "}}}}",
                "enchantments", "{\"SHARPNESS\":{\"name\":\"Sharpness\",\"isUltimate\":false,\"levels\":[{\"literal_level\":\"V\",\"item\":" + stack("minecraft:enchanted_book", "{id:\"ENCHANTED_BOOK\",enchantments:{sharpness:5}}", "Enchanted Book", "") + "}]}}",
                "attributes", "[]",
                "runes", "{}",
                "potions", "{}"
        );
        List<SkyBlockItem> items = new ItemListConverter(Map.of("item.minecraft.diamond", "Diamond")).convert(name -> parse(files.get(name))).items;

        assertEquals(List.of("DIAMOND", "ENCHANTED_DIAMOND", "BAT;2", "SHARPNESS;5"), items.stream().map(SkyBlockItem::id).toList());
        assertEquals(List.of(true, false, false, false), items.stream().map(SkyBlockItem::plain).toList());
        assertEquals("§7§9Bat", items.get(2).name());
        assertEquals("abc1", items.get(2).skin());
        assertEquals("§9Sharpness V", items.get(3).name());
    }

    @Test
    @DisplayName("Converter refuses an unexpected layout")
    void converterLayout() {
        assertThrows(IllegalArgumentException.class, () -> new ItemListConverter(Map.of()).convert(_ -> parse("{}")));
    }

    private static JsonElement parse(String json) {
        return JsonParser.parseString(json);
    }

    private static String stack(String item, String data, String name, String more) {
        return "{\"id\":\"" + item + "\",\"components\":{\"minecraft:custom_data\":" + data + ",\"minecraft:custom_name\":{\"text\":\"" + name + "\"}" + more + "}}";
    }

    private static ItemStack shard(String name) {
        CompoundTag data = new CompoundTag();
        data.putString("id", "ATTRIBUTE_SHARD");
        ItemStack stack = new ItemStack(Items.PRISMARINE_SHARD);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }
}
