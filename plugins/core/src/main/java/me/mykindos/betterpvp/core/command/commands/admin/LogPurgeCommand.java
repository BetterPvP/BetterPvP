package me.mykindos.betterpvp.core.command.commands.admin;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.logging.retention.DataRetention;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.entity.Player;

import java.util.concurrent.TimeUnit;

@Singleton
public class LogPurgeCommand extends Command {

    private final Core core;
    private final DataRetention retention;

    @Inject
    LogPurgeCommand(Core core, DataRetention retention) {
        this.core = core;
        this.retention = retention;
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

        final int days;
        try {
            days = Integer.parseInt(args[0]);
        } catch (NumberFormatException e) {
            UtilMessage.message(player, "core.prefix.logs", "core.command.logpurge.usage");
            return;
        }

        // Every log past the cutoff goes, with an action or without, in the same small batches as the hourly purge
        final long cutoff = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(days);
        UtilServer.runTaskAsync(core, () -> retention.purgeLogs(cutoff, cutoff));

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
