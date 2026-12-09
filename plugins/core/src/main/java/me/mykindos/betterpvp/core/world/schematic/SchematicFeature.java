package me.mykindos.betterpvp.core.world.schematic;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.world.schematic.command.StructureCommand;
import me.mykindos.betterpvp.core.world.schematic.ghost.GhostPreviews;

/**
 * Structures: ghost previews of where they would go, and /structure to save, paste, preview and undo them.
 */
public final class SchematicFeature extends BaseFeature {

    @Inject
    SchematicFeature(GhostPreviews ghostPreviews, StructureCommand command) {
        listen(ghostPreviews);
        command(command);
    }
}
