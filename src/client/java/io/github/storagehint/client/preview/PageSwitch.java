package io.github.storagehint.client.preview;

import io.github.storagehint.client.storage.StoragePage;

import java.util.List;
import java.util.function.Predicate;
import java.util.stream.IntStream;

/**
 * Chooses which page to show for a menu entry that stands for every page of one kind.
 */
final class PageSwitch {
    /**
     * Whether the last frame showed a page that has another one to switch to. Switching does nothing otherwise.
     */
    boolean visible;

    /**
     * Every page of the kind, whether it is saved or not.
     */
    final List<StoragePage> pages;

    private int chosen;

    PageSwitch(StoragePage.Kind kind) {
        pages = IntStream.rangeClosed(1, kind.count).mapToObj(number -> new StoragePage(kind, number)).toList();
    }

    /**
     * Finds the page to show, and marks it as shown in this frame.
     * @param isSaved tests whether a page has a preview; the others are skipped
     * @return the page, which is the first one if none has a preview
     */
    StoragePage shown(Predicate<StoragePage> isSaved) {
        List<StoragePage> saved = pages.stream().filter(isSaved).toList();
        visible = saved.size() > 1;
        return saved.isEmpty() ? pages.getFirst() : saved.get(chosen % saved.size());
    }

    void next() {
        if (visible) chosen = (chosen + 1) % pages.size();
    }

    void reset() {
        visible = false;
        chosen = 0;
    }
}
