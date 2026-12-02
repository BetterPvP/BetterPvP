package me.mykindos.betterpvp.core.item.command;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;

import java.util.Collection;
import java.util.List;

/**
 * Item commands for staff: browsing items, spawning mock items, attuning and reforging held items, and clearing the
 * item viewer's cache.
 */
public final class ItemCommandsFeature implements Feature {

    private final List<Command> commands;

    @Inject
    ItemCommandsFeature(AttunementCommand attunement, ItemsCommand items, MockItemCommand mockItem,
                        ReforgeCommand reforge, RefreshItemCacheCommand refreshItemCache) {
        this.commands = List.of(attunement, items, mockItem, reforge, refreshItemCache);
    }

    @Override
    public Collection<Command> commands() {
        return commands;
    }
}
