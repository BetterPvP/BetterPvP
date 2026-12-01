package me.mykindos.betterpvp.core.trade;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Keeping live trades ticking, and ending a trade when a player leaves or dies or the plugin stops.
 */
public final class TradingFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    TradingFeature(TradeListener tradeListener) {
        this.listeners = List.of(tradeListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
