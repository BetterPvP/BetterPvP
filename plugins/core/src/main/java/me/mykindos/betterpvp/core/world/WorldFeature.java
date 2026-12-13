package me.mykindos.betterpvp.core.world;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.world.blocks.RestoreBlockListener;

/**
 * Core's world rules: joining worlds, hunger, weather, and restoring blocks that were broken for a while.
 */
public final class WorldFeature extends BaseFeature {

    @Inject
    WorldFeature(CoreWorldListener worldListener, HungerListener hungerListener, WeatherListener weatherListener,
                 RestoreBlockListener restoreBlockListener) {
        listen(worldListener, hungerListener, weatherListener, restoreBlockListener);
    }
}
