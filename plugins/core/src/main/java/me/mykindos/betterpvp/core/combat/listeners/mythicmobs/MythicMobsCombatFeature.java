package me.mykindos.betterpvp.core.combat.listeners.mythicmobs;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Damage dealt to and by MythicMobs mobs, with their own knockback and damage immunity.
 */
@PluginAdapter("MythicMobs")
public final class MythicMobsCombatFeature extends BaseFeature {

    @Inject
    MythicMobsCombatFeature(MythicMobsAdapter mythicMobsAdapter) {
        listen(mythicMobsAdapter);
    }
}
