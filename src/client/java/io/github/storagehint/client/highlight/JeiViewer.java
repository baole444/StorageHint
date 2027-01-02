package io.github.storagehint.client.highlight;

import io.github.storagehint.client.StorageHintClient;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.api.runtime.IJeiGuiRuntime;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * Picks items from Just Enough Items, and adds the SkyBlock items to it. Only that mod uses this class.
 */
public final class JeiViewer implements IModPlugin, ItemViewer {
    /**
     * Names the items without a SkyBlock ID. An item that JEI cannot tell from others of its kind would hide all of them
     * with it.
     */
    private static final String NoId = "";

    private @Nullable IJeiGuiRuntime gui;
    private @Nullable IIngredientManager manager;
    private ViewerItems items = new ViewerItems();

    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath(StorageHintClient.ModId, "items");
    }

    /**
     * Without this, all SkyBlock items made of the same Minecraft item would count as one. Items added later can be made of
     * any.
     */
    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        if (StorageHintClient.notOnHypixel()) return;
        BuiltInRegistries.ITEM.forEach(item -> registration.registerSubtypeInterpreter(item, (stack, _) -> Objects.requireNonNullElse(StorageHintClient.skyBlockItems().id(stack), NoId)));
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(ContainerScreen.class, new IGuiContainerHandler<>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(ContainerScreen screen) {
                return StorageHintClient.covered(screen);
            }
        });
    }

    /**
     * Other mods add their items before this, so none is added twice.
     */
    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        gui = runtime.getGuiRuntime();
        manager = runtime.getIngredientManager();
        items = new ViewerItems();
        reload();
        Active.add(this);
    }

    @Override
    public void onRuntimeUnavailable() {
        Active.remove(this);
        gui = null;
        manager = null;
    }

    @Override
    public @Nullable ItemStack hovered() {
        if (gui == null) return null;
        ItemStack listed = gui.getIngredientListOverlay().getIngredientUnderMouse(VanillaTypes.ITEM_STACK);
        return listed == null ? gui.getBookmarkOverlay().getItemStackUnderMouse() : listed;
    }

    @Override
    public boolean isTyping() {
        return gui != null && gui.getIngredientListOverlay().hasKeyboardFocus();
    }

    @Override
    public boolean isOutdated() {
        return items.isOutdated();
    }

    @Override
    public boolean reload() {
        if (manager == null) return false;
        ViewerItems.Change change = items.update(manager.getAllItemStacks());
        if (!change.removed().isEmpty()) manager.removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, change.removed());
        if (!change.added().isEmpty()) manager.addIngredientsAtRuntime(VanillaTypes.ITEM_STACK, change.added());
        return true;
    }
}
