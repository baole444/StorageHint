package io.github.storagehint.client.highlight;

import io.github.storagehint.client.config.StorageHintConfig;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * All answers are made up.
 */
class ItemDataTest {
    private static final long Day = 24 * 60 * 60 * 1000;
    private static final String Hypixel = HypixelItems.Address.toString();

    @TempDir
    Path folder;

    private final FakeWeb web = new FakeWeb();
    private final List<String> announced = new ArrayList<>();
    private final Queue<Runnable> work = new ArrayDeque<>();
    private StorageHintConfig config = StorageHintConfig.Default;
    private long now = 2000 * Day;
    private ItemData data;
    private List<SkyBlockItem> shown = SkyBlockItems.bundled().items;
    private boolean elsewhere;
    private boolean loading;
    private int links;

    /**
     * An item viewer on Hypixel, which shows the bundled list at first.
     */
    private final class ShownItems implements ItemData.Viewers {
        @Override
        public boolean isElsewhere() {
            return elsewhere;
        }

        @Override
        public boolean isOutdated() {
            return !elsewhere && !shown.equals(data.list().items);
        }

        @Override
        public boolean reload() {
            if (!loading) shown = data.list().items;
            return !loading;
        }
    }

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        HolderLookup.Provider registries = VanillaRegistries.createWorldLookup();
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(registries).forEach(DataComponentInitializers.PendingComponents::apply);
    }

    @BeforeEach
    void create() {
        web.files.put(Hypixel, answer("MADE_UP_SWORD"));
        data = restart();
    }

    @Test
    @DisplayName("Player is asked once, and nothing is requested")
    void question() {
        play(4);
        assertEquals(List.of(), announced);
        play(60);
        assertEquals(List.of("ask"), announced);

        data = restart();
        play(60);
        config = config.withHypixelRequests(HypixelRequests.Off);
        play(60);
        assertEquals(List.of("ask"), announced);
        config = config.withHypixelRequests(HypixelRequests.Ask);
        play(60);
        assertEquals(List.of("ask", "ask"), announced, "the player went back to the question");
        assertEquals(List.of(), web.requested);
    }

    @Test
    @DisplayName("Nothing is asked or requested outside SkyBlock")
    void elsewhere() {
        for (int i = 0; i < 2000; i++) data.tick(() -> false);
        config = config.withHypixelRequests(HypixelRequests.On).withSkyBlockItems(false);
        play(60);

        assertEquals(List.of(), announced);
        assertEquals(List.of(), web.requested);
    }

    @Test
    @DisplayName("Hypixel's list is requested once after a yes")
    void firstRequest() {
        config = config.withHypixelRequests(HypixelRequests.On);
        play(60);
        assertEquals(List.of(Hypixel), web.requested);
        assertEquals(List.of("guide", "hypixel.updated"), announced);
        assertTrue(data.list().contains("MADE_UP_SWORD"));

        now += 9 * Day;
        data = restart();
        play(60);
        assertEquals(1, web.requested.size());
        assertTrue(data.list().contains("MADE_UP_SWORD"), "the list is kept after a restart");
        assertEquals(1, data.status().hypixelItems());
    }

    @Test
    @DisplayName("Signs of an update request the list again")
    void signs() {
        config = config.withHypixelRequests(HypixelRequests.On);
        play(10);
        data.readMessage(config.versionPrefix() + "0.1");
        play(10);
        assertEquals(1, web.requested.size(), "at most one try per day");

        now += Day;
        play(10);
        assertEquals(2, web.requested.size());
        assertEquals(2, announced.size(), "no new items, so nothing is told");
        assertEquals("0.1", data.status().skyBlockVersion());

        now += Day;
        data.meet(List.of(stack("MADE_UP_SWORD"), stack("PET"), ItemStack.EMPTY, new ItemStack(Items.STONE)));
        play(10);
        assertEquals(2, web.requested.size());
        data.meet(List.of(stack("NEWER:1")));
        play(10);
        assertEquals(3, web.requested.size());

        now += Day;
        data = restart();
        data.meet(List.of(stack("NEWER:1")));
        play(10);
        assertEquals(3, web.requested.size(), "still unknown after a request");
    }

    @Test
    @DisplayName("Patch notes give the newest version")
    void patchNotes() {
        data.readMenu("Patch Notes", List.of(" ", "SkyBlock v0.9", "SkyBlock v0.28", "SkyBlock v0.27.1", "SkyBlock vNext", "Close"));
        assertEquals("0.28", data.status().skyBlockVersion());
        assertEquals("0.28", restart().status().skyBlockVersion());

        data.readMenu("Patch Notes", List.of("SkyBlock v0.28", "SkyBlock v0.3"));
        data.readMenu("Ender Chest (1/9)", List.of("SkyBlock v0.99"));
        assertEquals("0.28", data.status().skyBlockVersion());
        assertEquals(List.of("version"), announced, "only a newer version is told");
    }

    @Test
    @DisplayName("Player is guided to the patch notes once")
    void guide() {
        play(60);
        config = config.withHypixelRequests(HypixelRequests.Off);
        play(60);
        assertEquals(List.of("ask"), announced, "the version is of no use without requests");

        config = config.withHypixelRequests(HypixelRequests.On);
        play(60);
        data = restart();
        play(60);
        assertEquals(List.of("ask", "guide", "hypixel.updated"), announced);
    }

    @Test
    @DisplayName("Player is not guided if the version is known")
    void versionKnown() {
        config = config.withHypixelRequests(HypixelRequests.On);
        data.readMessage(config.versionPrefix() + "0.1");
        play(60);
        assertEquals(List.of("hypixel.updated"), announced);
    }

    @Test
    @DisplayName("Failed request keeps the items and waits a day")
    void failure() {
        config = config.withHypixelRequests(HypixelRequests.On);
        play(10);
        web.offline = true;
        data.readMessage(config.versionPrefix() + "0.1");
        now += Day;
        play(600);
        assertEquals(2, web.requested.size());
        assertTrue(data.list().contains("MADE_UP_SWORD"));

        web.offline = false;
        web.files.put(Hypixel, "{ broken");
        now += Day;
        play(10);
        assertEquals(3, web.requested.size());
        assertTrue(data.list().contains("MADE_UP_SWORD"));
    }

    @Test
    @DisplayName("Requests to Hypixel have a pause between them")
    void pause() {
        data.updateFromHypixel();
        assertTrue(data.isBusy());
        data.updateFromHypixel();
        finishWork();
        data.testHypixel();
        finishWork();
        assertEquals(1, web.requested.size());
        assertEquals(List.of("hypixel.loading", "wait", "hypixel.updated"), announced);

        now += 60_000;
        assertTrue(data.canRequestHypixel());
        data.testHypixel();
        finishWork();
        assertEquals(2, web.requested.size());
    }

    @Test
    @DisplayName("Test of Hypixel's list changes nothing")
    void test() throws IOException {
        web.files.put(Hypixel, answer("MADE_UP_SWORD").replace("IRON_SWORD", "NO_SUCH_THING"));
        data.testHypixel();
        finishWork();

        assertEquals(List.of("test.passed"), announced);
        assertFalse(data.list().contains("MADE_UP_SWORD"));
        assertFalse(Files.exists(folder.resolve("hypixel_items.json")));
        assertTrue(data.hasFailed());
        data.saveFailed();
        assertEquals("MADE_UP_SWORD\n", Files.readString(folder.resolve("api-test.txt")));
    }

    @Test
    @DisplayName("Downloaded list replaces the bundled one")
    void repository() {
        ItemRepositoryTest.fill(web);
        data.updateFromRepository(ItemRepositoryTest.Address, false);
        finishWork();
        assertEquals(1, data.list().items.size());

        data = restart();
        assertTrue(data.status().downloaded());
        data.updateFromRepository(ItemRepositoryTest.Address, false);
        finishWork();
        assertEquals(List.of("repository.updated", "repository.unchanged"), announced);
    }

    @Test
    @DisplayName("Reload is only offered if the items changed")
    void reload() {
        web.files.put(Hypixel, answer("DIAMOND"));
        data.updateFromHypixel();
        finishWork();
        assertEquals(List.of("hypixel.loading", "hypixel.unchanged"), announced);
        assertEquals(0, links);

        now += Day;
        web.files.put(Hypixel, answer("MADE_UP_SWORD"));
        data.updateFromHypixel();
        finishWork();
        assertEquals(1, links);
        assertTrue(data.report().getString().endsWith("storagehint.items.reload.hint"), "the settings screen has a button instead");

        loading = true;
        data.reloadViewers();
        assertTrue(data.isOutdated());
        loading = false;
        data.reloadViewers();
        assertFalse(data.isOutdated());
        data.reloadViewers();
        assertEquals(List.of("reload.busy", "reload.done", "reload.unneeded"), announced.subList(4, 7));
        assertEquals(1, links);

        data.deleteDownloads();
        assertTrue(data.isOutdated(), "the added item is gone again");
    }

    @Test
    @DisplayName("Reload reminder comes once for every change")
    void reminder() {
        data.remindReload();
        assertEquals(List.of(), announced, "nothing has changed");

        data.updateFromHypixel();
        finishWork();
        data.remindReload();
        data.remindReload();
        assertEquals(List.of("hypixel.loading", "hypixel.updated", "reload.reminder"), announced);
        assertEquals(2, links, "the result and the reminder have the links");

        data.reloadViewers();
        data.remindReload();
        data.deleteDownloads();
        data.remindReload();
        assertEquals(List.of("reload.done", "reload.reminder"), announced.subList(3, announced.size()));
    }

    @Test
    @DisplayName("Automatic reload needs no reminder")
    void noReminder() {
        data.updateFromHypixel();
        finishWork();
        config = config.withAutoReload(true);
        data.remindReload();
        assertFalse(announced.contains("reload.reminder"));
    }

    @Test
    @DisplayName("Automatic reload replaces the offer")
    void autoReload() {
        config = config.withAutoReload(true);
        data.updateFromHypixel();
        finishWork();
        assertFalse(data.isOutdated());
        assertEquals(0, links);
        assertEquals("storagehint.items.hypixel.updated", data.report().getString());

        loading = true;
        data.deleteDownloads();
        play(10);
        assertTrue(data.isOutdated());
        loading = false;
        play(10);
        assertFalse(data.isOutdated(), "it is tried again until the viewer is ready");
        assertEquals(1, announced.stream().filter("reload.done"::equals).count());
    }

    @Test
    @DisplayName("Turning automatic reload on applies it at once")
    void autoReloadLater() {
        data.updateFromHypixel();
        finishWork();
        play(10);
        assertTrue(data.isOutdated());

        config = config.withAutoReload(true).withSkyBlockItems(false);
        play(1);
        assertFalse(data.isOutdated());
    }

    @Test
    @DisplayName("Reload is not offered outside Hypixel")
    void reloadElsewhere() {
        elsewhere = true;
        data.updateFromHypixel();
        finishWork();
        assertEquals(0, links);
        assertTrue(data.report().getString().endsWith("storagehint.items.reload.join"));
    }

    @Test
    @DisplayName("HTTP repository is refused unless allowed")
    void httpRepository() {
        assertThrows(IllegalArgumentException.class, () -> data.updateFromRepository("http://example.com/data/1_2", false));
        finishWork();
        assertFalse(data.isBusy());
        assertEquals(List.of(), web.requested);

        data.updateFromRepository("http://example.com/data/1_2", true);
        finishWork();
        assertEquals("http://example.com/data/shas.json", web.requested.getFirst());
    }

    @Test
    @DisplayName("Older or unreadable download is not used")
    void oldDownload() throws IOException {
        Path file = folder.resolve("skyblock_items.json");
        SkyBlockItem item = new SkyBlockItem("WAND", "Wand", "minecraft:stick", null, null, null, false, false);
        Files.writeString(file, new SkyBlockItems(List.of(item), SkyBlockItems.bundled().updated.minusSeconds(1), Map.of()).write("test"));
        assertFalse(restart().status().downloaded());

        Files.writeString(file, new SkyBlockItems(List.of(item), SkyBlockItems.bundled().updated.plusSeconds(1), Map.of()).write("test"));
        assertTrue(restart().status().downloaded());

        Files.writeString(file, "{ broken");
        assertFalse(restart().status().downloaded());
    }

    @Test
    @DisplayName("Deleting goes back to the bundled list")
    void delete() {
        ItemRepositoryTest.fill(web);
        data.updateFromRepository(ItemRepositoryTest.Address, false);
        finishWork();
        data.updateFromHypixel();
        finishWork();
        data.deleteDownloads();

        for (ItemData current : List.of(data, restart())) {
            assertFalse(current.status().downloaded());
            assertEquals(0, current.status().hypixelItems());
            assertNull(current.status().hypixelUpdated());
            assertEquals(SkyBlockItems.bundled().items, current.list().items);
        }
    }

    @Test
    @DisplayName("Bundled list has its date and checksums")
    void bundled() {
        assertTrue(SkyBlockItems.bundled().updated.isAfter(Instant.EPOCH));
        assertEquals(ItemListConverter.Files.size(), SkyBlockItems.bundled().checksums.size());
    }

    private void announce(Component text) {
        announced.add(key(text));
        if (text.getSiblings().stream().anyMatch(part -> part.getStyle().getClickEvent() instanceof ClickEvent.RunCommand(String command) && command.equals("/storagehint items reload"))) links++;
    }

    private ItemData restart() {
        return new ItemData(folder, () -> config, web, work::add, Runnable::run, () -> now, this::announce, new ShownItems());
    }

    /**
     * Spends some seconds in SkyBlock.
     */
    private void play(int seconds) {
        for (int i = 0; i < seconds * 20; i++) {
            data.tick(() -> true);
            finishWork();
        }
        now += seconds * 1000L;
    }

    private void finishWork() {
        while (!work.isEmpty()) work.remove().run();
    }

    private static String key(Component text) {
        return ((TranslatableContents) text.getContents()).getKey().replace("storagehint.items.", "");
    }

    private static String answer(String id) {
        return "{\"success\":true,\"items\":[{\"id\":\"" + id + "\",\"material\":\"IRON_SWORD\",\"name\":\"Made-up Sword\"}]}";
    }

    private static ItemStack stack(String id) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", id);
        ItemStack stack = new ItemStack(Items.STONE);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }
}
