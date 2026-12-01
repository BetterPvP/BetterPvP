package me.mykindos.betterpvp.core.loot.chest;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.role.RunsOn;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Keeps the loot chests that mobs drop from being damaged. Built where MythicMobs is installed, on the roles that
 * have mob loot.
 */
@PluginAdapter("MythicMobs")
@RunsOn({ServerRole.RESOURCE, ServerRole.DUNGEON, ServerRole.EVENT})
public final class LootChestsFeature implements Feature {

    private final LootChestListener listener;

    @Inject
    LootChestsFeature(LootChestListener listener) {
        this.listener = listener;
    }

    @Override
    public Collection<Listener> listeners() {
        return List.of(listener);
    }
}
