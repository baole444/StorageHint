package io.github.storagehint.client.highlight;

import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HighlightListTest {
    private static HolderLookup.Provider registries;

    @TempDir
    Path folder;

    private final HighlightList list = new HighlightList();

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        registries = VanillaRegistries.createWorldLookup();
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(registries).forEach(DataComponentInitializers.PendingComponents::apply);
    }

    @Test
    @DisplayName("Newest highlight comes first")
    void order() {
        list.add("A", new ItemStack(Items.STONE));
        list.add("B", new ItemStack(Items.DIRT));

        assertEquals(List.of("B", "A"), ids());
    }

    @Test
    @DisplayName("Highlight is added only once")
    void addTwice() {
        assertTrue(list.add("A", new ItemStack(Items.STONE)));
        list.recolour("A", 0x123456);
        int revision = list.revision();

        assertFalse(list.add("A", new ItemStack(Items.DIRT)));
        assertEquals(0x123456, list.entries().getFirst().colour());
        assertEquals(revision, list.revision());
    }

    @Test
    @DisplayName("Full list takes no more highlights")
    void full() {
        for (int i = 0; i < HighlightList.MaxEntries; i++) assertTrue(list.add("ITEM_" + i, new ItemStack(Items.STONE)));

        assertFalse(list.add("ONE_MORE", new ItemStack(Items.STONE)));
    }

    @Test
    @DisplayName("Removing and clearing change the revision")
    void removal() {
        list.add("A", new ItemStack(Items.STONE));
        list.add("B", new ItemStack(Items.STONE));
        int before = list.revision();
        list.remove("A");
        int after = list.revision();
        list.clear();

        assertNotEquals(before, after);
        assertNotEquals(after, list.revision());
        assertTrue(list.isEmpty());
    }

    @Test
    @DisplayName("SkyBlock ID counts before the Minecraft item")
    void precedence() {
        ItemStack diamond = new ItemStack(Items.DIAMOND);
        list.add("minecraft:diamond", diamond);
        list.add("ENCHANTED_DIAMOND", diamond);

        assertEquals("ENCHANTED_DIAMOND", find("ENCHANTED_DIAMOND", diamond));
        assertEquals("minecraft:diamond", find("DIAMOND", diamond));
        assertNull(list.find("EMERALD", new ItemStack(Items.EMERALD)));
    }

    @Test
    @DisplayName("List survives saving and loading")
    void roundTrip() throws IOException {
        ItemStack sword = new ItemStack(Items.IRON_SWORD, 1);
        sword.set(DataComponents.CUSTOM_NAME, Component.literal("Hyperion"));
        sword.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Gear Score"))));
        list.add("HYPERION", sword);
        list.add("minecraft:diamond", new ItemStack(Items.DIAMOND, 12));
        list.recolour("HYPERION", 0x0000AB);
        Path file = folder.resolve("new/highlights.json");
        list.save(file, registries);

        HighlightList loaded = new HighlightList();
        loaded.load(file, registries);

        assertEquals(List.of("minecraft:diamond", "HYPERION"), loaded.entries().stream().map(HighlightEntry::id).toList());
        HighlightEntry entry = loaded.entries().getLast();
        assertEquals(0x0000AB, entry.colour());
        assertEquals("Hyperion", entry.name().getString());
        assertFalse(entry.icon().hasNonDefault(DataComponents.LORE), "Descriptions are not saved");
        assertEquals(1, loaded.entries().getFirst().icon().getCount());
    }

    @Test
    @DisplayName("Missing highlight file gives an empty list")
    void missingFile() throws IOException {
        list.add("A", new ItemStack(Items.STONE));
        list.load(folder.resolve("none.json"), registries);

        assertTrue(list.isEmpty());
    }

    @Test
    @DisplayName("Unreadable highlight file is backed up")
    void brokenFile() throws IOException {
        Path file = folder.resolve("highlights.json");
        for (String content : List.of("{ not json", "[]", "{\"entries\":[{\"id\":\"A\"}]}", "{\"entries\":[{\"id\":\"A\",\"colour\":\"red\"}]}", "{\"entries\":[{\"id\":\"A\",\"colour\":\"#1000000\"}]}")) {
            Files.writeString(file, content);

            assertThrows(IOException.class, () -> list.load(file, registries), content);
            assertTrue(list.isEmpty(), content);
            assertEquals(content, Files.readString(folder.resolve("highlights.json.bak")));
        }
    }

    @Test
    @DisplayName("Highlight with an unknown icon is kept")
    void unknownIcon() throws IOException {
        Path file = folder.resolve("highlights.json");
        Files.writeString(file, "{\"entries\":[{\"id\":\"A\",\"colour\":\"#FF0000\",\"icon\":{\"id\":\"minecraft:gone\"}}]}");
        list.load(file, registries);

        assertEquals(List.of("A"), ids());
        assertEquals("A", list.entries().getFirst().name().getString());
    }

    private List<String> ids() {
        return list.entries().stream().map(HighlightEntry::id).toList();
    }

    private String find(String id, ItemStack stack) {
        HighlightEntry entry = list.find(id, stack);
        return entry == null ? null : entry.id();
    }
}
