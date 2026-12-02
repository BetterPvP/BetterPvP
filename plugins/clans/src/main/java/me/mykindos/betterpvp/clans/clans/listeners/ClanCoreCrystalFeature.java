package me.mykindos.betterpvp.clans.clans.listeners;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * The crystal that marks and defends a clan's core.
 */
public final class ClanCoreCrystalFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    ClanCoreCrystalFeature(ClanCoreCrystalListener clanCoreCrystalListener) {
        this.listeners = List.of(clanCoreCrystalListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
