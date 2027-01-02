package io.github.storagehint.client.highlight;

import io.github.storagehint.client.StorageHintClient;

/**
 * The item viewers that are ready to use, as one.
 */
final class ActiveViewers implements ItemData.Viewers {
    @Override
    public boolean isElsewhere() {
        return StorageHintClient.notOnHypixel();
    }

    /**
     * REI keeps the SkyBlock items after the player has left Hypixel, and cannot reload without a world. Both viewers load
     * again on joining anyway.
     */
    @Override
    public boolean isOutdated() {
        return !isElsewhere() && ItemViewer.Active.stream().anyMatch(ItemViewer::isOutdated);
    }

    @Override
    public boolean reload() {
        boolean done = true;
        for (ItemViewer viewer : ItemViewer.Active) done &= viewer.reload();
        return done;
    }
}
