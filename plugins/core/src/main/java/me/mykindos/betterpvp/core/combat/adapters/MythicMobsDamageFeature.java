package me.mykindos.betterpvp.core.combat.adapters;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.role.RunsOn;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * MythicMobs mobs in the damage and nearby-entity rules, and clearing their mobs out of worlds at startup and as a
 * world unloads.
 */
@RunsOn({ServerRole.RESOURCE, ServerRole.DUNGEON, ServerRole.EVENT})
@PluginAdapter("MythicMobs")
public final class MythicMobsDamageFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    MythicMobsDamageFeature(MythicMobsDamageAdapter mythicMobsDamageAdapter) {
        this.listeners = List.of(mythicMobsDamageAdapter);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
