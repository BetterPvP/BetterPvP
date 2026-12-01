package me.mykindos.betterpvp.core.framework;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.hat.HatProtocol;
import me.mykindos.betterpvp.core.framework.sidebar.SidebarController;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Packet hats, which show a player's hat item to others, and the per-player sidebar and HUD.
 */
public final class HatsAndSidebarsFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    HatsAndSidebarsFeature(HatProtocol hats, SidebarController sidebars) {
        this.listeners = List.of(hats, sidebars);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
