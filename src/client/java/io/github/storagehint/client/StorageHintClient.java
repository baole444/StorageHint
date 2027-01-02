package io.github.storagehint.client;

import io.github.storagehint.client.command.ChatMessages;
import io.github.storagehint.client.command.StorageHintCommand;
import io.github.storagehint.client.config.ConfigScreen;
import io.github.storagehint.client.config.StorageHintConfig;
import io.github.storagehint.client.config.TitleTemplate;
import io.github.storagehint.client.highlight.HighlightPanel;
import io.github.storagehint.client.highlight.ItemData;
import io.github.storagehint.client.highlight.ItemHighlight;
import io.github.storagehint.client.highlight.SkyBlockItems;
import io.github.storagehint.client.preview.*;
import io.github.storagehint.client.storage.ProfileTracker;
import io.github.storagehint.client.storage.SnapshotStore;
import io.github.storagehint.client.storage.StorageMenus;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.nio.file.Path;
import java.util.*;

/**
 * Connects the mod to the game. It only observes and never changes player input. The one exception is the list of highlighted
 * items, which uses the mouse on it, and the keyboard while the player types a colour there. Nothing is sent to the server, except that the Hypixel Mod API, if
 * installed, asks Hypixel to name the current game.
 * <p>
 * Lists of SkyBlock items are only loaded from the internet if the player agreed or asked for it. Nothing about the player is sent.
 */
public final class StorageHintClient implements ClientModInitializer {
    public static final String ModId = "storagehint";
    public static final Logger Log = LoggerFactory.getLogger("Storage Hint");
    /**
     * The group of this mod's keys in the game's controls.
     */
    public static final KeyMapping.Category KeyCategory = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ModId, "main"));

    private static final Path Folder = FabricLoader.getInstance().getConfigDir().resolve(ModId);
    private static final Path ConfigFile = Folder.resolve("config.json");
    private static final String HypixelHost = "hypixel.net";

    private static StorageHintConfig config = loadConfig();
    private static WeakReference<@Nullable Connection> connection = new WeakReference<>(null);

    private static final SkyBlockCheck SkyBlock = new SkyBlockCheck(new TitleTemplate(config.sidebarTitle()));
    private static final ProfileTracker Profile = new ProfileTracker();
    private static final StorageMenus Menus = new StorageMenus(config, StorageHintClient::isInSkyBlock);
    private static final SnapshotStore Store = new SnapshotStore(Folder.resolve("cache"), task -> Minecraft.getInstance().execute(task));
    /**
     * Tooltips logic.
     * @implNote SwitchKey is only created later, so its label is read through a method of this class.
     */
    private static final PreviewTooltip Tooltip = new PreviewTooltip(
            Menus,
            Store,
            Profile,
            new OtherPreviews(OtherPreviews.Known, FabricLoader.getInstance()::isModLoaded),
            StorageHintClient::switchKeyLabel,
            StorageHintClient::previewColors
    );
    private static final PageSwitchKey SwitchKey = new PageSwitchKey(Tooltip);
    private static final ItemData Items = ItemData.create(
            Folder,
            FabricLoader.getInstance().getModContainer(ModId).orElseThrow().getMetadata().getVersion().getFriendlyString(),
            StorageHintClient::config,
            Util.nonCriticalIoPool(),
            task -> Minecraft.getInstance().execute(task),
            StorageHintClient::announce
    );
    /**
     * Highlights chosen items, or {@code null} if no mod is installed to pick them from.
     */
    private static final @Nullable ItemHighlight Highlight = ItemHighlight.isSupported(FabricLoader.getInstance()::isModLoaded)
            ? new ItemHighlight(Folder.resolve("highlights.json"), StorageHintClient::isInSkyBlock, StorageHintClient::config, Items, Tooltip::savedPages)
            : null;

    @Override
    public void onInitializeClient() {
        if (FabricLoader.getInstance().isModLoaded(HypixelLocation.ModId)) listenToHypixel();
        ClientConfigurationConnectionEvents.INIT.register((_, _) -> SkyBlock.reported = null);
        ClientPlayConnectionEvents.JOIN.register((listener, _, _) -> joinServer(listener));
        ClientReceiveMessageEvents.GAME.register(StorageHintClient::readMessage);
        ClientReceiveMessageEvents.GAME_CANCELED.register(StorageHintClient::readMessage);
        SwitchKey.register();
        if (Highlight != null) {
            Highlight.register();
            ClientTickEvents.END_CLIENT_TICK.register(StorageHintClient::tickItems);
        }
        ClientTooltipComponentCallback.EVENT.register(component -> component instanceof Preview preview ? preview : null);
        ClientLifecycleEvents.CLIENT_STOPPING.register(StorageHintClient::stop);
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, _) -> new StorageHintCommand(StorageHintClient::config, StorageHintClient::config, Items::updateFromHypixel, Items::reloadViewers, Highlight != null).register(dispatcher));
        ScreenEvents.AFTER_INIT.register((_, screen, _, _) -> watch(screen));
    }

    /**
     * Returns the player's settings.
     * @return the settings in use
     */
    public static StorageHintConfig config() {
        return config;
    }

    /**
     * Changes the player's settings and saves them.
     * @param changed the settings to use
     */
    public static void config(StorageHintConfig changed) {
        config = changed;
        SkyBlock.sidebar = new TitleTemplate(changed.sidebarTitle());
        Menus.titles(changed);
        try {
            changed.save(ConfigFile);
        } catch (IOException e) {
            Log.error("Could not save the config", e);
        }
    }

    /**
     * Adds a line to a tooltip if the hovered page has no preview, or if the preview has more pages.
     * @param screen the open screen
     * @param slot the hovered slot, if any
     * @param lines the tooltip text
     * @return the text to show
     */
    public static List<Component> addHint(AbstractContainerScreen<?> screen, @Nullable Slot slot, List<Component> lines) {
        Component hint = slot == null ? null : Tooltip.hint(screen, slot);
        if (hint == null) return lines;
        List<Component> extended = new ArrayList<>(lines);
        extended.add(hint);
        return extended;
    }

    /**
     * Adds a preview to a tooltip if the hovered page has one.
     * @param screen the open screen
     * @param slot the hovered slot, if any
     * @param image the tooltip's normal image
     * @return the image to show
     */
    public static Optional<TooltipComponent> addPreview(AbstractContainerScreen<?> screen, @Nullable Slot slot, Optional<TooltipComponent> image) {
        Preview preview = slot == null ? null : Tooltip.preview(screen, slot, config, Minecraft.getInstance().font);
        return preview == null ? image : Optional.of(preview);
    }

    /**
     * Returns the list of highlighted items beside a container.
     * @return the list, or {@code null} if items cannot be highlighted
     */
    public static @Nullable HighlightPanel panel() {
        return Highlight == null ? null : Highlight.panel;
    }

    /**
     * Returns the name of the key that highlights an item.
     * @return the name, or {@code null} if items cannot be highlighted
     */
    public static @Nullable Component highlightKey() {
        return Highlight == null ? null : Highlight.keyLabel();
    }

    /**
     * Returns the SkyBlock items the mod knows, and the tools to update them.
     * @return the item data
     */
    public static ItemData itemData() {
        return Items;
    }

    /**
     * Returns the SkyBlock items the mod knows.
     * @return the list, which changes after an update
     */
    public static SkyBlockItems skyBlockItems() {
        return Items.list();
    }

    /**
     * Returns the parts of a screen that this mod draws on, for other mods to keep clear of.
     * @param screen the screen
     * @return the covered parts, if any
     */
    public static List<Rect2i> covered(Screen screen) {
        return Highlight == null ? List.of() : Highlight.covered(screen);
    }

    /**
     * Returns whether the player is anywhere but on Hypixel.
     * @return whether the current server is not Hypixel's, or there is none
     */
    public static boolean notOnHypixel() {
        ServerData server = Minecraft.getInstance().getCurrentServer();
        if (server == null) return true;
        String host = ServerAddress.parseString(server.ip).getHost().toLowerCase(Locale.ROOT);
        return !host.equals(HypixelHost) && !host.endsWith("." + HypixelHost);
    }

    private static @Nullable Component switchKeyLabel() {
        return SwitchKey.label();
    }

    private static PreviewColors previewColors() {
        return Highlight == null ? PreviewColors.None : Highlight.previewColors();
    }

    private static void listenToHypixel() {
        try {
            HypixelLocation.reportTo(SkyBlock);
        } catch (RuntimeException | LinkageError e) {
            Log.warn("Cannot use the Hypixel Mod API, SkyBlock is recognised by its sidebar only", e);
        }
    }

    private static void watch(Screen screen) {
        if (!(screen instanceof ContainerScreen container)) return;
        Tooltip.menuOpened();
        ScreenEvents.remove(screen).register(closing -> Menus.capture(closing, Store));
        ScreenEvents.beforeExtract(screen).register((_, _, _, _, _) -> Tooltip.frameStarted());
        ScreenMouseEvents.afterMouseScroll(screen).register((_, _, _, _, vertical, consumed) -> {
            Tooltip.scroll(vertical);
            return consumed;
        });
        SwitchKey.listen(screen);
        if (Highlight != null) Highlight.watch(container);
    }

    /**
     * The game closes the open screen only after it announces that it is stopping, which is too late to save it.
     */
    private static void stop(Minecraft client) {
        Screen screen = client.gui.screen();
        if (screen != null) Menus.capture(screen, Store);
        Store.close();
    }

    /**
     * The profile message can arrive before the sidebar, so it is read everywhere on Hypixel. It saves nothing by itself.
     */
    private static void readMessage(Component message, boolean overlay) {
        ClientPacketListener listener = Minecraft.getInstance().getConnection();
        if (overlay || listener == null || notOnHypixel()) return;
        if (Highlight != null) Items.readMessage(StorageMenus.plain(message));
        UUID previous = Profile.profile();
        if (!Profile.read(StorageMenus.plain(message), config.profileIdPrefix())) return;
        UUID current = Profile.profile();
        if (current != null && !current.equals(previous)) openProfile(listener, current);
        Store.confirmProfile();
    }

    /**
     * A question would not be seen behind the settings screen, which may also be about to change the answer.
     */
    private static void tickItems(Minecraft client) {
        if (!(client.gui.screen() instanceof ConfigScreen)) Items.tick(StorageHintClient::isInSkyBlock);
    }

    /**
     * The settings screen shows the result itself.
     */
    private static void announce(Component text) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.gui.screen() instanceof ConfigScreen) return;
        client.gui.hud.getChat().addClientSystemMessage(ChatMessages.message(text));
    }

    /**
     * Hypixel moves players between its servers on one connection. The profile rarely changes then, so it is kept for
     * previews until the server names it again. A new connection may belong to another account or server.
     */
    private static void joinServer(ClientPacketListener listener) {
        boolean moved = listener.getConnection() == connection.get();
        connection = new WeakReference<>(listener.getConnection());
        if (Highlight != null) Highlight.joined(listener);
        if (!moved || notOnHypixel()) {
            Profile.reset();
            Store.closeProfile();
            return;
        }
        Store.awaitProfile();
        UUID current = Profile.profile();
        if (current != null) openProfile(listener, current);
    }

    private static void openProfile(ClientPacketListener listener, UUID profile) {
        Store.openProfile(Minecraft.getInstance().getUser().getProfileId(), profile, listener.registryAccess());
    }

    /**
     * The sidebar arrives shortly after joining, and a move to another server starts without one.
     */
    private static boolean isInSkyBlock() {
        ClientPacketListener listener = Minecraft.getInstance().getConnection();
        if (listener == null || notOnHypixel()) return false;
        Objective shown = listener.scoreboard().getDisplayObjective(DisplaySlot.SIDEBAR);
        return SkyBlock.test(shown == null ? null : StorageMenus.plain(shown.getDisplayName()));
    }

    private static StorageHintConfig loadConfig() {
        try {
            return StorageHintConfig.load(ConfigFile);
        } catch (IOException e) {
            Log.error("Could not read the config, using defaults", e);
            return StorageHintConfig.Default;
        }
    }
}
