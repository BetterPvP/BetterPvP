package me.mykindos.betterpvp.core.combat.adapters;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.framework.role.RunsOn;
import me.mykindos.betterpvp.core.framework.role.ServerRole;

/**
 * MythicMobs mobs in the damage and nearby-entity rules, and clearing their mobs out of worlds at startup and as a
 * world unloads.
 */
@RunsOn({ServerRole.RESOURCE, ServerRole.DUNGEON, ServerRole.EVENT})
@PluginAdapter("MythicMobs")
public final class MythicMobsDamageFeature extends BaseFeature {

    @Inject
    MythicMobsDamageFeature(MythicMobsDamageAdapter mythicMobsDamageAdapter) {
        listen(mythicMobsDamageAdapter);
    }
}
