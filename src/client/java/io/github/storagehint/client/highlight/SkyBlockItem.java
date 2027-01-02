package io.github.storagehint.client.highlight;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * A SkyBlock item, with what is needed to draw it.
 * @param id the SkyBlock ID
 * @param name the name, with formatting codes
 * @param item the ID of the Minecraft item it is made of
 * @param model the ID of its own item model, or {@code null} if it looks like the Minecraft item
 * @param skin the hash of its head texture, or {@code null} if it has none
 * @param color the dye colour as RGB, or {@code null} if it is not dyed
 * @param glint whether it glows like an enchanted item
 * @param plain whether it is the SkyBlock version of an ordinary Minecraft item
 */
public record SkyBlockItem(
        String id,
        String name,
        String item,
        @Nullable String model,
        @Nullable String skin,
        @Nullable Integer color,
        boolean glint,
        boolean plain
) {
    private static final String TextureAddress = "https://textures.minecraft.net/texture/";

    /**
     * Returns whether this item can be made into a stack. One read from a file may miss a part.
     */
    @SuppressWarnings("ConstantValue") // Gson leaves a missing part null.
    boolean isComplete() {
        return id != null && name != null && item != null && Identifier.tryParse(item) != null;
    }

    /**
     * Creates an item stack that looks like this item and carries its SkyBlock ID.
     * <p>
     * Paper stands in for a Minecraft item that this version of the game does not have.
     * @param hasModel tests whether an item model is loaded, one that is not loaded is left out
     * @return a single one of the item
     */
    public ItemStack createStack(Predicate<Identifier> hasModel) {
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.getOptional(Identifier.parse(item)).orElse(Items.PAPER));
        CompoundTag data = new CompoundTag();
        data.putString("id", id);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        stack.set(DataComponents.CUSTOM_NAME, formatted(name));
        stack.set(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT
                .withHidden(DataComponents.ATTRIBUTE_MODIFIERS, true)
                .withHidden(DataComponents.DYED_COLOR, true)
                .withHidden(DataComponents.POTION_CONTENTS, true));
        if (glint) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        if (color != null) stack.set(DataComponents.DYED_COLOR, new DyedItemColor(color));
        if (skin != null) stack.set(DataComponents.PROFILE, profile(skin));
        Identifier look = model == null ? null : Identifier.tryParse(model);
        if (look != null && hasModel.test(look)) stack.set(DataComponents.ITEM_MODEL, look);
        return stack;
    }

    /**
     * Turns text with formatting codes into a formatted text.
     * @param text the text with codes
     * @return the formatted text, which is not italic
     */
    static Component formatted(String text) {
        MutableComponent result = Component.empty().withStyle(style -> style.withItalic(false));
        Style style = Style.EMPTY;
        int start = 0;
        for (int i = text.indexOf(ChatFormatting.PREFIX_CODE); i >= 0 && i + 1 < text.length(); i = text.indexOf(ChatFormatting.PREFIX_CODE, start)) {
            if (i > start) result.append(Component.literal(text.substring(start, i)).withStyle(style));
            ChatFormatting code = ChatFormatting.getByCode(text.charAt(i + 1));
            if (code != null) style = style.applyLegacyFormat(code);
            start = i + 2;
        }
        return start < text.length() ? result.append(Component.literal(text.substring(start)).withStyle(style)) : result;
    }

    private static ResolvableProfile profile(String skin) {
        String texture = "{\"textures\":{\"SKIN\":{\"url\":\"" + TextureAddress + skin + "\"}}}";
        String value = Base64.getEncoder().encodeToString(texture.getBytes(StandardCharsets.UTF_8));
        UUID id = UUID.nameUUIDFromBytes(skin.getBytes(StandardCharsets.UTF_8));
        return ResolvableProfile.createResolved(new GameProfile(id, "", new PropertyMap(ImmutableMultimap.of("textures", new Property("textures", value)))));
    }
}
