package me.mykindos.betterpvp.clans.clans.protection;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * PvP protection, which is held while a player is in a safe zone, and keeping players out of territory that is
 * neither safe nor their own.
 */
public final class ProtectionFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    ProtectionFeature(ClansProtectionListener protectionListener) {
        this.listeners = List.of(protectionListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
