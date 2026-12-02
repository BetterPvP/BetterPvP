package me.mykindos.betterpvp.core.framework.economy;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Coins dropped on death and picked up again.
 */
public final class CoinsFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    CoinsFeature(CoinDeathListener coinDeathListener, CoinPickupListener coinPickupListener) {
        this.listeners = List.of(coinDeathListener, coinPickupListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
