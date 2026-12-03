package me.mykindos.betterpvp.clans.world;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;

import java.util.Collection;
import java.util.List;

/**
 * Trees grow back in wilderness chunks, one chunk at a time, and {@code /treerespawn} lets staff inspect and steer it.
 */
public final class TreeRespawnFeature implements Feature {

    private final TreeRespawnListener listener;
    private final List<Command> commands;

    @Inject
    TreeRespawnFeature(TreeRespawnListener listener, TreeRespawnCommand command) {
        this.listener = listener;
        this.commands = List.of(command);
    }

    @Override
    public Collection<Object> tickers() {
        return List.of(listener);
    }

    @Override
    public Collection<Command> commands() {
        return commands;
    }

}
