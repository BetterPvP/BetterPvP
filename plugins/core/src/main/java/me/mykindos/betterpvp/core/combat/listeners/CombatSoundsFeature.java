package me.mykindos.betterpvp.core.combat.listeners;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Muting the vanilla combat sounds players shouldn't hear, and the experience bar display each player gets on login.
 */
@PluginAdapter("packetevents")
public final class CombatSoundsFeature extends BaseFeature {

    @Inject
    CombatSoundsFeature(CombatFXListener combatFXListener) {
        listen(combatFXListener);
    }
}
