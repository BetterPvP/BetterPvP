package me.mykindos.betterpvp.clans.world.terrain;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;

import java.util.Collection;
import java.util.List;

/**
 * Terrain zoning: the {@code /terrain} scan and the damage the ocean zone deals to swimmers.
 */
public final class TerrainFeature implements Feature {

    private final OceanDamageListener oceanDamage;
    private final List<Command> commands;

    @Inject
    TerrainFeature(OceanDamageListener oceanDamage, TerrainCommand terrainCommand) {
        this.oceanDamage = oceanDamage;
        this.commands = List.of(terrainCommand);
    }

    @Override
    public Collection<Object> tickers() {
        return List.of(oceanDamage);
    }

    @Override
    public Collection<Command> commands() {
        return commands;
    }

}
