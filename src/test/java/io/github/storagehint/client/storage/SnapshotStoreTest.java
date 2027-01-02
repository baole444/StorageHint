package io.github.storagehint.client.storage;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import io.github.storagehint.client.storage.StoragePage.Kind;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class SnapshotStoreTest {
    private static final UUID Account = new UUID(0, 1);
    private static final UUID ProfileA = new UUID(0, 2);
    private static final UUID ProfileB = new UUID(0, 3);
    private static final StoragePage Page = new StoragePage(Kind.EnderChest, 2);

    private static HolderLookup.Provider registries;

    @TempDir
    Path root;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        registries = VanillaRegistries.createWorldLookup();
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(registries).forEach(DataComponentInitializers.PendingComponents::apply);
    }

    @Test
    @DisplayName("Snapshot survives a restart")
    void restart() {
        ItemStack named = stack(Items.DIAMOND, 34);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Flawless Gem"));
        save(ProfileA, page(named, ItemStack.EMPTY, stack(Items.STICK, 1)));

        PageSnapshot loaded = load(ProfileA);
        assertNotNull(loaded);
        assertEquals(1, loaded.rows());
        assertTrue(ItemStack.matches(named, loaded.items.get(0)), "name and count are kept");
        assertTrue(loaded.items.get(1).isEmpty());
        assertTrue(loaded.items.get(2).is(Items.STICK));
    }

    @Test
    @DisplayName("Empty page is saved as an empty page")
    void emptyPage() {
        save(ProfileA, page());

        PageSnapshot loaded = load(ProfileA);
        assertNotNull(loaded);
        assertTrue(loaded.combined.isEmpty());
    }

    @Test
    @DisplayName("Profiles do not share snapshots")
    void profilesAreSeparate() {
        save(ProfileA, page(stack(Items.DIAMOND, 1)));

        assertNull(load(ProfileB));
    }

    @Test
    @DisplayName("Closing the profile drops unconfirmed changes")
    void closedProfile() throws IOException {
        SnapshotStore store = open(ProfileA);
        store.awaitProfile();
        store.put(Page, page(stack(Items.DIAMOND, 1)));
        store.closeProfile();
        assertNull(store.get(Page));
        store.close();

        assertTrue(files().isEmpty());
    }

    @Test
    @DisplayName("Previews stay while the profile is unconfirmed")
    void unconfirmedPreview() {
        SnapshotStore store = open(ProfileA);
        store.confirmProfile();
        store.put(Page, page(stack(Items.DIAMOND, 1)));
        store.awaitProfile();

        assertNotNull(store.get(Page));
        store.close();
    }

    @Test
    @DisplayName("Unconfirmed page shows but is not written")
    void unconfirmedPage() throws IOException {
        SnapshotStore store = open(ProfileA);
        store.put(Page, page(stack(Items.DIAMOND, 1)));
        assertNotNull(store.get(Page));
        store.close();

        assertTrue(files().isEmpty());
    }

    @Test
    @DisplayName("Unconfirmed page is saved to the confirmed profile")
    void profileSwitch() {
        save(ProfileA, page(stack(Items.DIAMOND, 1)));

        SnapshotStore store = open(ProfileA);
        store.put(Page, page(stack(Items.STICK, 2)));
        store.openProfile(Account, ProfileB, registries);
        store.confirmProfile();
        store.close();

        assertTrue(load(ProfileA).items.getFirst().is(Items.DIAMOND), "old profile is untouched");
        assertTrue(load(ProfileB).items.getFirst().is(Items.STICK), "new profile gets the page");
    }

    @Test
    @DisplayName("Page opened before the first profile message is saved")
    void firstMessage() {
        SnapshotStore store = new SnapshotStore(root, Runnable::run);
        store.put(Page, page(stack(Items.DIAMOND, 1)));
        store.openProfile(Account, ProfileA, registries);
        store.confirmProfile();
        store.close();

        assertNotNull(load(ProfileA));
    }

    @Test
    @DisplayName("Unconfirmed removal hides the page until confirmed")
    void unconfirmedRemoval() throws IOException {
        SnapshotStore store = open(ProfileA);
        store.confirmProfile();
        store.put(Page, page(stack(Items.DIAMOND, 1)));
        store.awaitProfile();
        store.remove(Page);
        assertNull(store.get(Page));
        store.confirmProfile();
        store.close();

        assertTrue(files().isEmpty());
    }

    @Test
    @DisplayName("Removed snapshot is deleted from disk")
    void remove() throws IOException {
        SnapshotStore store = open(ProfileA);
        store.confirmProfile();
        store.put(Page, page(stack(Items.DIAMOND, 1)));
        store.remove(Page);
        store.close();

        assertTrue(files().isEmpty());
    }

    @Test
    @DisplayName("Page removed while loading stays removed")
    void removeWhileLoading() throws IOException {
        save(ProfileA, page(stack(Items.DIAMOND, 1)));

        List<Runnable> clientTasks = Collections.synchronizedList(new ArrayList<>());
        SnapshotStore store = new SnapshotStore(root, clientTasks::add);
        store.openProfile(Account, ProfileA, registries);
        store.confirmProfile();
        waitFor(clientTasks);
        store.remove(Page);
        clientTasks.forEach(Runnable::run);

        assertNull(store.get(Page));
        store.close();
        assertTrue(files().isEmpty());
    }

    @Test
    @DisplayName("Previews stay while the same profile reloads")
    void reload() {
        List<Runnable> clientTasks = Collections.synchronizedList(new ArrayList<>());
        SnapshotStore store = openSaved(clientTasks);
        PageSnapshot before = store.get(Page);
        assertNotNull(before);

        store.awaitProfile();
        store.openProfile(Account, ProfileA, registries);
        assertSame(before, store.get(Page), "shown while loading");

        runNext(clientTasks);
        assertNotNull(store.get(Page));
        assertNotSame(before, store.get(Page), "replaced by the loaded one");
        store.close();
    }

    @Test
    @DisplayName("Page changed during a reload keeps the change")
    void changeWhileReloading() {
        List<Runnable> clientTasks = Collections.synchronizedList(new ArrayList<>());
        SnapshotStore store = openSaved(clientTasks);
        store.openProfile(Account, ProfileA, registries);
        waitFor(clientTasks);
        store.confirmProfile();
        store.put(Page, page(stack(Items.STICK, 1)));
        runNext(clientTasks);

        PageSnapshot kept = store.get(Page);
        assertNotNull(kept);
        assertTrue(kept.items.getFirst().is(Items.STICK));
        store.close();
    }

    @Test
    @DisplayName("Loading profile does not show the previous one")
    void otherProfileWhileLoading() {
        List<Runnable> clientTasks = Collections.synchronizedList(new ArrayList<>());
        SnapshotStore store = openSaved(clientTasks);
        store.openProfile(Account, ProfileB, registries);

        assertNull(store.get(Page));
        store.close();
    }

    @Test
    @DisplayName("Damaged file counts as no data")
    void damagedFile() throws IOException {
        save(ProfileA, page(stack(Items.DIAMOND, 1)));
        Files.writeString(files().getFirst(), "damaged");

        assertNull(load(ProfileA));
    }

    @Test
    @DisplayName("Page of long item descriptions survives a restart")
    void largePage() {
        MutableComponent line = Component.empty();
        for (int part = 0; part < 6; part++) line.append(Component.literal("Part " + part).withStyle(ChatFormatting.GRAY));

        ItemStack described = stack(Items.DIAMOND_SWORD, 1);
        described.set(DataComponents.LORE, new ItemLore(Collections.nCopies(40, line)));
        save(ProfileA, page(Collections.nCopies(45, described).toArray(ItemStack[]::new)));

        PageSnapshot loaded = load(ProfileA);
        assertNotNull(loaded);
        assertTrue(ItemStack.matches(described, loaded.items.getLast()));
    }

    @Test
    @DisplayName("Oversized stack is saved as the largest valid one")
    void oversizedStack() {
        ItemStack named = stack(Items.DIAMOND, 1000);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Flawless Gem"));
        save(ProfileA, page(named, stack(Items.STICK, 1)));

        PageSnapshot loaded = load(ProfileA);
        assertNotNull(loaded);
        assertTrue(ItemStack.matches(named.copyWithCount(99), loaded.items.get(0)), "name is kept");
        assertTrue(loaded.items.get(1).is(Items.STICK));
    }

    @Test
    @DisplayName("Invalid item keeps its type and the rest of the page")
    void invalidItem() {
        ItemStack invalid = stack(Items.DIAMOND, 5);
        invalid.set(DataComponents.MAX_STACK_SIZE, 1000);
        save(ProfileA, page(invalid, stack(Items.STICK, 1)));

        PageSnapshot loaded = load(ProfileA);
        assertNotNull(loaded);
        assertTrue(ItemStack.matches(stack(Items.DIAMOND, 5), loaded.items.get(0)));
        assertTrue(loaded.items.get(1).is(Items.STICK));
    }

    @Test
    @DisplayName("Unknown format version is rejected")
    void unknownVersion() {
        JsonObject json = new JsonObject();
        json.addProperty("version", 999);
        json.add("items", PageSnapshot.FileCodec.encodeStart(registries.createSerializationContext(JsonOps.INSTANCE), page()).getOrThrow().getAsJsonObject().get("items"));

        assertTrue(PageSnapshot.FileCodec.parse(registries.createSerializationContext(JsonOps.INSTANCE), json).isError());
    }

    @Test
    @DisplayName("Identical items combine, different ones do not")
    void combine() {
        ItemStack named = stack(Items.DIAMOND, 1);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Special"));
        PageSnapshot snapshot = page(stack(Items.DIAMOND, 64), stack(Items.STICK, 1), named, stack(Items.DIAMOND, 64));

        assertEquals(List.of(128, 1, 1), snapshot.combined.stream().map(PageSnapshot.Entry::count).toList());
    }

    private void save(UUID profile, PageSnapshot snapshot) {
        SnapshotStore store = open(profile);
        store.confirmProfile();
        store.put(Page, snapshot);
        store.close();
    }

    private SnapshotStore open(UUID profile) {
        SnapshotStore store = new SnapshotStore(root, Runnable::run);
        store.openProfile(Account, profile, registries);
        return store;
    }

    /**
     * Opens a profile that has a saved page, and waits until it is loaded.
     */
    private SnapshotStore openSaved(List<Runnable> clientTasks) {
        save(ProfileA, page(stack(Items.DIAMOND, 1)));
        SnapshotStore store = new SnapshotStore(root, clientTasks::add);
        store.openProfile(Account, ProfileA, registries);
        runNext(clientTasks);
        return store;
    }

    private static void runNext(List<Runnable> tasks) {
        waitFor(tasks);
        tasks.removeFirst().run();
    }

    private PageSnapshot load(UUID profile) {
        List<Runnable> clientTasks = Collections.synchronizedList(new ArrayList<>());
        SnapshotStore store = new SnapshotStore(root, clientTasks::add);
        store.openProfile(Account, profile, registries);
        waitFor(clientTasks);
        clientTasks.forEach(Runnable::run);
        PageSnapshot loaded = store.get(Page);
        store.close();
        return loaded;
    }

    private static void waitFor(List<Runnable> tasks) {
        long deadline = System.nanoTime() + 5_000_000_000L;
        while (tasks.isEmpty() && System.nanoTime() < deadline) Thread.onSpinWait();
    }

    private List<Path> files() throws IOException {
        try (Stream<Path> files = Files.walk(root)) {
            return files.filter(Files::isRegularFile).toList();
        }
    }

    private static ItemStack stack(Item item, int count) {
        return new ItemStack(item, count);
    }

    private static PageSnapshot page(ItemStack... stacks) {
        List<ItemStack> items = new ArrayList<>(List.of(stacks));
        while (items.size() < PageSnapshot.Columns) items.add(ItemStack.EMPTY);

        return new PageSnapshot(items);
    }
}
