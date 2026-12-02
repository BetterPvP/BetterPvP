package me.mykindos.betterpvp.clans.listener;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * A cannon tagged to a clan can only be placed, aimed, loaded, fired or boarded by that clan's members. Built only
 * where ModelEngine, which draws the cannons, is installed.
 */
@PluginAdapter("ModelEngine")
public final class ClansCannonFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    ClansCannonFeature(ClansCannonListener cannons) {
        this.listeners = List.of(cannons);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
