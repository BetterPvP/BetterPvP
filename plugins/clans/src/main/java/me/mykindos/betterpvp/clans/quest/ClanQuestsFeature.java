package me.mykindos.betterpvp.clans.quest;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Quest conditions and scopes that depend on a player's clan.
 */
public final class ClanQuestsFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    ClanQuestsFeature(QuestClansBridge bridge) {
        this.listeners = List.of(bridge);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
