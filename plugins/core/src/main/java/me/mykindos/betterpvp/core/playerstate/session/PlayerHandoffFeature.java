package me.mykindos.betterpvp.core.playerstate.session;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Each player's lease and saved state across servers: claimed as they log in, saved and released when they quit or the
 * server drains, kept alive by a heartbeat, and saved every minute while they play.
 */
public final class PlayerHandoffFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    PlayerHandoffFeature(PlayerHandoffListener playerHandoffListener) {
        this.listeners = List.of(playerHandoffListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
