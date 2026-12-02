package me.mykindos.betterpvp.core.combat.listeners.mythicmobs;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Health bars above modelled MythicMobs mobs, kept up to date as they take damage and removed when they die or unload.
 */
@PluginAdapter("ModelEngine")
@PluginAdapter("MythicMobs")
public final class MobHealthBarsFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    MobHealthBarsFeature(HealthBarAdapter healthBarAdapter) {
        this.listeners = List.of(healthBarAdapter);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
