package me.mykindos.betterpvp.clans.world.terrain;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Terrain zoning: the {@code /terrain} scan and the damage the ocean zone deals to swimmers.
 */
public final class TerrainFeature implements Feature {

    private final List<Listener> listeners;
    private final List<Command> commands;

    @Inject
    TerrainFeature(OceanDamageListener oceanDamage, TerrainCommand terrainCommand) {
        this.listeners = List.of(oceanDamage);
        this.commands = List.of(terrainCommand);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public Collection<Command> commands() {
        return commands;
    }

}
