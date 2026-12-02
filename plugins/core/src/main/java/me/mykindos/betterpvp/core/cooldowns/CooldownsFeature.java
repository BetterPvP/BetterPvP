package me.mykindos.betterpvp.core.cooldowns;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.cooldowns.persistent.PersistentCooldownService;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Counting cooldowns down, telling players when one is ready, and keeping the ones that outlast a logout.
 */
public final class CooldownsFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    CooldownsFeature(CooldownListener cooldownListener, PersistentCooldownService persistentCooldownService) {
        this.listeners = List.of(cooldownListener, persistentCooldownService);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
