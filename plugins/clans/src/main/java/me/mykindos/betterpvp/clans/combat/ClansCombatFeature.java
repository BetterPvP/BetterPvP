package me.mykindos.betterpvp.clans.combat;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * What clan relations change in combat: dominance from kills, who skills may hit, and combat tagging.
 */
public final class ClansCombatFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    ClansCombatFeature(ClansKillListener kills, ClansSkillListener skills, CombatTagListener combatTag) {
        this.listeners = List.of(kills, skills, combatTag);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

}
