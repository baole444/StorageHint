package io.github.storagehint.client.highlight;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.DynamicOps;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Optional;

/**
 * An item to highlight.
 * @param id the SkyBlock ID, or the ID of a Minecraft item, which stands for every SkyBlock item made of it
 * @param icon the item to show in the list
 * @param colour the highlight colour as RGB
 */
public record HighlightEntry(String id, ItemStack icon, int colour) {
    private static final int MaxColour = 0xFFFFFF;
    private static final List<DataComponentType<?>> IconDetails = List.of(
            DataComponents.CUSTOM_NAME,
            DataComponents.ITEM_MODEL,
            DataComponents.PROFILE,
            DataComponents.DYED_COLOR,
            DataComponents.ENCHANTMENT_GLINT_OVERRIDE
    );

    /**
     * Creates an entry from an item, of which only the look and the name are kept.
     * @param id the ID to highlight
     * @param stack the item
     * @param colour the highlight colour as RGB
     * @return the entry
     */
    public static HighlightEntry of(String id, ItemStack stack, int colour) {
        ItemStack icon = new ItemStack(stack.typeHolder());
        for (DataComponentType<?> detail : IconDetails) {
            if (stack.hasNonDefault(detail)) icon.copyFrom(detail, stack);
        }
        return new HighlightEntry(id, icon, colour);
    }

    /**
     * Returns the item's name.
     * @return the name
     */
    public Component name() {
        return icon.getHoverName();
    }

    /**
     * Writes this entry. An icon that cannot be saved is left out.
     * @param ops the format, with the registries of the current connection
     * @return the saved form
     */
    JsonObject write(DynamicOps<JsonElement> ops) {
        JsonObject saved = new JsonObject();
        saved.addProperty("id", id);
        saved.addProperty("colour", String.format("#%06X", colour));
        ItemStack.CODEC.encodeStart(ops, icon).ifSuccess(item -> saved.add("icon", item));
        return saved;
    }

    /**
     * Reads an entry. A barrier stands in for an icon that cannot be read.
     * @param saved the saved form
     * @param ops the format, with the registries of the current connection
     * @return the entry
     * @throws JsonParseException if the ID or colour is missing or invalid
     */
    static HighlightEntry read(JsonElement saved, DynamicOps<JsonElement> ops) {
        if (!(saved instanceof JsonObject entry) || !(entry.get("id") instanceof JsonPrimitive id) || !(entry.get("colour") instanceof JsonPrimitive colour)) {
            throw new JsonParseException("Incomplete highlight: " + saved);
        }

        try {
            int rgb = Integer.decode(colour.getAsString());
            if (rgb < 0 || rgb > MaxColour) throw new JsonParseException("Invalid colour: " + colour);
            Optional<ItemStack> icon = Optional.ofNullable(entry.get("icon")).flatMap(item -> ItemStack.CODEC.parse(ops, item).result());
            return new HighlightEntry(id.getAsString(), icon.orElseGet(() -> unknown(id.getAsString())), rgb);
        } catch (NumberFormatException e) {
            throw new JsonParseException("Invalid colour: " + colour, e);
        }
    }

    private static ItemStack unknown(String name) {
        ItemStack icon = new ItemStack(Items.BARRIER);
        icon.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return icon;
    }
}
