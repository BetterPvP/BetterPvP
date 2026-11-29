package me.mykindos.betterpvp.champions.settings;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.champions.properties.ChampionsPropertyListener;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Champions player properties and settings.
 */
public final class SettingsFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    SettingsFeature(ChampionsPropertyListener championsPropertyListener,
            ChampionsSettingsListener championsSettingsListener) {
        this.listeners = List.of(championsPropertyListener, championsSettingsListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
