package io.github.storagehint.client.highlight;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.storagehint.client.highlight.RequestException.Reason;
import net.minecraft.ChatFormatting;
import org.jspecify.annotations.Nullable;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Reads the list of SkyBlock items that Hypixel publishes, and converts those that another list does not have.
 * @param total the number of items Hypixel listed
 * @param missing the items the other list does not have
 * @param failed the IDs of those missing items of which a part could not be converted
 */
record HypixelItems(int total, List<SkyBlockItem> missing, List<String> failed) {
    /**
     * Where Hypixel publishes the list. It needs no key.
     */
    static final URI Address = URI.create("https://api.hypixel.net/v2/resources/skyblock/items");
    /**
     * The largest list to accept in bytes.
     */
    static final int MaxSize = 32 << 20;

    private static final String Substitute = "minecraft:paper";
    private static final Pattern NameCode = Pattern.compile("%%(\\w+)%%");
    private static final Map<String, ChatFormatting> NameCodes = Arrays.stream(ChatFormatting.values()).collect(Collectors.toMap(Enum::name, Function.identity()));
    private static final Map<String, String> TierColors = Map.of(
            "COMMON", "§f",
            "UNCOMMON", "§a",
            "RARE", "§9",
            "EPIC", "§5",
            "LEGENDARY", "§6",
            "MYTHIC", "§d",
            "DIVINE", "§b",
            "SPECIAL", "§c",
            "VERY_SPECIAL", "§c",
            "ULTIMATE", "§4"
    );

    /**
     * Converts items one by one and remembers those that fail.
     */
    private static final class Conversion {
        private final OldItems oldItems = new OldItems();
        private final List<SkyBlockItem> items = new ArrayList<>();
        private final List<String> failed = new ArrayList<>();

        private void add(String id, JsonObject item) {
            String material = oldItems.find(text(item, "material", ""), item.has("durability") ? item.get("durability").getAsInt() : 0);
            String made = material == null ? Substitute : material;
            String model = text(item, "item_model", made);
            String skin = skin(item.get("skin"));
            Integer color = color(text(item, "color", ""));
            boolean glint = item.has("glowing") && item.get("glowing").getAsBoolean();
            String name = TierColors.getOrDefault(text(item, "tier", ""), "§f") + name(text(item, "name", id));
            items.add(new SkyBlockItem(id, name, made, model.equals(made) ? null : model, skin, color, glint, false));
            if (material == null || skin == null && item.has("skin") || color == null && item.has("color")) failed.add(id);
        }
    }

    /**
     * Reads Hypixel's answer. An item that cannot be converted completely is still listed, as paper if need be.
     * @param answer the content of the answer
     * @param isListed tests whether the other list has an ID
     * @return the items
     * @throws RequestException if the answer does not have the expected layout
     * @apiNote The exact pets, books and the like behind a shared ID are not in this list.
     */
    static HypixelItems read(byte[] answer, Predicate<String> isListed) throws RequestException {
        try {
            JsonObject content = JsonParser.parseString(new String(answer, StandardCharsets.UTF_8)).getAsJsonObject();
            List<JsonElement> listed = content.getAsJsonArray("items").asList();
            if (!content.get("success").getAsBoolean() || listed.isEmpty()) throw new RequestException(Reason.Content, null);
            Conversion conversion = new Conversion();
            for (JsonElement element : listed) {
                JsonObject item = element.getAsJsonObject();
                String id = item.get("id").getAsString();
                if (SkyBlockId.isShared(id)) continue;
                String exact = SkyBlockId.exact(id);
                if (!isListed.test(exact)) conversion.add(exact, item);
            }
            return new HypixelItems(listed.size(), List.copyOf(conversion.items), List.copyOf(conversion.failed));
        } catch (JsonParseException | NullPointerException | IllegalStateException | ClassCastException | UnsupportedOperationException | NumberFormatException e) {
            throw new RequestException(Reason.Content, e);
        }
    }

    private static String text(JsonObject item, String key, String fallback) {
        return item.has(key) ? item.get(key).getAsString() : fallback;
    }

    /**
     * Turns codes such as {@code %%red%%} into formatting codes.
     */
    private static String name(String name) {
        return NameCode.matcher(name).replaceAll(code -> {
            ChatFormatting format = NameCodes.get(code.group(1).toUpperCase(Locale.ROOT));
            return format == null ? "" : format.toString();
        });
    }

    private static @Nullable String skin(@Nullable JsonElement skin) {
        if (skin == null) return null;
        JsonElement value = skin instanceof JsonObject object ? object.get("value") : skin;
        try {
            return ItemListConverter.textureHash(value.getAsString());
        } catch (JsonParseException | NullPointerException | IllegalStateException | IllegalArgumentException | ClassCastException | UnsupportedOperationException e) {
            return null;
        }
    }

    private static @Nullable Integer color(String color) {
        String[] parts = color.split(",");
        if (parts.length != 3) return null;
        int rgb = 0;
        try {
            for (String part : parts) rgb = rgb << 8 | Math.clamp(Integer.parseInt(part.strip()), 0, 255);
            return rgb;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
