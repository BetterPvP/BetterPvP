package me.mykindos.betterpvp.core.item.command;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Item commands for staff: browsing items, spawning mock items, attuning and reforging held items, and clearing the
 * item viewer's cache.
 */
public final class ItemCommandsFeature extends BaseFeature {

    @Inject
    ItemCommandsFeature(AttunementCommand attunement, ItemsCommand items, MockItemCommand mockItem,
                        ReforgeCommand reforge, RefreshItemCacheCommand refreshItemCache) {
        command(attunement, items, mockItem, reforge, refreshItemCache);
    }
}
