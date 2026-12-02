package me.mykindos.betterpvp.core.client;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.client.commands.ClientCommand;
import me.mykindos.betterpvp.core.client.network.ClientRefresh;
import me.mykindos.betterpvp.core.client.offlinemessages.OfflineMessagesListener;
import me.mykindos.betterpvp.core.client.offlinemessages.commands.AdminOfflineMessagesCommand;
import me.mykindos.betterpvp.core.client.offlinemessages.commands.OfflineMessagesCommand;
import me.mykindos.betterpvp.core.client.profile.ProfileCommand;
import me.mykindos.betterpvp.core.client.repository.ClientListener;
import me.mykindos.betterpvp.core.client.rewards.RewardsCommand;
import me.mykindos.betterpvp.core.client.rewards.RewardsTestCommand;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Clients: loading and saving them as players join and leave, refreshing them when another server changes them,
 * offline messages, rewards, profiles, and {@code /client} for staff.
 */
public final class ClientsFeature implements Feature {

    private final List<Listener> listeners;
    private final List<Command> commands;

    @Inject
    ClientsFeature(ClientListener clients, ClientRefresh refresh, OfflineMessagesListener offlineMessages,
                   ClientCommand client, ProfileCommand profile, OfflineMessagesCommand offlineMessagesCommand,
                   AdminOfflineMessagesCommand adminOfflineMessages, RewardsCommand rewards,
                   RewardsTestCommand rewardsTest) {
        // The refresh subscribes to player changes when built, so taking it is all it needs
        this.listeners = List.of(clients, offlineMessages);
        this.commands = List.of(client, profile, offlineMessagesCommand, adminOfflineMessages, rewards, rewardsTest);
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
