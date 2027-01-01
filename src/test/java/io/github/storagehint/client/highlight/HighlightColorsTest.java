package io.github.storagehint.client.highlight;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HighlightColorsTest {
    @Test
    @DisplayName("Starting colors come first, in order")
    void startingColors() {
        assertEquals(HighlightColors.Starting, colors(List.of(), HighlightColors.Starting.size()));
    }

    @Test
    @DisplayName("Full list has no color twice")
    void unique() {
        assertEquals(HighlightList.MaxEntries, new HashSet<>(colors(List.of(), HighlightList.MaxEntries)).size());
    }

    @Test
    @DisplayName("Color picked by the player is not given out")
    void pickedColors() {
        List<Integer> automatic = colors(List.of(), 40);
        List<Integer> picked = automatic.subList(6, 40);
        List<Integer> all = colors(picked, HighlightList.MaxEntries);

        assertEquals(HighlightList.MaxEntries, new HashSet<>(all).size());
    }

    @Test
    @DisplayName("Freed starting color is used again")
    void freedColor() {
        List<Integer> used = colors(List.of(), 10);
        Integer freed = used.remove(2);

        assertEquals(freed, HighlightColors.next(used));
    }

    private static List<Integer> colors(List<Integer> used, int count) {
        List<Integer> colors = new ArrayList<>(used);
        while (colors.size() < count) colors.add(HighlightColors.next(colors));
        return colors;
    }
}
