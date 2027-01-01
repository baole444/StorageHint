package io.github.storagehint.client.highlight;

import io.github.storagehint.client.StorageHintClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Works out which items to add to an item viewer, and which to hide.
 */
final class ViewerItems {
    /**
     * The game draws a placeholder for every model it does not know, such as this one.
     */
    private static final Identifier UnknownModel = Identifier.fromNamespaceAndPath("storagehint", "unknown");

    private ViewerItems() {}

    /**
     * Returns whether a viewer keeps its own items only.
     * @return whether the player is not on Hypixel, or does not want the SkyBlock items
     */
    static boolean isOff() {
        return StorageHintClient.notOnHypixel() || !StorageHintClient.config().skyBlockItems();
    }

    /**
     * Creates the SkyBlock items that a viewer does not list yet.
     * @param listed the items the viewer lists
     * @return the missing items
     */
    static List<ItemStack> missing(Stream<ItemStack> listed) {
        SkyBlockItems list = SkyBlockItems.bundled();
        Set<String> known = listed.map(list::id).filter(Objects::nonNull).collect(Collectors.toSet());
        ModelManager models = Minecraft.getInstance().getModelManager();
        Predicate<Identifier> isLoaded = model -> models.getItemModel(model) != models.getItemModel(UnknownModel);
        return list.items.stream().filter(item -> !known.contains(item.id())).map(item -> item.createStack(isLoaded)).toList();
    }

    /**
     * Returns a test for ordinary Minecraft items that also exist as a SkyBlock item with the same look and name.
     * @return the test
     */
    static Predicate<ItemStack> twins() {
        Set<String> plain = SkyBlockItems.bundled().items.stream().filter(SkyBlockItem::plain).map(SkyBlockItem::item).collect(Collectors.toSet());
        return stack -> stack.getComponentsPatch().isEmpty() && plain.contains(HighlightList.minecraftId(stack));
    }
}
