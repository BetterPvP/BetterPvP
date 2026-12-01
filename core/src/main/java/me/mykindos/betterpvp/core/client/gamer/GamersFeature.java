package me.mykindos.betterpvp.core.client.gamer;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.client.gamer.commands.BalanceCommand;
import me.mykindos.betterpvp.core.client.gamer.commands.ProtectionCommand;
import me.mykindos.betterpvp.core.client.gamer.commands.SetProtectionCommand;
import me.mykindos.betterpvp.core.client.gamer.listeners.GamerProtectionListener;
import me.mykindos.betterpvp.core.client.gamer.repository.GamerBossBarListener;
import me.mykindos.betterpvp.core.client.gamer.repository.GamerListener;
import me.mykindos.betterpvp.core.client.gamer.repository.GamerStatListener;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * A player's gamer: their properties and balance, boss bars, the stats kept on it, new-player protection, and the
 * balance and protection commands.
 */
public final class GamersFeature implements Feature {

    private final List<Listener> listeners;
    private final List<Command> commands;

    @Inject
    GamersFeature(GamerListener gamer, GamerBossBarListener bossBar, GamerProtectionListener protection,
                  GamerStatListener stats, BalanceCommand balance, ProtectionCommand protectionCommand,
                  SetProtectionCommand setProtection) {
        this.listeners = List.of(gamer, bossBar, protection, stats);
        this.commands = List.of(balance, protectionCommand, setProtection);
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
