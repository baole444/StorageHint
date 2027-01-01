package io.github.storagehint.client.highlight;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HighlightColoursTest {
    @Test
    @DisplayName("Starting colours come first, in order")
    void startingColours() {
        assertEquals(HighlightColors.Starting, colours(List.of(), HighlightColors.Starting.size()));
    }

    @Test
    @DisplayName("Full list has no colour twice")
    void unique() {
        assertEquals(HighlightList.MaxEntries, new HashSet<>(colours(List.of(), HighlightList.MaxEntries)).size());
    }

    @Test
    @DisplayName("Colour picked by the player is not given out")
    void pickedColours() {
        List<Integer> automatic = colours(List.of(), 40);
        List<Integer> picked = automatic.subList(6, 40);
        List<Integer> all = colours(picked, HighlightList.MaxEntries);

        assertEquals(HighlightList.MaxEntries, new HashSet<>(all).size());
    }

    @Test
    @DisplayName("Freed starting colour is used again")
    void freedColour() {
        List<Integer> used = colours(List.of(), 10);
        Integer freed = used.remove(2);

        assertEquals(freed, HighlightColors.next(used));
    }

    private static List<Integer> colours(List<Integer> used, int count) {
        List<Integer> colours = new ArrayList<>(used);
        while (colours.size() < count) colours.add(HighlightColors.next(colours));
        return colours;
    }
}
