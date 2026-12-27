package me.mykindos.betterpvp.core.world.logger.commands.subcommands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.world.logger.WorldLogHandler;
import me.mykindos.betterpvp.core.world.logger.WorldLogSession;
import me.mykindos.betterpvp.core.world.logger.commands.WorldLoggerCommand;
import org.bukkit.entity.Player;

/**
 * {@code /worldlogger page <page>} shows one page of the executor's current lookup.
 */
@Singleton
@BrigadierSubCommand(WorldLoggerCommand.class)
public class PageSubCommand extends BrigadierCommand {

    private final CommandArgument<Integer> page = CommandArgument.of("page", () -> IntegerArgumentType.integer(1));

    private final WorldLogHandler worldLogHandler;

    @Inject
    public PageSubCommand(ClientManager clientManager, WorldLogHandler worldLogHandler) {
        super(clientManager, "page", "core.command.page.description");
        this.worldLogHandler = worldLogHandler;
        playerOnly(this::run, page);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        final int page = input.get(this.page);
        final WorldLogSession session = worldLogHandler.getSession(player.getUniqueId());
        if (session == null || page > session.getPages()) {
            UtilMessage.message(player, "core.prefix.command", "core.command.worldlogger.page.invalid");
            return;
        }
        session.setCurrentPage(page);
        worldLogHandler.displayResults(player, session, page);
    }
}
