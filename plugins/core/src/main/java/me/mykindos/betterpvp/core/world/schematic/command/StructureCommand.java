package me.mykindos.betterpvp.core.world.schematic.command;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * Builder tooling for structures — a build and its Mapper data-points saved and placed as one thing.
 *
 * @see me.mykindos.betterpvp.core.world.schematic.StructureFormat
 */
@Singleton
public class StructureCommand extends Command {

    static final String PREFIX = "Structure";

    @Inject
    StructureCommand(StructureBlueprintSubCommand blueprint, StructureDisableSubCommand disable,
                     StructureGhostSubCommand ghost, StructureLayersSubCommand layers,
                     StructurePasteSubCommand paste, StructureSaveSubCommand save,
                     StructureUndoSubCommand undo) {
        aliases.add("struct");
        subCommands.addAll(List.of(blueprint, disable, ghost, layers, paste, save, undo));
    }

    @Override
    public String getName() {
        return "structure";
    }

    @Override
    public String getDescription() {
        return "Save and paste builds together with their data-points";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        UtilMessage.simpleMessage(player, PREFIX, "Usage: /structure <save|paste|layers|undo|ghost|blueprint|disable>");
    }
}
