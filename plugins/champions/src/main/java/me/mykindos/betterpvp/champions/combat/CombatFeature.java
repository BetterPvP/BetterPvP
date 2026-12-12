package me.mykindos.betterpvp.champions.combat;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.champions.combat.damage.DamageListener;
import me.mykindos.betterpvp.champions.listeners.ArrowListener;
import me.mykindos.betterpvp.champions.listeners.DeathListener;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Bows, arrows, crossbows, fall damage and deaths.
 */
public final class CombatFeature extends BaseFeature {

    @Inject
    CombatFeature(BowChargeTracker bowChargeTracker,
            DamageListener damageListener,
            ArrowListener arrowListener,
            DeathListener deathListener) {
        listen(bowChargeTracker, damageListener, arrowListener, deathListener);
    }

}
