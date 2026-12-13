package me.mykindos.betterpvp.core.command.commands.admin;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.logging.repository.LogRepository;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import org.bukkit.entity.Player;

@Singleton
public class LogPurgeCommand extends Command {

    private final LogRepository logRepository;

    @Inject
    LogPurgeCommand(LogRepository logRepository) {
        this.logRepository = logRepository;
    }

    @Override
    public String getName() {
        return "logpurge";
    }

    @Override
    public String getDescription() {
        return "core.command.log-purge.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {

        if(args.length == 0) {
            UtilMessage.message(player, "core.prefix.logs", "core.command.logpurge.usage");
            return;
        }

        int days = Integer.parseInt(args[0]);

        int limit = Integer.parseInt(args[1]);

        logRepository.purgeLogs(days, limit == 0 ? 100_000 : limit);

    }


    @Override
    public Rank getRequiredRank() {
        return Rank.DEVELOPER;
    }

    @Override
    public String getArgumentType(int argCount) {

        return ArgumentType.NONE.name();
    }

}
