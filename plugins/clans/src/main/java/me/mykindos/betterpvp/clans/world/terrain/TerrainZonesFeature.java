package me.mykindos.betterpvp.clans.world.terrain;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;

/**
 * The zones a terrain scan saved with each world, installed when the world loads.
 */
@PluginAdapter("Mapper")
public final class TerrainZonesFeature implements Feature {

    private final TerrainZoneContent content;

    @Inject
    TerrainZonesFeature(TerrainZoneContent content) {
        this.content = content;
    }

    @Override
    public void enable() {
        content.register();
    }

}
