package io.github.storagehint.client.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.OptionalInt;

import static org.junit.jupiter.api.Assertions.*;

class TitleTemplateTest {
    private static final TitleTemplate EnderChest = new TitleTemplate(StorageHintConfig.Default.enderChestTitle());
    private static final TitleTemplate Backpack = new TitleTemplate(StorageHintConfig.Default.backpackTitle());

    @Test
    @DisplayName("Default titles read the page number")
    void defaultTitles() {
        assertEquals(OptionalInt.of(1), EnderChest.page("Ender Chest (1/3)"));
        assertEquals(OptionalInt.of(1), Backpack.page("Greater Backpack (Slot #1)"));
        assertEquals(OptionalInt.of(18), Backpack.page("Jumbo Backpack (Slot #18)"));
    }

    @Test
    @DisplayName("Unrelated titles do not match")
    void unrelatedTitles() {
        assertTrue(EnderChest.page("Ender Chest").isEmpty(), "vanilla ender chest");
        assertTrue(EnderChest.page("My Ender Chest (1/3)").isEmpty(), "text before the title");
        assertTrue(Backpack.page("Backpack (Slot #x)").isEmpty(), "no number");
        assertTrue(Backpack.page("Backpack (Slot #99999999999)").isEmpty(), "number too long");
        assertFalse(new TitleTemplate("Storage").matches("Storage Unit"), "text after the title");
    }

    @Test
    @DisplayName("Edited title treats symbols literally")
    void editedTitle() {
        TitleTemplate edited = new TitleTemplate("[Vault] {page}+ of *");
        assertEquals(OptionalInt.of(7), edited.page("[Vault] 7+ of 9"));
        assertTrue(edited.page("V 7 of 9").isEmpty());
    }

    @Test
    @DisplayName("Template checks require the right page token")
    void templateChecks() {
        assertTrue(TitleTemplate.isPageTemplate("Page {page}"));
        assertFalse(TitleTemplate.isPageTemplate("Page"));
        assertFalse(TitleTemplate.isPageTemplate("{page} of {page}"));
        assertTrue(TitleTemplate.isPlainTemplate("Storage"));
        assertFalse(TitleTemplate.isPlainTemplate(" "));
        assertFalse(TitleTemplate.isPlainTemplate("Storage {page}"));
    }

    @Test
    @DisplayName("Default sidebar title matches only SkyBlock")
    void sidebarTitle() {
        TitleTemplate sidebar = new TitleTemplate(StorageHintConfig.Default.sidebarTitle());
        for (String title : List.of("SKYBLOCK", "SKYBLOCK CO-OP", "SKYBLOCK GUEST", "SKIBLOCK")) assertTrue(sidebar.matches(title), title);
        for (String title : List.of("HYPIXEL", "HOUSING", "SKYWARS", "BED WARS", "")) assertFalse(sidebar.matches(title), title);
    }

    @Test
    @DisplayName("Template with too many wildcards is rejected")
    void tooManyWildcards() {
        assertTrue(TitleTemplate.isPlainTemplate("*a*a*"));
        assertFalse(TitleTemplate.isPlainTemplate("*a*a*a*"));
        assertTrue(TitleTemplate.isPageTemplate("*a*a*{page}"));
        assertFalse(TitleTemplate.isPageTemplate("*a*a*a*{page}"));
    }

    @Test
    @DisplayName("Slowest allowed title is matched quickly")
    void slowTitle() {
        TitleTemplate slowest = new TitleTemplate("*a*a*a({page})");
        String longest = "a".repeat(TitleTemplate.MaxTitleLength);

        assertTimeoutPreemptively(Duration.ofSeconds(1), () -> assertTrue(slowest.page(longest).isEmpty()));
    }

    @Test
    @DisplayName("Overlong title does not match")
    void overlongTitle() {
        String padding = "x".repeat(TitleTemplate.MaxTitleLength);

        assertFalse(new TitleTemplate("*").matches(padding + "x"));
        assertTrue(new TitleTemplate("*{page}").page(padding + "1").isEmpty());
    }
}
