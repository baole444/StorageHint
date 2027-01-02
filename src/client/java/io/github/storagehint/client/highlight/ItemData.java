package io.github.storagehint.client.highlight;

import io.github.storagehint.client.StorageHintClient;
import io.github.storagehint.client.command.ChatMessages;
import io.github.storagehint.client.config.SafeFile;
import io.github.storagehint.client.config.StorageHintConfig;
import io.github.storagehint.client.config.TitleTemplate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * The SkyBlock items the mod knows: the newer of the list that comes with it and a downloaded one, and the items that
 * only Hypixel's list has. Requests run in the background. Everything except {@link #list()} is for the game's thread only.
 */
public final class ItemData {
    /**
     * The name the mod gives itself on the internet, without its version.
     */
    private static final String UserAgent = "StorageHint/";
    private static final Duration Timeout = Duration.ofSeconds(60);
    /**
     * The shortest time between two requests to Hypixel in milliseconds.
     */
    private static final long HypixelPause = 60_000;
    private static final int TicksPerSecond = 20;
    /**
     * How many seconds the player must be in SkyBlock before the mod asks or requests something, so that the messages on
     * joining are over.
     */
    private static final int SettleTime = 5;
    /**
     * What an entry of the patch notes is called, up to its version.
     */
    private static final String PatchNotePrefix = "SkyBlock v";
    private static final double Megabyte = 1 << 20;
    private static final double Second = 1000;

    private final Path listFile;
    private final Path hypixelFile;
    private final Path failedFile;
    private final Supplier<StorageHintConfig> config;
    private final Web web;
    private final Executor worker;
    private final Executor game;
    private final LongSupplier clock;
    private final Consumer<Component> announce;
    private final Viewers viewers;

    private volatile @Nullable SkyBlockItems list;
    private SkyBlockItems base = new SkyBlockItems(List.of());
    private HypixelFile hypixel = HypixelFile.empty();
    private List<String> failed = List.of();
    private Component report = CommonComponents.EMPTY;
    private boolean busy;
    private boolean reminded;
    private long pauseEnd;
    private int ticks;
    private int settled;

    /**
     * The state of the lists.
     * @param downloaded whether a downloaded list is used instead of the one that comes with the mod
     * @param updated when that list was up to date
     * @param items how many items that list has
     * @param hypixelItems how many more items come from Hypixel
     * @param hypixelUpdated when Hypixel's list was requested last, or {@code null} if it is not used
     * @param skyBlockVersion the newest SkyBlock version seen in chat or in the patch notes, or {@code null} if there was none
     */
    public record Status(boolean downloaded, Instant updated, int items, int hypixelItems, @Nullable Instant hypixelUpdated, @Nullable String skyBlockVersion) {}

    /**
     * The mods that show the items.
     */
    interface Viewers {
        /**
         * Returns whether the player is where SkyBlock items are not shown.
         * @return whether the player is not on Hypixel
         */
        boolean isElsewhere();

        /**
         * Returns whether they show other items than the mod knows now.
         * @return whether {@link #reload()} would change something, which it never does if {@link #isElsewhere()}
         */
        boolean isOutdated();

        /**
         * Shows the items the mod knows now.
         * @return whether that was possible, which it is not while such a mod is loading
         */
        boolean reload();
    }

    /**
     * Something that loads data and can fail.
     * @param <T> the data
     */
    @FunctionalInterface
    private interface Request<T extends @Nullable Object> {
        T load() throws IOException;
    }

    /**
     * What a test of Hypixel's list found.
     */
    private record Test(HypixelItems items, int size, long time) {}

    ItemData(Path folder, Supplier<StorageHintConfig> config, Web web, Executor worker, Executor game, LongSupplier clock, Consumer<Component> announce, Viewers viewers) {
        this.listFile = folder.resolve("skyblock_items.json");
        this.hypixelFile = folder.resolve("hypixel_items.json");
        this.failedFile = folder.resolve("api-test.txt");
        this.config = config;
        this.web = web;
        this.worker = worker;
        this.game = game;
        this.clock = clock;
        this.announce = announce;
        this.viewers = viewers;
    }

    /**
     * Creates the item data. Its files are only read when the items are first needed.
     * @param folder the folder of the mod's files
     * @param version the version of the mod
     * @param config gives the settings in use
     * @param worker runs requests in the background
     * @param game runs tasks on the game's thread
     * @param announce shows the result of a request to the player
     * @return the item data
     */
    public static ItemData create(Path folder, String version, Supplier<StorageHintConfig> config, Executor worker, Executor game, Consumer<Component> announce) {
        return new ItemData(folder, config, new HttpWeb(UserAgent + version, Timeout), worker, game, System::currentTimeMillis, announce, new ActiveViewers());
    }

    /**
     * Returns all known items.
     * @return the list, which changes after an update
     */
    public SkyBlockItems list() {
        SkyBlockItems current = list;
        return current == null ? load() : current;
    }

    /**
     * Returns where the items come from.
     * @return the state of the lists
     */
    public Status status() {
        int items = list().items.size();
        return new Status(base != SkyBlockItems.bundled(), base.updated, base.items.size(), items - base.items.size(), hypixel.updated(), hypixel.signs().version());
    }

    /**
     * Returns what the last tool did.
     * @return the result, or an empty text if no tool was used yet
     */
    public Component report() {
        return report;
    }

    /**
     * Returns whether a request is running. No other can be started meanwhile.
     * @return whether one is running
     */
    public boolean isBusy() {
        return busy;
    }

    /**
     * Returns whether Hypixel's list can be requested.
     * @return whether no request is running, and the last one to Hypixel is long enough ago
     */
    public boolean canRequestHypixel() {
        return !busy && clock.getAsLong() >= pauseEnd;
    }

    /**
     * Returns whether the last test found items that could not be converted.
     * @return whether {@link #saveFailed()} has something to save
     */
    public boolean hasFailed() {
        return !failed.isEmpty();
    }

    /**
     * Downloads a newer list from a repository.
     * @param address the folder that holds the files
     * @param allowHttp whether the address may use {@code http}
     * @throws IllegalArgumentException if {@link ItemRepository#isAddress(String, boolean)} does not accept the address
     */
    public void updateFromRepository(String address, boolean allowHttp) {
        if (!ItemRepository.isAddress(address, allowHttp)) throw new IllegalArgumentException("Not an allowed address");
        list();
        SkyBlockItems known = base;
        start(() -> ItemRepository.download(address, allowHttp, known.checksums, web, new ItemListConverter()), this::useDownload, error -> {
            StorageHintClient.Log.warn("Could not download the SkyBlock items", error);
            finish(text("repository.failed", reason(error)), true);
        });
    }

    /**
     * Requests Hypixel's list, unless that is not possible yet.
     */
    public void updateFromHypixel() {
        boolean possible = canRequestHypixel();
        announce.accept(text(possible ? "hypixel.loading" : "wait"));
        if (possible) requestHypixel(true);
    }

    /**
     * Requests Hypixel's list and only tells what it found.
     */
    public void testHypixel() {
        if (!canRequestHypixel()) return;
        failed = List.of();
        startPause();
        long start = System.nanoTime();
        start(() -> {
            byte[] answer = web.get(HypixelItems.Address, HypixelItems.MaxSize).file();
            long time = Duration.ofNanos(System.nanoTime() - start).toMillis();
            return new Test(HypixelItems.read(answer, SkyBlockItems.bundled()::contains), answer.length, time);
        }, test -> {
            StorageHintClient.Log.info("The test of Hypixel's item list passed");
            failed = test.items.failed();
            finish(text("test.passed", decimal(test.time / Second), decimal(test.size / Megabyte), test.items.total(), test.items.missing().size(), failed.size()), true);
        }, error -> {
            logHypixel(error);
            finish(text("test.failed", reason(error)), true);
        });
    }

    /**
     * Returns whether JEI or REI shows other items than the mod knows now.
     * @return whether {@link #reloadViewers()} would change something
     */
    public boolean isOutdated() {
        return viewers.isOutdated();
    }

    /**
     * Shows the items the mod knows now in JEI and REI.
     */
    public void reloadViewers() {
        if (viewers.isOutdated()) finish(text(viewers.reload() ? "reload.done" : "reload.busy"), true);
        else finish(text("reload.unneeded"), true);
    }

    /**
     * Offers the player to reload JEI and REI if they show other items than the mod knows now. Does so once for every change.
     */
    public void remindReload() {
        if (!viewers.isOutdated()) reminded = false;
        else if (!reminded && !config.get().autoReload()) {
            reminded = true;
            announce.accept(withReload(text("reload.reminder")));
        }
    }

    /**
     * Writes the IDs of the items that the last test could not convert to a file.
     */
    public void saveFailed() {
        try {
            SafeFile.write(failedFile, String.join("\n", failed) + "\n");
            finish(text("test.saved", failedFile.getFileName().toString()), false);
        } catch (IOException e) {
            StorageHintClient.Log.error("Could not save the result of the test", e);
            finish(text("save_failed"), false);
        }
    }

    /**
     * Deletes the downloaded lists, so that only the one that comes with the mod is left.
     */
    public void deleteDownloads() {
        if (busy) return;
        list();
        try {
            Files.deleteIfExists(listFile);
            Files.deleteIfExists(failedFile);
        } catch (IOException e) {
            StorageHintClient.Log.error("Could not delete the downloaded items", e);
            finish(text("delete_failed"), false);
            return;
        }
        failed = List.of();
        use(SkyBlockItems.bundled(), hypixel.withItems(null, List.of()));
        saveHypixel();
        finishUpdate(text("deleted"), false, false);
    }

    /**
     * Reads a chat message, which can name the SkyBlock version.
     * @param message the message, without formatting codes
     */
    public void readMessage(String message) {
        String prefix = config.get().versionPrefix();
        if (!message.strip().startsWith(prefix)) return;
        list();
        if (hypixel.signs().readVersion(message, prefix)) saveHypixel();
    }

    /**
     * Reads a menu, which can be the patch notes. They name all SkyBlock versions, of which the newest counts.
     * @param title the title of the menu, without formatting codes
     * @param names the names of its items, without formatting codes
     */
    public void readMenu(String title, List<String> names) {
        if (!new TitleTemplate(config.get().patchNotesTitle()).matches(title)) return;
        list();
        boolean newer = false;
        for (String name : names) newer |= hypixel.signs().readVersion(name, PatchNotePrefix);
        String version = hypixel.signs().version();
        if (!newer || version == null) return;
        saveHypixel();
        announce.accept(text("version", version));
    }

    /**
     * Looks for unknown items in an opened container.
     * @param stacks the items of the container
     */
    public void meet(List<ItemStack> stacks) {
        if (config.get().hypixelRequests() != HypixelRequests.On) return;
        for (ItemStack stack : stacks) {
            CustomData data = stack.get(DataComponents.CUSTOM_DATA);
            String id = data == null ? "" : data.copyTag().getStringOr("id", "");
            if (!id.isEmpty() && !SkyBlockId.isShared(id) && !list().contains(SkyBlockId.exact(id))) hypixel.signs().met(SkyBlockId.exact(id));
        }
    }

    /**
     * Asks the player about Hypixel's list, or requests it, if it is time to. Also reloads JEI and REI if the player wants
     * that to happen by itself. This runs once per tick.
     * @param isInSkyBlock tells whether the player is in SkyBlock
     */
    public void tick(BooleanSupplier isInSkyBlock) {
        if (++ticks % TicksPerSecond != 0) return;
        settled = isInSkyBlock.getAsBoolean() ? settled + 1 : 0;
        if (settled < SettleTime) return;
        list();
        if (config.get().autoReload() && viewers.isOutdated() && viewers.reload()) finish(text("reload.done"), true);
        if (!config.get().skyBlockItems()) return;
        HypixelRequests choice = config.get().hypixelRequests();
        if (choice == HypixelRequests.Ask) {
            ask();
            return;
        }
        forgetQuestion();
        if (choice == HypixelRequests.Off) return;
        guide();
        if (canRequestHypixel() && hypixel.signs().isRequestDue(clock.getAsLong())) requestHypixel(hypixel.signs().isFirst());
    }

    /**
     * The player has answered, so they are asked again if they go back to that setting.
     */
    private void forgetQuestion() {
        if (!hypixel.asked()) return;
        hypixel = hypixel.withAsked(false);
        saveHypixel();
    }

    private void ask() {
        if (hypixel.asked()) return;
        hypixel = hypixel.withAsked(true);
        saveHypixel();
        announce.accept(text("ask")
                .append(CommonComponents.SPACE).append(answer("yes", HypixelRequests.On))
                .append(CommonComponents.SPACE).append(answer("no", HypixelRequests.Off)));
    }

    /**
     * Tells the player once how the mod learns the SkyBlock version, unless it has seen one already.
     */
    private void guide() {
        if (hypixel.guided() || hypixel.signs().version() != null) return;
        hypixel = hypixel.withGuided();
        saveHypixel();
        announce.accept(text("guide"));
    }

    private static Component answer(String name, HypixelRequests choice) {
        return ChatMessages.link(text("ask." + name), new ClickEvent.RunCommand("/storagehint items hypixel " + choice.id), text("ask." + name + ".hint"));
    }

    /**
     * Requests the list.
     * @param told whether the player is told in any case, and not only if there are new items
     */
    private void requestHypixel(boolean told) {
        list();
        startPause();
        hypixel.signs().tried(clock.getAsLong());
        saveHypixel();
        start(() -> HypixelItems.read(web.get(HypixelItems.Address, HypixelItems.MaxSize).file(), SkyBlockItems.bundled()::contains), items -> {
            long added = items.missing().stream().filter(item -> !list().contains(item.id())).count();
            use(base, hypixel.withItems(Instant.ofEpochMilli(clock.getAsLong()), items.missing()));
            hypixel.signs().loaded(list()::contains);
            saveHypixel();
            finishUpdate(added == 0 ? text("hypixel.unchanged") : text("hypixel.updated", added), told || added > 0, added > 0);
        }, error -> {
            logHypixel(error);
            finish(text("hypixel.failed", reason(error)), told);
        });
    }

    private void startPause() {
        pauseEnd = clock.getAsLong() + HypixelPause;
    }

    private void useDownload(@Nullable SkyBlockItems download) {
        if (download == null) {
            finish(text("repository.unchanged"), true);
            return;
        }
        try {
            SafeFile.write(listFile, download.write("download"));
        } catch (IOException e) {
            StorageHintClient.Log.error("Could not save the downloaded items", e);
            finish(text("save_failed"), true);
            return;
        }
        use(download, hypixel);
        finishUpdate(text("repository.updated", download.items.size()), true, true);
    }

    private <T extends @Nullable Object> void start(Request<T> request, Consumer<T> done, Consumer<Throwable> failure) {
        if (busy) return;
        busy = true;
        report = text("working");
        CompletableFuture.supplyAsync(() -> {
            try {
                return request.load();
            } catch (IOException e) {
                throw new CompletionException(e);
            }
        }, worker).whenCompleteAsync((result, error) -> {
            busy = false;
            if (error == null) done.accept(result);
            else failure.accept(error instanceof CompletionException && error.getCause() != null ? error.getCause() : error);
        }, game);
    }

    private void finish(Component result, boolean told) {
        report = result;
        if (told) announce.accept(result);
    }

    /**
     * Shows the result of an update. If the player can see the new items at once, it says how.
     * @param result the result
     * @param told whether the player is told in chat
     * @param isNew whether there are new items
     */
    private void finishUpdate(MutableComponent result, boolean told, boolean isNew) {
        if (!viewers.isOutdated()) {
            finish(isNew && viewers.isElsewhere() ? result.append(CommonComponents.SPACE).append(text("reload.join")) : result, told);
            return;
        }
        if (config.get().autoReload()) {
            viewers.reload();
            finish(result, told);
            return;
        }
        reminded = false;
        report = result.copy().append(CommonComponents.SPACE).append(text("reload.hint"));
        if (told) announce.accept(withReload(result));
    }

    private static Component withReload(MutableComponent message) {
        return message
                .append(CommonComponents.SPACE).append(ChatMessages.link(text("reload"), new ClickEvent.RunCommand("/storagehint items reload"), text("reload.tooltip")))
                .append(CommonComponents.SPACE).append(ChatMessages.link(text("reload.always"), new ClickEvent.RunCommand("/storagehint items auto-reload on"), text("reload.always.tooltip")));
    }

    private void use(SkyBlockItems base, HypixelFile hypixel) {
        this.base = base;
        this.hypixel = hypixel;
        list = base.with(hypixel.items());
    }

    private synchronized SkyBlockItems load() {
        SkyBlockItems current = list;
        if (current != null) return current;
        SkyBlockItems download = loadDownload();
        SkyBlockItems bundled = SkyBlockItems.bundled();
        use(download != null && download.updated.isAfter(bundled.updated) ? download : bundled, loadHypixel());
        return list();
    }

    private @Nullable SkyBlockItems loadDownload() {
        if (Files.notExists(listFile)) return null;
        try (Reader file = Files.newBufferedReader(listFile)) {
            return SkyBlockItems.read(file);
        } catch (IOException e) {
            StorageHintClient.Log.error("Could not read the downloaded items, using those of the mod", e);
            return null;
        }
    }

    private HypixelFile loadHypixel() {
        try {
            return HypixelFile.load(hypixelFile);
        } catch (IOException e) {
            StorageHintClient.Log.error("Could not read the items from Hypixel: {}", e.getMessage());
            return HypixelFile.empty();
        }
    }

    private void saveHypixel() {
        try {
            hypixel.save(hypixelFile);
        } catch (IOException e) {
            StorageHintClient.Log.error("Could not save the items from Hypixel", e);
        }
    }

    /**
     * The log must contain nothing of Hypixel's answer, so that it can be shared. The details of an error could.
     */
    private static void logHypixel(Throwable error) {
        StorageHintClient.Log.warn("Could not load Hypixel's item list: {}", error instanceof RequestException ? error.getMessage() : error.getClass().getSimpleName());
    }

    private static Component reason(Throwable error) {
        return error instanceof RequestException request ? request.text() : text("error.internal");
    }

    private static String decimal(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static MutableComponent text(String key, Object... arguments) {
        return Component.translatable("storagehint.items." + key, arguments);
    }
}
