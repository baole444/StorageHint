package io.github.storagehint.client.highlight;

import io.github.storagehint.client.storage.PageSnapshot;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SuppressWarnings("DataFlowIssue") // A missing result fails the test anyway.
class SavedHighlightsTest {
    private final HighlightList list = new HighlightList();
    private SkyBlockItems items = new SkyBlockItems(List.of());
    private final SavedHighlights saved = new SavedHighlights(list, () -> items);

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        HolderLookup.Provider registries = VanillaRegistries.createWorldLookup();
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(registries).forEach(DataComponentInitializers.PendingComponents::apply);
    }

    @Test
    @DisplayName("First highlighted item in page order counts")
    void first() {
        PageSnapshot tools = new PageSnapshot(List.of(ItemStack.EMPTY, item(Items.STICK, "WAND"), item(Items.IRON_SWORD, "SWORD"), item(Items.DIAMOND, "GEM")));
        PageSnapshot gems = new PageSnapshot(List.of(item(Items.DIAMOND, "GEM")));
        assertNull(saved.first(List.of(tools, gems)));

        list.add("GEM", item(Items.DIAMOND, "GEM"));
        assertEquals("GEM", saved.first(List.of(tools)).id());
        list.add("SWORD", item(Items.IRON_SWORD, "SWORD"));
        assertEquals("SWORD", saved.first(List.of(tools, gems)).id());
        assertEquals("GEM", saved.first(List.of(gems, tools)).id());

        list.remove("SWORD");
        assertEquals("GEM", saved.first(List.of(tools)).id());
        assertNull(saved.first(List.of()));
    }

    @Test
    @DisplayName("Saved item matches like one in a slot")
    void matching() {
        ItemStack gem = item(Items.DIAMOND, "GEM");
        list.add("minecraft:diamond", new ItemStack(Items.DIAMOND));
        assertEquals("minecraft:diamond", saved.find(gem).id());
        list.add("GEM", gem);
        assertEquals("GEM", saved.find(gem).id());
        assertNull(saved.find(new ItemStack(Items.DIAMOND)), "an item without a SkyBlock ID is a button");
        assertNull(saved.find(ItemStack.EMPTY));
    }

    @Test
    @DisplayName("New item list is used for shards at once")
    void newItems() {
        ItemStack shard = item(Items.PRISMARINE_SHARD, SkyBlockId.Shard);
        shard.set(DataComponents.CUSTOM_NAME, Component.literal("Made-up Shard"));
        list.add(SkyBlockId.Shard + "_MADE_UP;1", shard);
        assertNull(saved.find(shard));

        items = new SkyBlockItems(List.of(new SkyBlockItem(SkyBlockId.Shard + "_MADE_UP;1", "§fMade-up Shard", "minecraft:prismarine_shard", null, null, null, false, false)));
        assertNotNull(saved.find(shard));
    }

    private static ItemStack item(Item item, String id) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", id);
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }
}
