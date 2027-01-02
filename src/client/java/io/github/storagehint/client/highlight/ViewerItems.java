package io.github.storagehint.client.highlight;

import io.github.storagehint.client.StorageHintClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Works out which items to add to an item viewer, and which to hide. It remembers them, so that the viewer can be brought
 * up to date later.
 */
final class ViewerItems {
    /**
     * The game draws a placeholder for every model it does not know, such as this one.
     */
    private static final Identifier UnknownModel = Identifier.fromNamespaceAndPath("storagehint", "unknown");

    private volatile List<SkyBlockItem> shown = List.of();
    private Map<SkyBlockItem, ItemStack> added = Map.of();
    private List<ItemStack> hidden = List.of();

    /**
     * What to change in a viewer. The items to remove go first, because a changed item is in both lists.
     * @param removed the items to remove
     * @param added the items to add
     */
    record Change(List<ItemStack> removed, List<ItemStack> added) {}

    /**
     * Returns whether a viewer keeps its own items only.
     * @return whether the player is not on Hypixel, or does not want the SkyBlock items
     */
    private static boolean isOff() {
        return StorageHintClient.notOnHypixel() || !StorageHintClient.config().skyBlockItems();
    }

    /**
     * Returns whether the viewer shows other SkyBlock items than it should.
     * @return whether {@link #update(Collection)} has something to change
     */
    boolean isOutdated() {
        return !shown.equals(isOff() ? List.of() : StorageHintClient.skyBlockItems().items);
    }

    /**
     * Brings a viewer up to date.
     * @param listed the items the viewer lists now
     * @return what to change in the viewer
     */
    Change update(Collection<ItemStack> listed) {
        ModelManager models = Minecraft.getInstance().getModelManager();
        return update(listed, isOff() ? new SkyBlockItems(List.of()) : StorageHintClient.skyBlockItems(), model -> models.getItemModel(model) != models.getItemModel(UnknownModel));
    }

    /**
     * Brings a viewer up to date.
     * @param listed the items the viewer lists now
     * @param list the SkyBlock items it should list
     * @param isLoaded tests whether an item model is loaded
     * @return what to change in the viewer
     * @apiNote Items that the viewer or another mod lists itself are not added again.
     */
    synchronized Change update(Collection<ItemStack> listed, SkyBlockItems list, Predicate<Identifier> isLoaded) {
        Set<String> others = listed.stream().map(list::id).filter(Objects::nonNull).collect(Collectors.toSet());
        added.keySet().forEach(item -> others.remove(item.id()));
        List<ItemStack> more = new ArrayList<>();
        Map<SkyBlockItem, ItemStack> current = new LinkedHashMap<>();
        for (SkyBlockItem item : list.items) {
            if (others.contains(item.id())) continue;
            ItemStack stack = added.get(item);
            if (stack == null) more.add(stack = item.createStack(isLoaded));
            current.put(item, stack);
        }
        List<ItemStack> less = new ArrayList<>();
        added.forEach((item, stack) -> {
            if (!current.containsKey(item)) less.add(stack);
        });
        Predicate<ItemStack> isTwin = twins(list);
        List<ItemStack> twins = listed.stream().filter(isTwin).toList();
        less.addAll(twins);
        hidden.stream().filter(isTwin.negate()).forEach(more::add);
        hidden = Stream.concat(hidden.stream().filter(isTwin), twins.stream().map(ViewerItems::repaired)).toList();
        added = current;
        shown = list.items;
        return new Change(less, more);
    }

    private static ItemStack repaired(ItemStack stack) {
        if (!stack.isDamaged()) return stack;
        ItemStack copy = stack.copy();
        copy.setDamageValue(0);
        return copy;
    }

    /**
     * Returns a test for ordinary Minecraft items that also exist as a SkyBlock item with the same look and name. Damaged
     * ones count too, because JEI lists some tools that way while it starts.
     */
    private static Predicate<ItemStack> twins(SkyBlockItems list) {
        Set<String> plain = list.items.stream().filter(SkyBlockItem::plain).map(SkyBlockItem::item).collect(Collectors.toSet());
        return stack -> stack.getComponentsPatch().forget(type -> type == DataComponents.DAMAGE).isEmpty() && plain.contains(HighlightList.minecraftId(stack));
    }
}
