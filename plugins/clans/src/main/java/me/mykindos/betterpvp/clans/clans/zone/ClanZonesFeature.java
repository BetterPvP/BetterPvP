package me.mykindos.betterpvp.clans.clans.zone;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Clan territories as zones: the zone manager learns them, and players' game mode follows the zone they stand in.
 */
public final class ClanZonesFeature extends BaseFeature {

    private final ClanZoneProvider clanZoneProvider;

    @Inject
    ClanZonesFeature(ClanZoneProvider clanZoneProvider, ZoneGameModeListener zoneGameModeListener) {
        listen(clanZoneProvider);
        tick(zoneGameModeListener);
        this.clanZoneProvider = clanZoneProvider;
    }

    @Override
    public void enable() {
        clanZoneProvider.register();
    }

}
