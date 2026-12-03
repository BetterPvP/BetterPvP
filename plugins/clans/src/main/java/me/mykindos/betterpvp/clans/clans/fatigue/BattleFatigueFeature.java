package me.mykindos.betterpvp.clans.clans.fatigue;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Battle fatigue: dying again and again in a fight builds fatigue, which holds the player in the void world before
 * they respawn and slows their trip home.
 */
public final class BattleFatigueFeature implements Feature {

    private final List<Listener> listeners;
    private final BattleFatigueManager manager;

    @Inject
    BattleFatigueFeature(BattleFatigueManager manager, BattleFatigueListener deaths, BattleFatigueMessages messages,
                         FatigueHomeCastListener homeCast, RespawnHoldService respawnHold) {
        this.listeners = List.of(deaths, messages, homeCast, respawnHold);
        this.manager = manager;
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public Collection<Object> tickers() {
        return List.of(manager);
    }
}
