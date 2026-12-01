package me.mykindos.betterpvp.core.combat.listeners.mythicmobs;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * The damage numbers that float off modelled MythicMobs mobs as they are hit.
 */
@PluginAdapter("ModelEngine")
@PluginAdapter("MythicMobs")
@PluginAdapter("PacketEvents")
public final class DamageNumbersFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    DamageNumbersFeature(DamageIndicatorAdapter damageIndicatorAdapter) {
        this.listeners = List.of(damageIndicatorAdapter);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
