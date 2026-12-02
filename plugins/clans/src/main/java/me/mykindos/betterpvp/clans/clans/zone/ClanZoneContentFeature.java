package me.mykindos.betterpvp.clans.clans.zone;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;

/**
 * Clan region zones placed from Mapper markers in every world.
 */
@PluginAdapter("Mapper")
public final class ClanZoneContentFeature implements Feature {

    private final ClanRegionZoneContent clanRegionZoneContent;

    @Inject
    ClanZoneContentFeature(ClanRegionZoneContent clanRegionZoneContent) {
        this.clanRegionZoneContent = clanRegionZoneContent;
    }

    @Override
    public void enable() {
        clanRegionZoneContent.register();
    }

}
