package me.mykindos.betterpvp.core.client.stats;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.client.stats.commands.ProfileStatsCommand;
import me.mykindos.betterpvp.core.client.stats.commands.TestStatsCommand;
import me.mykindos.betterpvp.core.client.stats.listeners.ClansStatListener;
import me.mykindos.betterpvp.core.client.stats.listeners.CombatStatListener;
import me.mykindos.betterpvp.core.client.stats.listeners.ItemStatListener;
import me.mykindos.betterpvp.core.client.stats.listeners.MinecraftStatListener;
import me.mykindos.betterpvp.core.client.stats.listeners.SkillStatListeners;
import me.mykindos.betterpvp.core.client.stats.listeners.StatListener;
import me.mykindos.betterpvp.core.client.stats.listeners.TimePlayedStatListener;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Player stats: what counts towards them (combat, clans, items, skills, vanilla statistics and time played), saving
 * them when a player leaves, and the commands that show them.
 */
public final class ClientStatsFeature implements Feature {

    private final List<Listener> listeners;
    private final List<Command> commands;

    @Inject
    ClientStatsFeature(ClansStatListener clans, CombatStatListener combat, ItemStatListener items,
                       MinecraftStatListener minecraft, SkillStatListeners skills, StatListener stats,
                       TimePlayedStatListener timePlayed, ProfileStatsCommand profileStats,
                       TestStatsCommand testStats) {
        this.listeners = List.of(clans, combat, items, minecraft, skills, stats, timePlayed);
        this.commands = List.of(profileStats, testStats);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public Collection<Command> commands() {
        return commands;
    }
}
