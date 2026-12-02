package me.mykindos.betterpvp.champions.combat;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.champions.combat.damage.DamageListener;
import me.mykindos.betterpvp.champions.listeners.ArrowListener;
import me.mykindos.betterpvp.champions.listeners.DeathListener;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Bows, arrows, crossbows, fall damage and deaths.
 */
public final class CombatFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    CombatFeature(BowChargeTracker bowChargeTracker,
            DamageListener damageListener,
            ArrowListener arrowListener,
            DeathListener deathListener) {
        this.listeners = List.of(bowChargeTracker, damageListener, arrowListener, deathListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
