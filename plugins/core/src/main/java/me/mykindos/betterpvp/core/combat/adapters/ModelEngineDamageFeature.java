package me.mykindos.betterpvp.core.combat.adapters;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.framework.role.RunsOn;
import me.mykindos.betterpvp.core.framework.role.ServerRole;

/**
 * Hits, nearby-entity searches and thrown items against a modelled mob's hitbox instead of its plain entity, and an
 * error logged if a hitbox entity itself dies.
 */
@RunsOn({ServerRole.RESOURCE, ServerRole.DUNGEON, ServerRole.EVENT})
@PluginAdapter("ModelEngine")
@PluginAdapter("MythicMobs")
public final class ModelEngineDamageFeature extends BaseFeature {

    @Inject
    ModelEngineDamageFeature(ModelEngineDamageAdapter modelEngineDamageAdapter) {
        listen(modelEngineDamageAdapter);
    }
}
