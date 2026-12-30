package io.github.storagehint.client.preview;

import io.github.storagehint.client.preview.OtherPreviews.Feature;
import io.github.storagehint.client.preview.OtherPreviews.Setting;
import io.github.storagehint.client.storage.StoragePage.Kind;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OtherPreviewsTest {
    @SuppressWarnings("unused") // The members are read by reflection.
    public static final class ForeignConfig {
        public static final ForeignConfig INSTANCE = new ForeignConfig();
        public boolean enabled;
        public boolean backpacks = true;

        public static ForeignConfig get() {
            return INSTANCE;
        }

        public boolean isEnabled() {
            return enabled;
        }
    }

    private static final String Owner = ForeignConfig.class.getName();

    @Test
    @DisplayName("Giving way follows the other mod's setting")
    void followsSetting() {
        OtherPreviews others = others(
                new Setting(Owner, "get", "backpacks"),
                new Setting(Owner, "INSTANCE", "isEnabled")
        );

        ForeignConfig.INSTANCE.enabled = false;
        assertEquals(Set.of(), others.activeKinds());
        ForeignConfig.INSTANCE.enabled = true;
        assertEquals(Set.of(Kind.Backpack), others.activeKinds());
    }

    @Test
    @DisplayName("Unreadable setting counts as off")
    void unreadableSetting() {
        assertEquals(Set.of(), others(new Setting("missing.Config", "get")).activeKinds());
        assertEquals(Set.of(), others(new Setting(Owner, "INSTANCE", "renamed")).activeKinds());
        assertEquals(Set.of(), others(new Setting(Owner, "INSTANCE")).activeKinds());
    }

    @Test
    @DisplayName("Mods that are not installed are ignored")
    void missingMod() {
        ForeignConfig.INSTANCE.enabled = true;
        Feature feature = new Feature("foreign", Set.of(Kind.Backpack), List.of(new Setting(Owner, "INSTANCE", "enabled")));

        assertEquals(Set.of(), new OtherPreviews(List.of(feature), _ -> false).activeKinds());
    }

    private static OtherPreviews others(Setting... settings) {
        return new OtherPreviews(List.of(new Feature("foreign", Set.of(Kind.Backpack), List.of(settings))), _ -> true);
    }
}
