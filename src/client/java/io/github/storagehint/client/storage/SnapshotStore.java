package io.github.storagehint.client.storage;

import io.github.storagehint.client.StorageHintClient;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.resources.RegistryOps;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Keeps the snapshots of one profile in memory and on disk.
 * <p>
 * After {@link #awaitProfile()}, changes are held in memory until {@link #confirmProfile()} tells which profile they belong to.
 * They can already be read, but are not written to disk.
 * <p>
 * Methods must be called from the client thread. File access happens in the background, in the order it was requested.
 */
public final class SnapshotStore {
    private static final int CloseTimeoutSeconds = 5;
    /**
     * The memory that reading one file may take. A page of items with long descriptions can exceed Minecraft's default of 2 MiB.
     */
    private static final long MaxPageBytes = 32L * 1024 * 1024;

    private final Path root;
    private final Executor clientThread;
    private final ExecutorService fileThread = Executors.newSingleThreadExecutor(Thread.ofPlatform().name("Storage Hint files").daemon().factory());

    /**
     * Changes made while the profile is unconfirmed. An empty value stands for a removed snapshot.
     */
    private final Map<StoragePage, Optional<PageSnapshot>> held = new HashMap<>();

    private @Nullable Profile open;
    private boolean confirmed;

    /**
     * @param changed the pages saved or removed since the profile was opened
     */
    private record Profile(Path folder, RegistryOps<Tag> ops, Map<StoragePage, PageSnapshot> snapshots, Set<StoragePage> changed) {
        private Path file(StoragePage page) {
            return folder.resolve(page.id() + ".nbt");
        }
    }

    /**
     * Creates a store with no profile open.
     * @param root the folder that holds every account's snapshots
     * @param clientThread runs tasks on the client thread
     */
    public SnapshotStore(Path root, Executor clientThread) {
        this.root = root;
        this.clientThread = clientThread;
    }

    /**
     * Opens a profile and loads its snapshots in the background. Held changes stay held. If the same profile was
     * open already, its snapshots can still be read while they load again.
     * @param account the player's account ID
     * @param profile the SkyBlock profile ID
     * @param registries the registries of the current connection
     */
    public void openProfile(UUID account, UUID profile, HolderLookup.Provider registries) {
        Path folder = root.resolve(account.toString()).resolve(profile.toString());
        Map<StoragePage, PageSnapshot> known = open != null && open.folder.equals(folder) ? open.snapshots : Map.of();
        Profile opened = new Profile(folder, registries.createSerializationContext(NbtOps.INSTANCE), new HashMap<>(known), new HashSet<>());
        open = opened;
        fileThread.execute(() -> {
            Map<StoragePage, PageSnapshot> loaded = readAll(opened);
            clientThread.execute(() -> addLoaded(opened, loaded));
        });
    }

    /**
     * Closes the open profile and drops held changes. Requested writes still finish.
     */
    public void closeProfile() {
        open = null;
        awaitProfile();
    }

    /**
     * Holds changes from now on, until the profile is confirmed. Changes that are already held are dropped.
     */
    public void awaitProfile() {
        confirmed = false;
        held.clear();
    }

    /**
     * Confirms that the open profile is the active one, and applies held changes to it.
     */
    public void confirmProfile() {
        confirmed = true;
        held.forEach((page, snapshot) -> snapshot.ifPresentOrElse(present -> put(page, present), () -> remove(page)));
        held.clear();
    }

    /**
     * Finds the snapshot of a page.
     * @param page the page
     * @return the snapshot, or {@code null} if there is none
     */
    public @Nullable PageSnapshot get(StoragePage page) {
        Optional<PageSnapshot> change = held.get(page);
        if (change != null) return change.orElse(null);
        return open == null ? null : open.snapshots.get(page);
    }

    /**
     * Saves the snapshot of a page, or holds it while the profile is unconfirmed.
     * @param page the page
     * @param snapshot the snapshot
     */
    public void put(StoragePage page, PageSnapshot snapshot) {
        if (!confirmed) {
            held.put(page, Optional.of(snapshot));
            return;
        }
        Profile profile = open;
        if (profile == null) return;
        profile.snapshots.put(page, snapshot);
        profile.changed.add(page);
        fileThread.execute(() -> write(profile, page, snapshot));
    }

    /**
     * Deletes the snapshot of a page, if there is one, or holds the deletion while the profile is unconfirmed.
     * @param page the page
     */
    public void remove(StoragePage page) {
        if (!confirmed) {
            held.put(page, Optional.empty());
            return;
        }
        Profile profile = open;
        if (profile == null) return;
        boolean first = profile.changed.add(page);
        if (profile.snapshots.remove(page) == null && !first) return;
        fileThread.execute(() -> delete(profile.file(page)));
    }

    /**
     * Finishes requested writes and stops the store. It cannot be used afterwards.
     */
    public void close() {
        open = null;
        fileThread.shutdown();
        try {
            if (fileThread.awaitTermination(CloseTimeoutSeconds, TimeUnit.SECONDS)) StorageHintClient.Log.info("Storage Hint's file thread has stopped");
            else StorageHintClient.Log.warn("Storage Hint's file thread is still running, some previews may not be saved");
        } catch (InterruptedException e) {
            StorageHintClient.Log.warn("Storage Hint was interrupted while closing, some previews may not be saved");
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Adds snapshots from disk, unless the page changed while they were loading.
     */
    private static void addLoaded(Profile profile, Map<StoragePage, PageSnapshot> loaded) {
        loaded.forEach((page, snapshot) -> {
            if (!profile.changed.contains(page)) profile.snapshots.put(page, snapshot);
        });
    }

    private static Map<StoragePage, PageSnapshot> readAll(Profile profile) {
        Map<StoragePage, PageSnapshot> loaded = new HashMap<>();
        for (StoragePage.Kind kind : StoragePage.Kind.values()) {
            for (int number = 1; number <= kind.count; number++) {
                StoragePage page = new StoragePage(kind, number);
                PageSnapshot snapshot = read(profile, page);
                if (snapshot != null) loaded.put(page, snapshot);
            }
        }
        return loaded;
    }

    private static @Nullable PageSnapshot read(Profile profile, StoragePage page) {
        Path file = profile.file(page);
        if (Files.notExists(file)) return null;
        try {
            CompoundTag tag = NbtIo.readCompressed(file, NbtAccounter.create(MaxPageBytes));
            return PageSnapshot.FileCodec.parse(profile.ops, tag).getOrThrow();
        } catch (IOException | RuntimeException e) {
            StorageHintClient.Log.warn("Ignoring unreadable storage preview {}", file, e);
            return null;
        }
    }

    private static void write(Profile profile, StoragePage page, PageSnapshot snapshot) {
        Path file = profile.file(page);
        try {
            Files.createDirectories(profile.folder);
            CompoundTag tag = (CompoundTag) PageSnapshot.FileCodec.encodeStart(profile.ops, snapshot).getOrThrow();
            Path temporary = profile.folder.resolve(page.id() + ".tmp");
            NbtIo.writeCompressed(tag, temporary);
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException | RuntimeException e) {
            StorageHintClient.Log.error("Could not save storage preview {}", file, e);
        }
    }

    private static void delete(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            StorageHintClient.Log.error("Could not delete storage preview {}", file, e);
        }
    }
}
