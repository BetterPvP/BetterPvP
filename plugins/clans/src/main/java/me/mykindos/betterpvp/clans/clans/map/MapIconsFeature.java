package me.mykindos.betterpvp.clans.clans.map;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Map icons placed from Mapper's {@code icon:} datapoints.
 */
@PluginAdapter("Mapper")
public final class MapIconsFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    MapIconsFeature(MapperIconProvider iconProvider) {
        this.listeners = List.of(iconProvider);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
