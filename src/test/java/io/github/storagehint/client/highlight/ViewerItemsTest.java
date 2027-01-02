package io.github.storagehint.client.highlight;

import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ViewerItemsTest {
    private static final SkyBlockItem Sword = item("SWORD", "Sword", "minecraft:iron_sword", false);
    private static final SkyBlockItem Wand = item("WAND", "Wand", "minecraft:stick", false);
    private static final SkyBlockItem Diamond = item("DIAMOND", "Diamond", "minecraft:diamond", true);

    private final ViewerItems items = new ViewerItems();
    /**
     * What the viewer lists.
     */
    private final List<ItemStack> listed = new ArrayList<>();

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        HolderLookup.Provider registries = VanillaRegistries.createWorldLookup();
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(registries).forEach(DataComponentInitializers.PendingComponents::apply);
    }

    @Test
    @DisplayName("Only new items are added later")
    void newItems() {
        update(Sword);
        assertEquals(List.of("SWORD"), ids());

        ViewerItems.Change change = update(Sword, Wand);
        assertEquals(1, change.added().size());
        assertEquals(List.of(), change.removed());
        assertEquals(List.of("SWORD", "WAND"), ids());

        change = update(Sword, Wand);
        assertEquals(List.of(), change.added());
        assertEquals(List.of(), change.removed());
    }

    @Test
    @DisplayName("Changed item replaces the old one")
    void changedItem() {
        update(Sword, Wand);
        update(item("SWORD", "Better Sword", "minecraft:diamond_sword", false), Wand);

        assertEquals(List.of("WAND", "SWORD"), ids());
        assertEquals("Better Sword", listed.getLast().getHoverName().getString());
    }

    @Test
    @DisplayName("Items of another mod are neither added nor removed")
    void otherMod() {
        ItemStack other = Sword.createStack(_ -> true);
        listed.add(other);
        update(Sword, Wand);
        assertEquals(List.of("SWORD", "WAND"), ids());

        update();
        assertEquals(List.of(other), listed);
    }

    @Test
    @DisplayName("Hidden Minecraft items come back")
    void twins() {
        ItemStack diamond = new ItemStack(Items.DIAMOND);
        ItemStack stick = new ItemStack(Items.STICK);
        listed.addAll(List.of(diamond, stick));
        update(Diamond, Wand);
        assertFalse(listed.contains(diamond));
        assertTrue(listed.contains(stick), "the wand does not look like a stick");

        update(Diamond);
        assertFalse(listed.contains(diamond), "it stays hidden");

        update(Wand);
        assertTrue(listed.contains(diamond));
        update();
        assertEquals(List.of(stick, diamond), listed);
    }

    @Test
    @DisplayName("Damaged Minecraft tool is hidden, returns repaired")
    void damagedTwin() {
        ItemStack damaged = new ItemStack(Items.IRON_SWORD);
        damaged.setDamageValue(187);
        listed.add(damaged);
        update(item("IRON_SWORD", "Iron Sword", "minecraft:iron_sword", true));
        assertFalse(listed.contains(damaged));

        update();
        assertEquals(1, listed.size());
        assertTrue(listed.getFirst().is(Items.IRON_SWORD));
        assertFalse(listed.getFirst().isDamaged());
    }

    private ViewerItems.Change update(SkyBlockItem... known) {
        ViewerItems.Change change = items.update(listed, new SkyBlockItems(Arrays.asList(known)), _ -> true);
        listed.removeAll(change.removed());
        listed.addAll(change.added());
        return change;
    }

    private List<String> ids() {
        SkyBlockItems list = new SkyBlockItems(List.of());
        return listed.stream().map(list::id).toList();
    }

    private static SkyBlockItem item(String id, String name, String item, boolean plain) {
        return new SkyBlockItem(id, name, item, null, null, null, false, plain);
    }
}
