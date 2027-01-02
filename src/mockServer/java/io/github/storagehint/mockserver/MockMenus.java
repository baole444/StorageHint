package io.github.storagehint.mockserver;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.util.List;

/**
 * Builds menus with the titles and layout of the SkyBlock storage menus.
 */
final class MockMenus {
    private static final int Size = 54;
    private static final int Columns = 9;
    private static final int EnderChests = 9;
    private static final int Backpacks = 18;
    private static final int FirstBackpackSlot = 27;
    private static final int Unlocked = 3;
    private static final int RiftPages = 2;
    private static final int RiftStorageSlot = 24;

    private MockMenus() {}

    static void openStorage(ServerPlayer player) {
        SimpleContainer slots = withButtons();
        for (int page = 1; page <= EnderChests; page++) {
            Item icon = page <= Unlocked ? Items.ENDER_CHEST : Items.STAINED_GLASS_PANE.red();
            slots.setItem(Columns + page - 1, named(icon, "Ender Chest Page " + page, ChatFormatting.GREEN));
        }
        for (int page = 1; page <= Backpacks; page++) {
            Item icon = page <= Unlocked ? Items.CHEST : Items.STAINED_GLASS_PANE.brown();
            slots.setItem(FirstBackpackSlot + page - 1, named(icon, "Backpack Slot " + page, ChatFormatting.GREEN));
        }
        open(player, "Storage", slots);
    }

    static void openEnderChest(ServerPlayer player, int page) {
        open(player, "Ender Chest (" + page + "/" + EnderChests + ")", withItems(page));
    }

    static void openBackpack(ServerPlayer player, int page) {
        open(player, "Jumbo Backpack (Slot #" + page + ")", withItems(page));
    }

    static void openSkyBlockMenu(ServerPlayer player) {
        SimpleContainer slots = new SimpleContainer(Size);
        for (int slot = 0; slot < Size; slot++) slots.setItem(slot, named(Items.STAINED_GLASS_PANE.black(), " ", ChatFormatting.WHITE));
        ItemStack entry = named(Items.ENDER_CHEST, "Rift Storage", ChatFormatting.GREEN);
        entry.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal("Store items here, it's free real").withStyle(ChatFormatting.GRAY),
                Component.literal("estate!").withStyle(ChatFormatting.GRAY),
                Component.empty(),
                Component.literal("Click to view!").withStyle(ChatFormatting.YELLOW)
        )));
        slots.setItem(RiftStorageSlot, entry);
        open(player, "SkyBlock Menu", slots);
    }

    /**
     * Opens Rift Storage as it looks with a single page.
     */
    static void openRiftStorage(ServerPlayer player) {
        open(player, "Rift Storage", withItems(1));
    }

    static void openRiftStorage(ServerPlayer player, int page) {
        open(player, "Rift Storage (" + page + "/" + RiftPages + ")", withItems(page));
    }

    /**
     * Opens Jerry's list of SkyBlock versions. Only the first one is real.
     */
    static void openPatchNotes(ServerPlayer player) {
        SimpleContainer slots = new SimpleContainer(Size);
        for (int slot = 0; slot < Size; slot++) slots.setItem(slot, named(Items.STAINED_GLASS_PANE.black(), " ", ChatFormatting.WHITE));
        List<String> versions = List.of("0.28", "0.27.1", "0.9");
        for (int i = 0; i < versions.size(); i++) slots.setItem(Columns + 1 + i, named(Items.DIAMOND_PICKAXE, "SkyBlock v" + versions.get(i), ChatFormatting.GREEN));
        open(player, "Patch Notes", slots);
    }

    private static void open(ServerPlayer player, String title, SimpleContainer slots) {
        player.openMenu(new SimpleMenuProvider((id, inventory, _) -> ChestMenu.sixRows(id, inventory, slots), Component.literal(title)));
    }

    private static SimpleContainer withItems(int page) {
        SimpleContainer slots = withButtons();
        slots.setItem(Columns, skyBlockItem(Items.IRON_SWORD, "Hyperion", "HYPERION"));
        slots.setItem(Columns + 1, new ItemStack(Items.DIAMOND, page));
        slots.setItem(Size - 1, new ItemStack(Items.ENDER_PEARL, 16));
        return slots;
    }

    private static SimpleContainer withButtons() {
        SimpleContainer slots = new SimpleContainer(Size);
        for (int slot = 0; slot < Columns; slot++) slots.setItem(slot, named(Items.STAINED_GLASS_PANE.black(), " ", ChatFormatting.WHITE));

        slots.setItem(0, named(Items.ARROW, "Go Back", ChatFormatting.GREEN));
        return slots;
    }

    private static ItemStack skyBlockItem(Item item, String name, String id) {
        ItemStack stack = named(item, name, ChatFormatting.GOLD);
        stack.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Gear Score: 615").withStyle(ChatFormatting.GRAY))));
        CompoundTag data = new CompoundTag();
        data.putString("id", id);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        return stack;
    }

    private static ItemStack named(Item item, String name, ChatFormatting color) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name).withStyle(style -> style.withColor(color).withItalic(false)));
        return stack;
    }
}
