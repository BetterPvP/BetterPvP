package me.mykindos.betterpvp.clans.clans.transport;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.clans.clans.transport.commands.TransportCommand;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * The clan travel hub, opened by right-clicking a "Travel Hub" NPC or with {@code /transport}.
 */
public final class ClanTransportFeature implements Feature {

    private final List<Listener> listeners;
    private final List<Command> commands;

    @Inject
    ClanTransportFeature(TransportListener transportListener, TransportCommand transportCommand) {
        this.listeners = List.of(transportListener);
        this.commands = List.of(transportCommand);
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
