package me.mykindos.betterpvp.core.framework.statusbar;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * The status bar a player sees above the hotbar.
 */
public final class StatusBarFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    StatusBarFeature(StatusBarListener statusBarListener) {
        this.listeners = List.of(statusBarListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
