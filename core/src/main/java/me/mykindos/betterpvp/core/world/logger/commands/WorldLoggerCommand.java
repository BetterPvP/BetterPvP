package me.mykindos.betterpvp.core.world.logger.commands;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.world.logger.commands.subcommands.InspectSubCommand;
import me.mykindos.betterpvp.core.world.logger.commands.subcommands.PageSubCommand;
import me.mykindos.betterpvp.core.world.logger.commands.subcommands.RestoreChunkSubCommand;
import me.mykindos.betterpvp.core.world.logger.commands.subcommands.RestoreSubCommand;
import me.mykindos.betterpvp.core.world.logger.commands.subcommands.RollbackSubCommand;
import org.bukkit.entity.Player;

import java.util.List;

@Singleton
public class WorldLoggerCommand extends Command {

    @Inject
    WorldLoggerCommand(InspectSubCommand inspect, PageSubCommand page, RestoreChunkSubCommand restoreChunk,
                       RestoreSubCommand restore, RollbackSubCommand rollback) {
        aliases.add("wl");
        aliases.add("co");
        subCommands.addAll(List.of(inspect, page, restoreChunk, restore, rollback));
    }

    @Override
    public String getName() {
        return "worldlogger";
    }

    @Override
    public String getDescription() {
        return "core.command.world-logger.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {

    }

}
