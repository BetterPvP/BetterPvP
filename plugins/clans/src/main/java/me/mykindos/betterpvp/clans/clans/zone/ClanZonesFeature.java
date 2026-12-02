package me.mykindos.betterpvp.clans.clans.zone;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Clan territories as zones: the zone manager learns them, and players' game mode follows the zone they stand in.
 */
public final class ClanZonesFeature implements Feature {

    private final List<Listener> listeners;
    private final ClanZoneProvider clanZoneProvider;
    private final ZoneGameModeListener zoneGameModeListener;

    @Inject
    ClanZonesFeature(ClanZoneProvider clanZoneProvider, ZoneGameModeListener zoneGameModeListener) {
        this.listeners = List.of(clanZoneProvider);
        this.zoneGameModeListener = zoneGameModeListener;
        this.clanZoneProvider = clanZoneProvider;
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public Collection<Object> tickers() {
        return List.of(zoneGameModeListener);
    }

    @Override
    public void enable() {
        clanZoneProvider.register();
    }

}
