package me.mykindos.betterpvp.core.world.schematic;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.world.schematic.command.StructureCommand;
import me.mykindos.betterpvp.core.world.schematic.ghost.GhostPreviews;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Structures: ghost previews of where they would go, and /structure to save, paste, preview and undo them.
 */
public final class SchematicFeature implements Feature {

    private final GhostPreviews ghostPreviews;
    private final StructureCommand command;

    @Inject
    SchematicFeature(GhostPreviews ghostPreviews, StructureCommand command) {
        this.ghostPreviews = ghostPreviews;
        this.command = command;
    }

    @Override
    public Collection<Listener> listeners() {
        return List.of(ghostPreviews);
    }

    @Override
    public Collection<Command> commands() {
        return List.of(command);
    }
}
