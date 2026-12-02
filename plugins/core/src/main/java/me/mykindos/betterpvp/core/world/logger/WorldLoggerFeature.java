package me.mykindos.betterpvp.core.world.logger;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.world.logger.commands.WorldLoggerCommand;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Logs block and item changes in the world, and /worldlogger to inspect, page through and roll them back.
 */
public final class WorldLoggerFeature implements Feature {

    private final WorldLogListener listener;
    private final WorldLoggerCommand command;

    @Inject
    WorldLoggerFeature(WorldLogListener listener, WorldLoggerCommand command) {
        this.listener = listener;
        this.command = command;
    }

    @Override
    public Collection<Listener> listeners() {
        return List.of(listener);
    }

    @Override
    public Collection<Command> commands() {
        return List.of(command);
    }
}
