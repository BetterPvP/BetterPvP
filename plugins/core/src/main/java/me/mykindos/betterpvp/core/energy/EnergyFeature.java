package me.mykindos.betterpvp.core.energy;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Spending and regenerating player energy.
 */
public final class EnergyFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    EnergyFeature(EnergyHandler energyHandler) {
        this.listeners = List.of(energyHandler);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
