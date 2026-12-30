package io.github.storagehint.client;

import io.github.storagehint.client.config.TitleTemplate;
import org.jspecify.annotations.Nullable;

/**
 * Tells whether the player is in SkyBlock. Hypixel's own answer counts if there is one, otherwise the title of the sidebar.
 */
final class SkyBlockCheck {
    /**
     * The title of the sidebar in SkyBlock.
     */
    TitleTemplate sidebar;
    /**
     * Whether Hypixel said that the current server is a SkyBlock one, or {@code null} if it has not said.
     */
    volatile @Nullable Boolean reported;

    SkyBlockCheck(TitleTemplate sidebar) {
        this.sidebar = sidebar;
    }

    /**
     * Tests whether the player is in SkyBlock.
     * @param sidebarTitle the title of the sidebar without formatting codes, or {@code null} if there is no sidebar
     * @return whether the player is in SkyBlock
     */
    boolean test(@Nullable String sidebarTitle) {
        Boolean answer = reported;
        if (answer != null) return answer;

        return sidebarTitle != null && sidebar.matches(sidebarTitle);
    }
}
