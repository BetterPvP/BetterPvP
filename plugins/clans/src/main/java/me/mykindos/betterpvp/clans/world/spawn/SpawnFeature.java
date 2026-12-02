package me.mykindos.betterpvp.clans.world.spawn;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;

/**
 * What stands on Spawn, and its safe zone.
 */
@PluginAdapter("Mapper")
public final class SpawnFeature implements Feature {

    private final Spawn spawn;

    @Inject
    SpawnFeature(Spawn spawn) {
        this.spawn = spawn;
    }

    @Override
    public void enable() {
        spawn.register();
    }

}
