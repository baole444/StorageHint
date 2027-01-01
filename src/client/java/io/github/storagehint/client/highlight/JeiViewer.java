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

import java.util.Collection;
import java.util.List;

/**
 * Picks items from Just Enough Items, and adds the SkyBlock items to it. Only that mod uses this class.
 */
public final class JeiViewer implements IModPlugin, ItemViewer {
    private @Nullable IJeiGuiRuntime gui;

    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath(StorageHintClient.ModId, "items");
    }

    /**
     * Without this, all SkyBlock items made of the same Minecraft item would count as one.
     */
    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        if (StorageHintClient.notOnHypixel()) return;
        SkyBlockItems list = SkyBlockItems.bundled();
        list.items.stream().map(SkyBlockItem::item).distinct().map(Identifier::parse).flatMap(item -> BuiltInRegistries.ITEM.getOptional(item).stream())
                .forEach(item -> registration.registerSubtypeInterpreter(item, (stack, _) -> list.id(stack)));
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(ContainerScreen.class, new IGuiContainerHandler<ContainerScreen>() {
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
        Active.add(this);
        if (StorageHintClient.notOnHypixel()) return;
        IIngredientManager items = runtime.getIngredientManager();
        Collection<ItemStack> listed = items.getAllItemStacks();
        List<ItemStack> missing = ViewerItems.missing(listed.stream());
        List<ItemStack> twins = listed.stream().filter(ViewerItems.twins()).toList();
        if (!missing.isEmpty()) items.addIngredientsAtRuntime(VanillaTypes.ITEM_STACK, missing);
        if (!twins.isEmpty()) items.removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, twins);
    }

    @Override
    public void onRuntimeUnavailable() {
        Active.remove(this);
        gui = null;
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
}
