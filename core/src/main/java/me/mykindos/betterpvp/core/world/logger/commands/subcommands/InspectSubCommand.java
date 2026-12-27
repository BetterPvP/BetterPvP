package me.mykindos.betterpvp.core.world.logger.commands.subcommands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.world.logger.WorldLogHandler;
import me.mykindos.betterpvp.core.world.logger.commands.WorldLoggerCommand;
import org.bukkit.entity.Player;

/**
 * {@code /worldlogger inspect} toggles inspection mode, where clicking a block shows its logged changes.
 */
@Singleton
@BrigadierSubCommand(WorldLoggerCommand.class)
public class InspectSubCommand extends BrigadierCommand {

    private final WorldLogHandler worldLogHandler;

    @Inject
    public InspectSubCommand(ClientManager clientManager, WorldLogHandler worldLogHandler) {
        super(clientManager, "inspect", "core.command.inspect.description");
        this.worldLogHandler = worldLogHandler;
        playerOnly(this::run);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        if (worldLogHandler.getInspectingPlayers().remove(player.getUniqueId())) {
            UtilMessage.message(player, "core.prefix.command", "core.command.worldlogger.inspect.disabled");
        } else {
            worldLogHandler.getInspectingPlayers().add(player.getUniqueId());
            UtilMessage.message(player, "core.prefix.command", "core.command.worldlogger.inspect.enabled");
        }
    }
}
