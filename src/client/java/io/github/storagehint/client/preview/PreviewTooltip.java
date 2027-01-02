package io.github.storagehint.client.preview;

import io.github.storagehint.client.config.PreviewStyle;
import io.github.storagehint.client.config.StorageHintConfig;
import io.github.storagehint.client.storage.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;

import java.util.*;
import java.util.function.Supplier;

/**
 * Decides what the tooltip of a menu slot that opens storage shows in addition to its normal text.
 */
public final class PreviewTooltip {
    private static final Component NoData = Component.translatable("storagehint.preview.no_data").withStyle(ChatFormatting.GRAY);
    private static final Component NoProfile = Component.translatable("storagehint.preview.no_profile").withStyle(ChatFormatting.GRAY);

    /**
     * Room left on the screen for the rest of the tooltip.
     */
    private static final int ReservedHeight = 126;

    private final StorageMenus menus;
    private final SnapshotStore store;
    private final ProfileTracker profile;
    private final OtherPreviews others;
    private final Supplier<@Nullable Component> switchKey;
    private final Supplier<PreviewColors> colors;
    private final RowScroll scroll = new RowScroll();
    private final PageSwitch riftPages = new PageSwitch(StoragePage.Kind.RiftStorage);

    private Set<StoragePage.Kind> yielded = Set.of();
    private @Nullable StoragePage scrolledPage;

    /**
     * Creates the tooltip logic.
     * @param menus recognises the storage menu
     * @param store supplies snapshots
     * @param profile supplies the active profile
     * @param others tells which pages another mod already previews
     * @param switchKey supplies the name of the key that switches pages, or {@code null} if it has no key
     * @param colors supplies which items are highlighted in the current frame
     */
    public PreviewTooltip(StorageMenus menus, SnapshotStore store, ProfileTracker profile, OtherPreviews others, Supplier<@Nullable Component> switchKey, Supplier<PreviewColors> colors) {
        this.menus = menus;
        this.store = store;
        this.profile = profile;
        this.others = others;
        this.switchKey = switchKey;
        this.colors = colors;
    }

    /**
     * Finds the line to add at the end of a slot's tooltip.
     * @param screen the open screen
     * @param slot the hovered slot
     * @return why there is no preview, or which of several pages it shows, or {@code null} if neither applies
     */
    public @Nullable Component hint(AbstractContainerScreen<?> screen, Slot slot) {
        StoragePage page = page(screen, slot);
        if (page == null || StorageMenus.isMissing(page, slot.getItem())) return null;
        if (store.get(page) != null) return riftPages.visible ? pageLine(page) : null;
        return profile.profile() == null ? NoProfile : NoData;
    }

    /**
     * Finds the preview to draw in a slot's tooltip.
     * @param screen the open screen
     * @param slot the hovered slot
     * @param config the player's settings
     * @param font the font used in the tooltip
     * @return the preview, or {@code null} if there is none
     */
    public @Nullable Preview preview(AbstractContainerScreen<?> screen, Slot slot, StorageHintConfig config, Font font) {
        StoragePage page = page(screen, slot);
        if (page == null) return null;
        PageSnapshot snapshot = store.get(page);
        if (snapshot == null || isEmptyBackpackSlot(page, slot)) return null;
        if (config.previewStyle() == PreviewStyle.Grid) return new GridPreview(snapshot, colors.get());
        if (!page.equals(scrolledPage)) resetScroll();
        scrolledPage = page;
        CompactPreview preview = new CompactPreview(snapshot, font, config, colors.get(), screen.height - ReservedHeight, scroll.firstRow);
        scroll.firstRow = preview.firstRow;
        scroll.visible = true;
        return preview;
    }

    /**
     * Finds the saved pages that the slots of a menu open.
     * @param screen the open screen
     * @return the pages of each slot that has any, in order. Pages that another mod previews are included
     */
    public Map<Slot, List<PageSnapshot>> savedPages(ContainerScreen screen) {
        boolean isStorage = menus.isStorage(screen);
        if (!isStorage && !menus.isSkyBlockMenu(screen)) return Map.of();
        Map<Slot, List<PageSnapshot>> pages = new HashMap<>();
        for (Slot slot : screen.getMenu().slots) {
            if (slot.container != screen.getMenu().getContainer()) continue;
            List<PageSnapshot> saved = isStorage ? listedPage(slot) : riftPages(screen, slot);
            if (!saved.isEmpty()) pages.put(slot, saved);
        }
        return pages;
    }

    /**
     * Prepares for the next frame, in which a preview only counts as shown once it is asked for.
     */
    public void frameStarted() {
        scroll.visible = false;
        riftPages.visible = false;
    }

    /**
     * Tests whether there is another page to switch to.
     * @return whether the last frame showed a preview that has one
     */
    public boolean canSwitchPage() {
        return riftPages.visible;
    }

    /**
     * Shows the next page, if the last frame showed a preview that has one. The first page follows the last.
     */
    public void switchPage() {
        riftPages.next();
    }

    /**
     * Scrolls the compact preview, if the last frame showed one.
     * @param amount the wheel movement; positive scrolls up
     */
    public void scroll(double amount) {
        scroll.scroll(amount);
    }

    /**
     * Prepares for a newly opened menu: scrolling and page switching start over, and pages that another mod previews are left to it.
     */
    public void menuOpened() {
        resetScroll();
        scroll.visible = false;
        riftPages.reset();
        yielded = others.activeKinds();
    }

    private void resetScroll() {
        scrolledPage = null;
        scroll.reset();
    }

    private @Nullable StoragePage page(AbstractContainerScreen<?> screen, Slot slot) {
        if (!(screen instanceof ContainerScreen container) || slot.container != container.getMenu().getContainer()) return null;
        if (menus.isRiftStorage(screen, slot.getItem())) return riftPages.shown(page -> store.get(page) != null);
        StoragePage page = StoragePage.atMenuSlot(slot.getContainerSlot());
        return page != null && !yielded.contains(page.kind()) && menus.isStorage(screen) ? page : null;
    }

    private List<PageSnapshot> listedPage(Slot slot) {
        StoragePage page = StoragePage.atMenuSlot(slot.getContainerSlot());
        if (page == null || isEmptyBackpackSlot(page, slot)) return List.of();
        PageSnapshot snapshot = store.get(page);
        return snapshot == null ? List.of() : List.of(snapshot);
    }

    private List<PageSnapshot> riftPages(ContainerScreen screen, Slot slot) {
        return menus.isRiftStorage(screen, slot.getItem()) ? riftPages.pages.stream().map(store::get).filter(Objects::nonNull).toList() : List.of();
    }

    private Component pageLine(StoragePage page) {
        Component key = switchKey.get();
        MutableComponent line = key == null
                ? Component.translatable("storagehint.preview.page", page.number(), page.kind().count)
                : Component.translatable("storagehint.preview.page.switch", page.number(), page.kind().count, key);
        return line.withStyle(ChatFormatting.GRAY);
    }

    private static boolean isEmptyBackpackSlot(StoragePage page, Slot slot) {
        return page.kind() == StoragePage.Kind.Backpack && StorageMenus.isMissing(page, slot.getItem());
    }
}
