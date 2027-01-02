package io.github.storagehint.client.highlight;

import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Decides when Hypixel's list of items should be requested again.
 * <p>
 * The first request is always due, later ones only after a sign of a SkyBlock update. It is saved as a whole.
 */
final class UpdateSigns {
    private static final long Day = 86_400_000L;
    private static final Pattern Version = Pattern.compile("\\d{1,6}(\\.\\d{1,6}){0,5}");

    private final Set<String> unknown = new HashSet<>();
    private final transient Set<String> met = new HashSet<>();
    private @Nullable String version;
    private boolean due = true;
    private long lastTry;

    /**
     * Returns the last SkyBlock version that was seen.
     * @return the version, or {@code null} if none was seen yet
     */
    @Nullable String version() {
        return version;
    }

    /**
     * Returns whether the list was never requested.
     * @return whether there was no try yet
     */
    boolean isFirst() {
        return lastTry == 0;
    }

    /**
     * Reads a text, which can name a SkyBlock version. A newer one than before is a sign of an update.
     * @param text the text, without formatting codes
     * @param prefix the text before the version
     * @return whether a newer version was seen
     */
    boolean readVersion(String text, String prefix) {
        String line = text.strip();
        if (!line.startsWith(prefix)) return false;
        Matcher found = Version.matcher(line.substring(prefix.length()).stripLeading());
        if (!found.lookingAt() || version != null && compare(found.group(), version) <= 0) return false;
        version = found.group();
        due = true;
        return true;
    }

    /**
     * Notes that the player has met an item that is not in the lists.
     * <p>
     * This is a sign of an update, unless the item was already unknown after the last request.
     * @param id the ID of the item
     */
    void met(String id) {
        met.add(id);
        if (!unknown.contains(id)) due = true;
    }

    /**
     * Returns whether the list should be requested now.
     * @param now the time in milliseconds
     * @return whether there was a sign, and no try within the last day
     */
    boolean isRequestDue(long now) {
        return due && Math.abs(now - lastTry) >= Day;
    }

    /**
     * Notes that the list is being requested.
     * @param now the time in milliseconds
     */
    void tried(long now) {
        lastTry = now;
    }

    /**
     * Notes that the list was loaded. An item that is still unknown is no longer a sign of an update.
     * @param isListed tests whether an ID is in the lists
     */
    void loaded(Predicate<String> isListed) {
        due = false;
        unknown.addAll(met);
        unknown.removeIf(isListed);
        met.clear();
    }

    private static int compare(String a, String b) {
        return Arrays.compare(numbers(a), numbers(b));
    }

    private static int[] numbers(String version) {
        return Arrays.stream(version.split("\\.")).mapToInt(Integer::parseInt).toArray();
    }
}
