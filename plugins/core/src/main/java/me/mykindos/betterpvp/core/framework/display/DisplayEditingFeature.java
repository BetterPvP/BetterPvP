package me.mykindos.betterpvp.core.framework.display;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.display.command.DisplayCommand;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Picking display entities in the world and moving, turning and scaling them with /display.
 */
public final class DisplayEditingFeature implements Feature {

    private final List<Listener> listeners;
    private final List<Command> commands;

    @Inject
    DisplayEditingFeature(DisplayEditorManager displayEditorManager, DisplayCommand displayCommand) {
        this.listeners = List.of(displayEditorManager);
        this.commands = List.of(displayCommand);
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
