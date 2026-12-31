package io.github.storagehint.client;

import io.github.storagehint.client.command.StorageHintCommand;
import io.github.storagehint.client.config.StorageHintConfig;
import io.github.storagehint.client.config.TitleTemplate;
import io.github.storagehint.client.preview.OtherPreviews;
import io.github.storagehint.client.preview.PageSwitchKey;
import io.github.storagehint.client.preview.Preview;
import io.github.storagehint.client.preview.PreviewTooltip;
import io.github.storagehint.client.storage.ProfileTracker;
import io.github.storagehint.client.storage.SnapshotStore;
import io.github.storagehint.client.storage.StorageMenus;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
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
 * Connects the mod to the game. It only observes and never changes player input. Nothing is sent to the server, except that
 * the Hypixel Mod API, if installed, asks Hypixel to name the current game.
 */
public final class StorageHintClient implements ClientModInitializer {
    public static final String ModId = "storagehint";
    public static final Logger Log = LoggerFactory.getLogger("Storage Hint");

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
     * @implNote SwitchKey is only created later, lambda required.
     */
    private static final PreviewTooltip Tooltip = new PreviewTooltip(
            Menus,
            Store,
            Profile,
            new OtherPreviews(OtherPreviews.Known, FabricLoader.getInstance()::isModLoaded),
            () -> StorageHintClient.SwitchKey.label()
    );
    private static final PageSwitchKey SwitchKey = new PageSwitchKey(Tooltip);

    @Override
    public void onInitializeClient() {
        if (FabricLoader.getInstance().isModLoaded(HypixelLocation.ModId)) listenToHypixel();
        ClientConfigurationConnectionEvents.INIT.register((_, _) -> SkyBlock.reported = null);
        ClientPlayConnectionEvents.JOIN.register((listener, _, _) -> joinServer(listener));
        ClientReceiveMessageEvents.GAME.register(StorageHintClient::readMessage);
        ClientReceiveMessageEvents.GAME_CANCELED.register(StorageHintClient::readMessage);
        SwitchKey.register();
        ClientTooltipComponentCallback.EVENT.register(component -> component instanceof Preview preview ? preview : null);
        ClientLifecycleEvents.CLIENT_STOPPING.register(StorageHintClient::stop);
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, _) -> new StorageHintCommand(StorageHintClient::config, StorageHintClient::config).register(dispatcher));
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

    private static void listenToHypixel() {
        try {
            HypixelLocation.reportTo(SkyBlock);
        } catch (RuntimeException | LinkageError e) {
            Log.warn("Cannot use the Hypixel Mod API, SkyBlock is recognised by its sidebar only", e);
        }
    }

    private static void watch(Screen screen) {
        if (!(screen instanceof ContainerScreen)) return;
        Tooltip.menuOpened();
        ScreenEvents.remove(screen).register(closing -> Menus.capture(closing, Store));
        ScreenEvents.beforeExtract(screen).register((_, _, _, _, _) -> Tooltip.frameStarted());
        ScreenMouseEvents.afterMouseScroll(screen).register((_, _, _, _, vertical, consumed) -> {
            Tooltip.scroll(vertical);
            return consumed;
        });
        SwitchKey.listen(screen);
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
        UUID previous = Profile.profile();
        if (!Profile.read(StorageMenus.plain(message), config.profileIdPrefix())) return;
        UUID current = Profile.profile();
        if (current != null && !current.equals(previous)) openProfile(listener, current);
        Store.confirmProfile();
    }

    /**
     * Hypixel moves players between its servers on one connection. The profile rarely changes then, so it is kept for
     * previews until the server names it again. A new connection may belong to another account or server.
     */
    private static void joinServer(ClientPacketListener listener) {
        boolean moved = listener.getConnection() == connection.get();
        connection = new WeakReference<>(listener.getConnection());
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

    private static boolean notOnHypixel() {
        ServerData server = Minecraft.getInstance().getCurrentServer();
        if (server == null) return true;
        String host = ServerAddress.parseString(server.ip).getHost().toLowerCase(Locale.ROOT);
        return !host.equals(HypixelHost) && !host.endsWith("." + HypixelHost);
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
