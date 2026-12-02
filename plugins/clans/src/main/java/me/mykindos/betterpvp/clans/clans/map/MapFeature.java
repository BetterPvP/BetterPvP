package me.mykindos.betterpvp.clans.clans.map;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.clans.clans.map.commands.MapCommand;
import me.mykindos.betterpvp.clans.clans.map.listeners.MapCursorListener;
import me.mykindos.betterpvp.clans.clans.map.listeners.MapLandmarkListener;
import me.mykindos.betterpvp.clans.clans.map.listeners.MapListener;
import me.mykindos.betterpvp.clans.clans.map.terrain.MapTerrainService;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * The clan map: the {@code /map} item, its terrain, cursors and landmarks, and the zone styles it tints with.
 */
public final class MapFeature implements Feature {

    private final List<Listener> listeners;
    private final List<Command> commands;
    private final List<Reloadable> reloadables;

    @Inject
    MapFeature(MapListener mapListener, MapCursorListener cursorListener, MapLandmarkListener landmarkListener,
               MapTerrainService terrainService, MapCommand mapCommand, MapZoneStyleRegistry styleRegistry) {
        this.listeners = List.of(mapListener, cursorListener, landmarkListener, terrainService);
        this.commands = List.of(mapCommand);
        this.reloadables = List.of(styleRegistry);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public Collection<Command> commands() {
        return commands;
    }

    @Override
    public Collection<Reloadable> reloadables() {
        return reloadables;
    }

}
