package me.mykindos.betterpvp.core.command.commands.admin;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.CommandInput;
import me.mykindos.betterpvp.core.logging.repository.LogRepository;

/**
 * Deletes logs older than a number of days that have no action, up to a limit, where 0 means 100,000.
 */
@Singleton
public class LogPurgeCommand extends BrigadierCommand {

    private final CommandArgument<Integer> days = CommandArgument.of("days", () -> IntegerArgumentType.integer(0));
    private final CommandArgument<Integer> limit = CommandArgument.of("limit", () -> IntegerArgumentType.integer(0));

    private final LogRepository logRepository;

    @Inject
    public LogPurgeCommand(ClientManager clientManager, LogRepository logRepository) {
        super(clientManager, "logpurge", "core.command.log-purge.description");
        this.logRepository = logRepository;
        anySender(this::run, days, limit);
    }

    private void run(CommandInput input) {
        final int limit = input.get(this.limit);
        logRepository.purgeLogs(input.get(days), limit == 0 ? 100_000 : limit);
    }
}
