package me.mykindos.betterpvp.core.combat.listeners.mythicmobs;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * The damage numbers that float off modelled MythicMobs mobs as they are hit.
 */
@PluginAdapter("ModelEngine")
@PluginAdapter("MythicMobs")
@PluginAdapter("PacketEvents")
public final class DamageNumbersFeature extends BaseFeature {

    @Inject
    DamageNumbersFeature(DamageIndicatorAdapter damageIndicatorAdapter) {
        listen(damageIndicatorAdapter);
    }
}
