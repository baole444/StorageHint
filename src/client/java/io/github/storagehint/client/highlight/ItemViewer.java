package io.github.storagehint.client.highlight;

import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A mod that lists items beside a container, from which the player can pick one.
 */
public interface ItemViewer {
    /**
     * The IDs of the supported mods.
     */
    List<String> ModIds = List.of("jei", "roughlyenoughitems");
    /**
     * The viewers that are ready to use.
     */
    List<ItemViewer> Active = new CopyOnWriteArrayList<>();

    /**
     * Finds the item under the mouse.
     * @return the item, or {@code null} if the mouse is not over one of the viewer's items
     */
    @Nullable ItemStack hovered();

    /**
     * Returns whether the player is typing in the viewer's search box.
     * @return whether the search box is in use
     */
    boolean isTyping();

    /**
     * Returns whether the viewer shows other SkyBlock items than the mod knows now.
     * @return whether {@link #reload()} would change something
     */
    boolean isOutdated();

    /**
     * Shows the SkyBlock items the mod knows now. This is for the game's thread only.
     * @return whether that was possible, which it is not while the viewer itself is loading
     */
    boolean reload();
}
