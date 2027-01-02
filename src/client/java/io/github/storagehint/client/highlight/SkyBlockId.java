package io.github.storagehint.client.highlight;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import net.minecraft.nbt.CompoundTag;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Reads the SkyBlock ID of an item. Items that share one ID in the game, such as pets, get a more exact one.
 */
public final class SkyBlockId {
    /**
     * The ID that every attribute shard has in the game.
     */
    static final String Shard = "ATTRIBUTE_SHARD";

    private static final List<String> PetTiers = List.of("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC", "DIVINE", "SPECIAL", "VERY_SPECIAL");
    private static final Set<String> Shared = Set.of("PET", "ENCHANTED_BOOK", "RUNE", "UNIQUE_RUNE", Shard, "POTION");

    private SkyBlockId() {}

    /**
     * Returns whether different items have the same ID in the game.
     * @param id the ID in the game
     * @return whether the ID alone does not tell which item it is
     */
    static boolean isShared(String id) {
        return Shared.contains(id);
    }

    /**
     * Brings the ID of an item to the form this mod uses.
     * @param id the ID in the game, which is not a shared one
     * @return the ID with {@code -} in place of {@code :}
     */
    static String exact(String id) {
        return id.replace(':', '-');
    }

    /**
     * Reads the ID from an item's custom data.
     * <p>
     * A pet is told apart by type and tier, a rune, potion or attribute shard by name and level. So is an enchanted book with a single enchantment.
     * Any other item keeps the ID it has in the game, with {@code -} in place of {@code :}.
     * @param data the custom data
     * @return the ID, or {@code null} if this is not a SkyBlock item
     */
    public static @Nullable String of(CompoundTag data) {
        String id = data.getStringOr("id", "");
        if (id.isEmpty()) return null;
        String exact = switch (id) {
            case "PET" -> pet(data.getStringOr("petInfo", ""));
            case "ENCHANTED_BOOK" -> single(data.getCompoundOrEmpty("enchantments"), "", "");
            case "RUNE", "UNIQUE_RUNE" -> single(data.getCompoundOrEmpty("runes"), "", "_RUNE");
            case Shard -> single(data.getCompoundOrEmpty("attributes"), Shard + "_", "");
            case "POTION" -> potion(data);
            default -> null;
        };
        return exact == null ? exact(id) : exact;
    }

    private static @Nullable String pet(String info) {
        try {
            if (!(JsonParser.parseString(info) instanceof JsonObject pet)) return null;
            JsonElement type = pet.get("type");
            JsonElement tier = pet.get("tier");
            if (type == null || tier == null) return null;
            int level = PetTiers.indexOf(tier.getAsString());
            return level < 0 ? null : type.getAsString() + ";" + level;
        } catch (JsonParseException | IllegalStateException | UnsupportedOperationException e) {
            return null;
        }
    }

    private static @Nullable String potion(CompoundTag data) {
        String potion = data.getStringOr("potion", "");
        return potion.isEmpty() ? null : "POTION_" + potion.toUpperCase(Locale.ROOT) + ";" + data.getIntOr("potion_level", 0);
    }

    private static @Nullable String single(CompoundTag levels, String prefix, String suffix) {
        if (levels.keySet().size() != 1) return null;
        String name = levels.keySet().iterator().next();
        return prefix + name.toUpperCase(Locale.ROOT) + suffix + ";" + levels.getIntOr(name, 0);
    }
}
