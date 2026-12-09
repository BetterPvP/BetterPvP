package me.mykindos.betterpvp.clans.clans.map;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.clans.clans.map.commands.MapCommand;
import me.mykindos.betterpvp.clans.clans.map.listeners.MapCursorListener;
import me.mykindos.betterpvp.clans.clans.map.listeners.MapLandmarkListener;
import me.mykindos.betterpvp.clans.clans.map.listeners.MapListener;
import me.mykindos.betterpvp.clans.clans.map.terrain.MapTerrainService;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * The clan map: the {@code /map} item, its terrain, cursors and landmarks, and the zone styles it tints with.
 */
public final class MapFeature extends BaseFeature {

    @Inject
    MapFeature(MapListener mapListener, MapCursorListener cursorListener, MapLandmarkListener landmarkListener,
               MapTerrainService terrainService, MapCommand mapCommand, MapZoneStyleRegistry styleRegistry) {
        listen(mapListener, cursorListener, landmarkListener, terrainService);
        command(mapCommand);
        reload(styleRegistry);
    }

}
