package me.mykindos.betterpvp.core.combat.adapters;

import me.mykindos.betterpvp.core.combat.events.DamageEvent;

public interface CustomDamageAdapter {

    boolean isValid(DamageEvent event);

    /** Whether this counts even while the damager can't hurt them again yet. */
    default boolean ignoresDelay(DamageEvent event) {
        return false;
    }

    boolean processPreCustomDamage(DamageEvent event);
    boolean processCustomDamageAdapter(DamageEvent event);

}
