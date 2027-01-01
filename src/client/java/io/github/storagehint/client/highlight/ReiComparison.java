package io.github.storagehint.client.highlight;

import io.github.storagehint.client.StorageHintClient;
import me.shedaniel.rei.api.common.entry.comparison.ItemComparatorRegistry;
import me.shedaniel.rei.api.common.plugins.REICommonPlugin;

import java.util.Objects;

/**
 * Lets Roughly Enough Items tell SkyBlock items apart. Without it, items such as enchanted books count as one. Only that
 * mod uses this class.
 */
public final class ReiComparison implements REICommonPlugin {
    @Override
    public void registerItemComparators(ItemComparatorRegistry registry) {
        if (StorageHintClient.notOnHypixel()) return;
        SkyBlockItems list = SkyBlockItems.bundled();
        registry.registerGlobal((_, stack) -> Objects.hashCode(list.id(stack)));
    }
}
