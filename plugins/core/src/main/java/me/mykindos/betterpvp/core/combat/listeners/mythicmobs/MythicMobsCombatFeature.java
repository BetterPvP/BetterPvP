package me.mykindos.betterpvp.core.combat.listeners.mythicmobs;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Damage dealt to and by MythicMobs mobs, with their own knockback and damage immunity.
 */
@PluginAdapter("MythicMobs")
public final class MythicMobsCombatFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    MythicMobsCombatFeature(MythicMobsAdapter mythicMobsAdapter) {
        this.listeners = List.of(mythicMobsAdapter);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
