package me.mykindos.betterpvp.clans.world.discovery;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * The two deck controls a crew steers with, which are ModelEngine models.
 */
@PluginAdapter("ModelEngine")
public final class SteeringFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    SteeringFeature(SteeringListener steeringListener) {
        this.listeners = List.of(steeringListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
