package io.github.storagehint.client.highlight;

import com.mojang.serialization.Dynamic;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds the Minecraft item behind a material name of Minecraft 1.8 servers, such as {@code SKULL_ITEM}.
 */
final class OldItems {
    /**
     * The data version of worlds older than Minecraft 1.9.
     */
    private static final int OldVersion = 99;
    private static final int MaxDamage = Short.MAX_VALUE;
    private static final Pattern ToolMaterial = Pattern.compile("(WOOD|GOLD)_(SWORD|SPADE|PICKAXE|AXE|HOE|HELMET|CHESTPLATE|LEGGINGS|BOOTS)");
    /**
     * The materials whose name differs from the Minecraft ID of that time by more than upper case.
     */
    static final Map<String, String> Names = names("""
            WOOD planks
            BED_BLOCK bed
            POWERED_RAIL golden_rail
            PISTON_STICKY_BASE sticky_piston
            PISTON_BASE piston
            LONG_GRASS tallgrass
            DEAD_BUSH deadbush
            RED_ROSE red_flower
            DOUBLE_STEP stone_slab
            STEP stone_slab
            BRICK brick_block
            WOOD_STAIRS oak_stairs
            WORKBENCH crafting_table
            SOIL farmland
            BURNING_FURNACE furnace
            SIGN_POST sign
            WALL_SIGN sign
            RAILS rail
            COBBLESTONE_STAIRS stone_stairs
            STONE_PLATE stone_pressure_plate
            WOOD_PLATE wooden_pressure_plate
            GOLD_PLATE light_weighted_pressure_plate
            IRON_PLATE heavy_weighted_pressure_plate
            IRON_DOOR_BLOCK iron_door
            WOOD_DOOR wooden_door
            GLOWING_REDSTONE_ORE redstone_ore
            REDSTONE_TORCH_OFF redstone_torch
            REDSTONE_TORCH_ON redstone_torch
            SNOW snow_layer
            SNOW_BLOCK snow
            SUGAR_CANE_BLOCK reeds
            SUGAR_CANE reeds
            JACK_O_LANTERN lit_pumpkin
            CAKE_BLOCK cake
            DIODE_BLOCK_OFF repeater
            DIODE_BLOCK_ON repeater
            DIODE repeater
            TRAP_DOOR trapdoor
            MONSTER_EGGS monster_egg
            MONSTER_EGG spawn_egg
            SMOOTH_BRICK stonebrick
            SMOOTH_STAIRS stone_brick_stairs
            HUGE_MUSHROOM_1 brown_mushroom_block
            HUGE_MUSHROOM_2 red_mushroom_block
            IRON_FENCE iron_bars
            THIN_GLASS glass_pane
            MYCEL mycelium
            WATER_LILY waterlily
            NETHER_FENCE nether_brick_fence
            NETHER_BRICK_ITEM netherbrick
            NETHER_WARTS nether_wart
            NETHER_STALK nether_wart
            ENCHANTMENT_TABLE enchanting_table
            ENDER_PORTAL_FRAME end_portal_frame
            ENDER_STONE end_stone
            REDSTONE_LAMP_OFF redstone_lamp
            REDSTONE_LAMP_ON redstone_lamp
            WOOD_DOUBLE_STEP wooden_slab
            WOOD_STEP wooden_slab
            SPRUCE_WOOD_STAIRS spruce_stairs
            BIRCH_WOOD_STAIRS birch_stairs
            JUNGLE_WOOD_STAIRS jungle_stairs
            COMMAND command_block
            COMMAND_MINECART command_block_minecart
            COBBLE_WALL cobblestone_wall
            WOOD_BUTTON wooden_button
            REDSTONE_COMPARATOR comparator
            REDSTONE_COMPARATOR_OFF comparator
            REDSTONE_COMPARATOR_ON comparator
            STAINED_CLAY stained_hardened_clay
            HARD_CLAY hardened_clay
            LEAVES_2 leaves2
            LOG_2 log2
            SLIME_BLOCK slime
            NOTE_BLOCK noteblock
            IRON_SPADE iron_shovel
            STONE_SPADE stone_shovel
            DIAMOND_SPADE diamond_shovel
            MUSHROOM_SOUP mushroom_stew
            SULPHUR gunpowder
            SEEDS wheat_seeds
            PORK porkchop
            GRILLED_PORK cooked_porkchop
            STORAGE_MINECART chest_minecart
            POWERED_MINECART furnace_minecart
            EXPLOSIVE_MINECART tnt_minecart
            SNOW_BALL snowball
            CLAY_BRICK brick
            WATCH clock
            RAW_FISH fish
            RAW_BEEF beef
            RAW_CHICKEN chicken
            INK_SACK dye
            MAP filled_map
            EMPTY_MAP map
            EYE_OF_ENDER ender_eye
            EXP_BOTTLE experience_bottle
            FIREBALL fire_charge
            BOOK_AND_QUILL writable_book
            CARROT_ITEM carrot
            POTATO_ITEM potato
            CARROT_STICK carrot_on_a_stick
            SKULL_ITEM skull
            FIREWORK fireworks
            LEASH lead
            BREWING_STAND_ITEM brewing_stand
            CAULDRON_ITEM cauldron
            FLOWER_POT_ITEM flower_pot
            IRON_BARDING iron_horse_armor
            GOLD_BARDING golden_horse_armor
            DIAMOND_BARDING diamond_horse_armor
            SPRUCE_DOOR_ITEM spruce_door
            BIRCH_DOOR_ITEM birch_door
            JUNGLE_DOOR_ITEM jungle_door
            ACACIA_DOOR_ITEM acacia_door
            DARK_OAK_DOOR_ITEM dark_oak_door
            GOLD_RECORD record_13
            GREEN_RECORD record_cat
            RECORD_3 record_blocks
            RECORD_4 record_chirp
            RECORD_5 record_far
            RECORD_6 record_mall
            RECORD_7 record_mellohi
            RECORD_8 record_stal
            RECORD_9 record_strad
            RECORD_10 record_ward
            RECORD_12 record_wait
            """);

    private final Map<String, String> found = new HashMap<>();

    /**
     * Finds the item.
     * @param material the name of the material, which can also be the name of a newer item
     * @param damage the damage value, which chose between the variants of an item
     * @return the Minecraft ID of the item, or {@code null} if this version of the game does not have it
     */
    @Nullable String find(String material, int damage) {
        String id = found.computeIfAbsent(material + ":" + damage, _ -> convert(material, damage));
        return id.isEmpty() ? null : id;
    }

    /**
     * Minecraft converts items of old worlds itself, only the name of that time is needed.
     * @apiNote Without details, splash potions are not told apart from others.
     */
    private static String convert(String material, int damage) {
        Identifier old = Identifier.tryParse(oldId(material));
        if (old == null) return "";
        CompoundTag stack = new CompoundTag();
        stack.putString("id", old.toString());
        stack.putByte("Count", (byte) 1);
        stack.putShort("Damage", (short) Math.clamp(damage, 0, MaxDamage));
        stack.put("tag", new CompoundTag());
        Dynamic<Tag> converted = DataFixers.getDataFixer().update(References.ITEM_STACK, new Dynamic<>(NbtOps.INSTANCE, stack), OldVersion, SharedConstants.getCurrentVersion().dataVersion().version());
        Identifier id = Identifier.tryParse(converted.get("id").asString(""));
        return id != null && BuiltInRegistries.ITEM.containsKey(id) ? id.toString() : "";
    }

    private static String oldId(String material) {
        String name = Names.get(material);
        if (name != null) return name;
        Matcher tool = ToolMaterial.matcher(material);
        return (tool.matches() ? tool.group(1) + "EN_" + tool.group(2).replace("SPADE", "SHOVEL") : material).toLowerCase(Locale.ROOT);
    }

    private static Map<String, String> names(String table) {
        Map<String, String> names = new HashMap<>();
        table.lines().map(line -> line.split(" ")).forEach(line -> names.put(line[0], line[1]));
        return Map.copyOf(names);
    }
}
