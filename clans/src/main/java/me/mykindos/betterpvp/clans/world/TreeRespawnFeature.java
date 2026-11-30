package me.mykindos.betterpvp.clans.world;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Trees grow back in wilderness chunks, one chunk at a time, and {@code /treerespawn} lets staff inspect and steer it.
 */
public final class TreeRespawnFeature implements Feature {

    private final List<Listener> listeners;
    private final List<Command> commands;

    @Inject
    TreeRespawnFeature(TreeRespawnListener listener, TreeRespawnCommand command) {
        this.listeners = List.of(listener);
        this.commands = List.of(command);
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
