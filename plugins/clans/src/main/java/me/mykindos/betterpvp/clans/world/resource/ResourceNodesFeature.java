package me.mykindos.betterpvp.clans.world.resource;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Trees, ores and fishing spots that players harvest and that grow back, and the personal ore each player mines.
 */
public final class ResourceNodesFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    ResourceNodesFeature(ResourceNodeManager manager, ResourceNodeTimerService timers,
                         ResourceNodeLabelService labels, NodeBreakRuleService breakRules,
                         PersonalOreSessionListener personalOre, ResourceCacheReleaseListener cacheRelease) {
        this.listeners = List.of(manager, timers, labels, breakRules, personalOre, cacheRelease);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
