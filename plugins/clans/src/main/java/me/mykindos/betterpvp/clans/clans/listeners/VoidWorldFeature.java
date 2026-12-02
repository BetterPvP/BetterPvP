package me.mykindos.betterpvp.clans.clans.listeners;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * The void world players wait in, kept safe and still.
 */
public final class VoidWorldFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    VoidWorldFeature(VoidWorldListener voidWorldListener) {
        this.listeners = List.of(voidWorldListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
