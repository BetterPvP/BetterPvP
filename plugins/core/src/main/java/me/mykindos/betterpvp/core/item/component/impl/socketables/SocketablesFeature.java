package me.mykindos.betterpvp.core.item.component.impl.socketables;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import org.bukkit.event.Listener;

import java.util.Set;

/**
 * Runes and gems: their items, the handlers that make them work, and the settings each one reloads.
 */
public final class SocketablesFeature extends BaseFeature {

    @Inject
    SocketablesFeature(Set<Socketable> socketables, Set<SocketableItem> items,
                       @SocketableHandlers Set<Listener> handlers) {
        listen(handlers);
        reloadAny(socketables);
        provide().items(items);
    }
}
