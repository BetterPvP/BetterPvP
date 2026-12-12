package me.mykindos.betterpvp.clans.world.resource;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Trees, ores and fishing spots that players harvest and that grow back, and the personal ore each player mines.
 */
public final class ResourceNodesFeature extends BaseFeature {

    @Inject
    ResourceNodesFeature(ResourceNodeManager manager, ResourceNodeTimerService timers,
                         ResourceNodeLabelService labels, NodeBreakRuleService breakRules,
                         PersonalOreSessionListener personalOre, ResourceCacheReleaseListener cacheRelease) {
        listen(manager, timers, labels, breakRules, personalOre, cacheRelease);
    }

}
