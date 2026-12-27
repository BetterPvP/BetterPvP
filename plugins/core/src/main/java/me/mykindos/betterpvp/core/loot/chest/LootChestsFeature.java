package me.mykindos.betterpvp.core.loot.chest;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.framework.role.RunsOn;
import me.mykindos.betterpvp.core.framework.role.ServerRole;

/**
 * Lets players open the loot chests that dungeons and mobs leave. Built where Golem is installed, on the roles that
 * have mob loot.
 */
@PluginAdapter("Golem")
@RunsOn({ServerRole.RESOURCE, ServerRole.DUNGEON, ServerRole.EVENT})
public final class LootChestsFeature extends BaseFeature {

    @Inject
    LootChestsFeature(LootChestListener listener) {
        listen(listener);
    }
}
