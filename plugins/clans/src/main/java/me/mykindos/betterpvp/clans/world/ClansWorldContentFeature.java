package me.mykindos.betterpvp.clans.world;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.clans.clans.zone.ClanRegionZoneContent;
import me.mykindos.betterpvp.clans.scene.ClansTextDisplayContent;
import me.mykindos.betterpvp.clans.world.aldenmark.Aldenmark;
import me.mykindos.betterpvp.clans.world.camp.CampContent;
import me.mykindos.betterpvp.clans.world.props.WorldProps;
import me.mykindos.betterpvp.clans.world.residents.Residents;
import me.mykindos.betterpvp.clans.world.resource.ResourceNodeContent;
import me.mykindos.betterpvp.clans.world.ship.ShipHelms;
import me.mykindos.betterpvp.clans.world.spawn.Spawn;
import me.mykindos.betterpvp.clans.world.terrain.TerrainZoneContent;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

import java.util.List;

/**
 * What Mapper markers place in the worlds: Aldenmark, Spawn, camps, props, residents, resource nodes, ship helms,
 * clan region zones, text displays and the zones a terrain scan saved. Each registers with the world content service,
 * which loads it into every world it belongs in as that world loads.
 */
@PluginAdapter("Mapper")
public final class ClansWorldContentFeature extends BaseFeature {

    private final List<Runnable> registrations;

    @Inject
    ClansWorldContentFeature(ClanRegionZoneContent clanZones, ClansTextDisplayContent textDisplays, Aldenmark aldenmark,
                             CampContent camps, WorldProps props, Residents residents,
                             ResourceNodeContent resourceNodes, ShipHelms shipHelms, Spawn spawn,
                             TerrainZoneContent terrainZones) {
        this.registrations = List.<Runnable>of(clanZones::register, textDisplays::register, aldenmark::register,
                camps::register, props::register, residents::register, resourceNodes::register, shipHelms::register,
                spawn::register, terrainZones::register);
    }

    @Override
    public void enable() {
        registrations.forEach(Runnable::run);
    }
}
