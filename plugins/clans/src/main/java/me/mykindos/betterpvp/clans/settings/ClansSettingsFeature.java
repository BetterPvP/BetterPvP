package me.mykindos.betterpvp.clans.settings;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * The Clans page of the player settings menu.
 */
public final class ClansSettingsFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    ClansSettingsFeature(ClansSettingsListener clansSettingsListener) {
        this.listeners = List.of(clansSettingsListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
