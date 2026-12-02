package me.mykindos.betterpvp.core.world.content;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Loads each world's content from its Mapper data as the world loads. Built only where Mapper is installed.
 */
@PluginAdapter("Mapper")
public final class WorldContentFeature implements Feature {

    private final WorldContentListener listener;

    @Inject
    WorldContentFeature(WorldContentListener listener) {
        this.listener = listener;
    }

    @Override
    public Collection<Listener> listeners() {
        return List.of(listener);
    }
}
