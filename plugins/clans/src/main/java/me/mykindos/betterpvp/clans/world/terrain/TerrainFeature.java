package me.mykindos.betterpvp.clans.world.terrain;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Terrain zoning: the {@code /terrain} scan and the damage the ocean zone deals to swimmers.
 */
public final class TerrainFeature extends BaseFeature {

    @Inject
    TerrainFeature(OceanDamageListener oceanDamage, TerrainCommand terrainCommand) {
        tick(oceanDamage);
        command(terrainCommand);
    }

}
