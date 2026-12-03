package me.mykindos.betterpvp.clans.auctionhouse;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * The clan rules of the auction house, and delivery of sold items and proceeds to clans.
 */
@PluginAdapter("Shops")
public final class ClanAuctionsFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    ClanAuctionsFeature(ClansAuctionListener auctionListener) {
        this.listeners = List.of(auctionListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
