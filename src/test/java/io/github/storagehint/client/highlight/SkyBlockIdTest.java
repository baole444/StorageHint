package io.github.storagehint.client.highlight;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.nbt.TagParser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class SkyBlockIdTest {
    private static final Map<String, String> Expected = Map.ofEntries(
            Map.entry("{id:'HYPERION'}", "HYPERION"),
            Map.entry("{id:'INK_SACK:3'}", "INK_SACK-3"),
            Map.entry("{id:'SHARPNESS;5',enchantments:{sharpness:5}}", "SHARPNESS;5"),
            Map.entry("{id:'ENCHANTED_BOOK',enchantments:{sharpness:5}}", "SHARPNESS;5"),
            Map.entry("{id:'ENCHANTED_BOOK',enchantments:{sharpness:5,looting:3}}", "ENCHANTED_BOOK"),
            Map.entry("{id:'RUNE',runes:{ZOMBIE_SLAYER:2}}", "ZOMBIE_SLAYER_RUNE;2"),
            Map.entry("{id:'UNIQUE_RUNE',runes:{ANTLERS:3}}", "ANTLERS_RUNE;3"),
            Map.entry("{id:'POTION',potion:'speed',potion_level:1}", "POTION_SPEED;1"),
            Map.entry("{id:'POTION'}", "POTION"),
            Map.entry("{id:'ATTRIBUTE_SHARD',attributes:{almighty:1}}", "ATTRIBUTE_SHARD_ALMIGHTY;1"),
            Map.entry("{id:'ATTRIBUTE_SHARD'}", "ATTRIBUTE_SHARD"),
            Map.entry("{id:'PET',petInfo:'{\"type\":\"BAT\",\"tier\":\"LEGENDARY\",\"exp\":12.5}'}", "BAT;4")
    );

    @Test
    @DisplayName("SkyBlock ID tells similar items apart")
    void similarItems() throws CommandSyntaxException {
        for (Map.Entry<String, String> entry : Expected.entrySet()) assertEquals(entry.getValue(), id(entry.getKey()), entry.getKey());
    }

    @Test
    @DisplayName("Pet with unreadable details keeps its ID")
    void unreadablePet() throws CommandSyntaxException {
        for (String info : List.of("", "{ broken", "[]", "{\"type\":\"BAT\"}", "{\"type\":\"BAT\",\"tier\":\"UNHEARD_OF\"}", "{\"type\":[],\"tier\":\"RARE\"}")) {
            assertEquals("PET", id("{id:'PET',petInfo:'" + info + "'}"), info);
        }
        assertEquals("PET", id("{id:'PET'}"));
    }

    @Test
    @DisplayName("Item without an ID is not a SkyBlock item")
    void noId() throws CommandSyntaxException {
        assertNull(id("{}"));
        assertNull(id("{id:5}"));
    }

    private static String id(String data) throws CommandSyntaxException {
        return SkyBlockId.of(TagParser.parseCompoundFully(data));
    }
}
