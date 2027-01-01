package io.github.storagehint.client.highlight;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Makes a list of SkyBlock items from the files of the SkyblockAPI item repository.
 */
public final class ItemListConverter {
    /**
     * The names of the files that are needed, without their extension.
     */
    public static final List<String> Files = List.of("items", "pets", "enchantments", "attributes", "runes", "potions");

    private static final String PetLevel = "[Lvl {LVL}] ";

    private final Map<String, String> minecraftNames;
    private final Map<String, SkyBlockItem> items = new LinkedHashMap<>();

    /**
     * Creates a converter.
     * @param translations Minecraft's English texts, by translation key
     */
    public ItemListConverter(Map<String, String> translations) {
        this.minecraftNames = translations;
    }

    /**
     * Converts the files.
     * @param files gives the content of a file by its name, one of {@link #Files}
     * @return the items
     * @throws IllegalArgumentException if a file does not have the expected layout
     */
    public SkyBlockItems convert(Function<String, JsonElement> files) {
        items.clear();
        try {
            files.apply("items").getAsJsonArray().forEach(item -> add(item, null));
            for (JsonElement pet : values(files.apply("pets"))) {
                for (JsonElement tier : values(pet.getAsJsonObject().get("tiers"))) add(tier.getAsJsonObject().get("item"), null);
            }
            for (JsonElement enchantment : values(files.apply("enchantments"))) addBooks(enchantment.getAsJsonObject());
            files.apply("attributes").getAsJsonArray().forEach(shard -> add(shard.getAsJsonObject().get("itemStack"), null));
            for (JsonElement tiers : values(files.apply("runes"))) tiers.getAsJsonArray().forEach(rune -> add(rune.getAsJsonObject().get("item"), null));
            for (JsonElement potion : values(files.apply("potions"))) potion.getAsJsonObject().getAsJsonArray("levels").forEach(level -> add(level.getAsJsonObject().get("item"), null));
        } catch (NullPointerException | IllegalStateException | ClassCastException | UnsupportedOperationException e) {
            throw new IllegalArgumentException("Unexpected layout of the item repository", e);
        }
        return new SkyBlockItems(List.copyOf(items.values()));
    }

    /**
     * Every book is named "Enchanted Book" in the repository, which would make it impossible to search for one.
     */
    private void addBooks(JsonObject enchantment) {
        String style = enchantment.get("isUltimate").getAsBoolean() ? "§d§l" : "§9";
        for (JsonElement entry : enchantment.getAsJsonArray("levels")) {
            JsonObject level = entry.getAsJsonObject();
            add(level.get("item"), style + enchantment.get("name").getAsString() + " " + level.get("literal_level").getAsString());
        }
    }

    private void add(JsonElement stack, @Nullable String customName) {
        JsonObject components = stack.getAsJsonObject().getAsJsonObject("components");
        CompoundTag data = (CompoundTag) JsonOps.INSTANCE.convertTo(NbtOps.INSTANCE, components.get("minecraft:custom_data"));
        String id = SkyBlockId.of(data);
        if (id == null) throw new IllegalStateException("An item has no SkyBlock ID");

        String item = stack.getAsJsonObject().get("id").getAsString();
        String name = customName != null ? customName : components.getAsJsonObject("minecraft:custom_name").get("text").getAsString().replace(PetLevel, "");
        String model = text(components.get("minecraft:item_model"));
        if (item.equals(model)) model = null;
        boolean glint = components.has("minecraft:enchantment_glint_override");
        JsonElement colour = components.get("minecraft:dyed_color");
        boolean plain = model == null && !glint && isMinecraftName(item, SkyBlockItem.formatted(name).getString());
        items.putIfAbsent(id, new SkyBlockItem(id, name, item, model, skin(components), colour == null ? null : colour.getAsInt(), glint, plain));
    }

    private boolean isMinecraftName(String item, String name) {
        String key = item.replace(':', '.');
        return name.equals(minecraftNames.get("item." + key)) || name.equals(minecraftNames.get("block." + key));
    }

    private static @Nullable String skin(JsonObject components) {
        JsonObject profile = components.getAsJsonObject("minecraft:profile");
        if (profile == null) return null;
        String value = profile.getAsJsonArray("properties").get(0).getAsJsonObject().get("value").getAsString();
        String texture = new String(Base64.getDecoder().decode(withoutPadding(value)), StandardCharsets.UTF_8);
        String address = JsonParser.parseString(texture).getAsJsonObject().getAsJsonObject("textures").getAsJsonObject("SKIN").get("url").getAsString();
        return address.substring(address.lastIndexOf('/') + 1);
    }

    /**
     * Some textures in the repository have the wrong padding, or are written twice. The decoder refuses both, but does not
     * need padding.
     */
    private static String withoutPadding(String base64) {
        int end = base64.indexOf('=');
        return end < 0 ? base64 : base64.substring(0, end);
    }

    private static @Nullable String text(@Nullable JsonElement element) {
        return element == null ? null : element.getAsString();
    }

    private static Iterable<JsonElement> values(JsonElement object) {
        return object instanceof JsonArray array ? array : object.getAsJsonObject().asMap().values();
    }
}
