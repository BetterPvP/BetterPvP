package me.mykindos.betterpvp.core.combat.listeners;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Muting the vanilla combat sounds players shouldn't hear, and the experience bar display each player gets on login.
 */
@PluginAdapter("packetevents")
public final class CombatSoundsFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    CombatSoundsFeature(CombatFXListener combatFXListener) {
        this.listeners = List.of(combatFXListener);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
