package me.mykindos.betterpvp.core.item.adapter;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.framework.role.RunsOn;
import me.mykindos.betterpvp.core.framework.role.ServerRole;

/**
 * Turns the items MythicMobs drops into BetterPvP items. Built only on the roles with mobs, and where MythicMobs is
 * installed.
 */
@RunsOn({ServerRole.RESOURCE, ServerRole.DUNGEON, ServerRole.EVENT})
@PluginAdapter("MythicMobs")
public final class MythicItemsFeature extends BaseFeature {

    @Inject
    MythicItemsFeature(MythicItemAdapter adapter) {
        listen(adapter);
    }
}
