package me.mykindos.betterpvp.core.world.logger.commands.subcommands;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.world.logger.WorldLogHandler;
import me.mykindos.betterpvp.core.world.logger.commands.WorldLoggerCommand;
import org.bukkit.entity.Player;

@Singleton
public class InspectSubCommand extends Command {

    private final WorldLogHandler worldLogHandler;

    @Inject
    InspectSubCommand(WorldLogHandler worldLogHandler) {
        this.worldLogHandler = worldLogHandler;
    }

    @Override
    public String getName() {
        return "inspect";
    }

    @Override
    public String getDescription() {
        return "core.command.inspect.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        if(worldLogHandler.getInspectingPlayers().remove(player.getUniqueId())){
            UtilMessage.message(player, "core.prefix.command", "core.command.worldlogger.inspect.disabled");
        }else{
            worldLogHandler.getInspectingPlayers().add(player.getUniqueId());
            UtilMessage.message(player, "core.prefix.command", "core.command.worldlogger.inspect.enabled");
        }
    }
}
