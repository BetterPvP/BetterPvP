package me.mykindos.betterpvp.core.world.schematic.command;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.StringArgumentType;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.utilities.UtilMessage;

/**
 * Builder tooling for structures, a build and its Mapper data-points saved and placed as one thing.
 *
 * @see me.mykindos.betterpvp.core.world.schematic.StructureFormat
 */
@Singleton
public class StructureCommand extends BrigadierCommand {

    static final String PREFIX = "core.prefix.structure";
    static final CommandArgument<String> NAME = CommandArgument.of("name", StringArgumentType::word);

    @Inject
    public StructureCommand(ClientManager clientManager) {
        super(clientManager, "structure", "core.command.structure.description");
        getAliases().add("struct");
        anySender(input -> UtilMessage.message(input.sender(), PREFIX, "core.command.structure.usage"));
    }
}
