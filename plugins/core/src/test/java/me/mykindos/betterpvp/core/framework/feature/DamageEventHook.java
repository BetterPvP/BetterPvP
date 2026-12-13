package me.mykindos.betterpvp.core.framework.feature;

import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import java.util.function.Consumer;

/**
 * Runs a test's step on every damage event. It lives outside the combat package so the combat roles test, which
 * scans that package for listeners, never finds it.
 */
public final class DamageEventHook implements Listener {

    private final Consumer<DamageEvent> step;

    public DamageEventHook(Consumer<DamageEvent> step) {
        this.step = step;
    }

    @EventHandler
    void onDamage(DamageEvent event) {
        step.accept(event);
    }
}
