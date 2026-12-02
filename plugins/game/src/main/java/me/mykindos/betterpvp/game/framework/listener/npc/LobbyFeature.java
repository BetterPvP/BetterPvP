package me.mykindos.betterpvp.game.framework.listener.npc;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.game.framework.listener.GameSidebarListener;
import me.mykindos.betterpvp.game.framework.manager.PlayerListManager;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * The kit and team selectors in the waiting lobby, the sidebar and the tab list.
 */
public final class LobbyFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    LobbyFeature(KitSelectorListener kitSelectorListener,
            TeamSelectorListener teamSelectorListener,
            GameSidebarListener gameSidebarListener,
            PlayerListManager playerListManager) {
        this.listeners = List.of(kitSelectorListener, teamSelectorListener, gameSidebarListener, playerListManager);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
