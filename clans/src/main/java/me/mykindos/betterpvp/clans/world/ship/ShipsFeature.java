package me.mykindos.betterpvp.clans.world.ship;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.clans.world.ship.command.ShipCommand;
import me.mykindos.betterpvp.clans.world.ship.crew.CrewListener;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Ships moored at docks, boarding them, their crews, and the {@code /ship} builder command.
 */
public final class ShipsFeature implements Feature {

    private final List<Listener> listeners;
    private final List<Command> commands;

    @Inject
    ShipsFeature(ShipInteractions interactions, CrewListener crewListener, ShipCommand shipCommand) {
        this.listeners = List.of(interactions, crewListener);
        this.commands = List.of(shipCommand);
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
