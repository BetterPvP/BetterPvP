package me.mykindos.betterpvp.core.item.adapter;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.role.RunsOn;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Turns the items MythicMobs drops into BetterPvP items. Built only on the roles with mobs, and where MythicMobs is
 * installed.
 */
@RunsOn({ServerRole.RESOURCE, ServerRole.DUNGEON, ServerRole.EVENT})
@PluginAdapter("MythicMobs")
public final class MythicItemsFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    MythicItemsFeature(MythicItemAdapter adapter) {
        this.listeners = List.of(adapter);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
