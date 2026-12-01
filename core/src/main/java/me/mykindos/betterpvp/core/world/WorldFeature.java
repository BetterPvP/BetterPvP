package me.mykindos.betterpvp.core.world;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.world.blocks.RestoreBlockListener;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Core's world rules: joining worlds, hunger, weather, and restoring blocks that were broken for a while.
 */
public final class WorldFeature implements Feature {

    private final CoreWorldListener worldListener;
    private final HungerListener hungerListener;
    private final WeatherListener weatherListener;
    private final RestoreBlockListener restoreBlockListener;

    @Inject
    WorldFeature(CoreWorldListener worldListener, HungerListener hungerListener, WeatherListener weatherListener,
                 RestoreBlockListener restoreBlockListener) {
        this.worldListener = worldListener;
        this.hungerListener = hungerListener;
        this.weatherListener = weatherListener;
        this.restoreBlockListener = restoreBlockListener;
    }

    @Override
    public Collection<Listener> listeners() {
        return List.of(worldListener, hungerListener, weatherListener, restoreBlockListener);
    }
}
