package me.mykindos.betterpvp.core.combat.listeners.mythicmobs;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Health bars above modelled MythicMobs mobs, kept up to date as they take damage and removed when they die or unload.
 */
@PluginAdapter("ModelEngine")
@PluginAdapter("MythicMobs")
public final class MobHealthBarsFeature extends BaseFeature {

    @Inject
    MobHealthBarsFeature(HealthBarAdapter healthBarAdapter) {
        listen(healthBarAdapter);
    }
}
