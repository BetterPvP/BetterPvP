package me.mykindos.betterpvp.scopecheck;

import jakarta.inject.Inject;
import org.bukkit.event.Listener;

/**
 * A listener Dagger builds without a scope, kept apart from core's packages so only the check that looks for it finds
 * it.
 */
public class UnscopedListener implements Listener {

    @Inject
    UnscopedListener() {
    }
}
