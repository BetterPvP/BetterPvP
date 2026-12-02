package me.mykindos.betterpvp.core.item.component.impl.socketables;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.Set;

/**
 * Runes and gems: their items, the handlers that make them work, and the settings each one reloads.
 */
public final class SocketablesFeature implements Feature {

    private final Set<Socketable> socketables;
    private final Set<SocketableItem> items;
    private final Set<Listener> handlers;

    @Inject
    SocketablesFeature(Set<Socketable> socketables, Set<SocketableItem> items,
                       @SocketableHandlers Set<Listener> handlers) {
        this.socketables = socketables;
        this.items = items;
        this.handlers = handlers;
    }

    @Override
    public Collection<Listener> listeners() {
        return handlers;
    }

    @Override
    public Collection<Reloadable> reloadables() {
        return socketables.stream()
                .filter(Reloadable.class::isInstance)
                .map(Reloadable.class::cast)
                .toList();
    }

    @Override
    public FeatureContent content() {
        return FeatureContent.builder().items(items.toArray(BaseItem[]::new)).build();
    }
}
