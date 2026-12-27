package me.mykindos.betterpvp.core.client.offlinemessages.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.Arrays;
import me.mykindos.betterpvp.core.client.offlinemessages.OfflineMessagesHandler;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.CommandInput;
import me.mykindos.betterpvp.core.utilities.UtilTime;

@Singleton
public class OfflineMessagesCommand extends BrigadierCommand {

    static final CommandArgument<Long> NUMBER = CommandArgument.of("number", () -> LongArgumentType.longArg(0));
    static final CommandArgument<String> UNIT = CommandArgument.of("unit", StringArgumentType::word)
            .suggests(source -> Arrays.stream(UtilTime.TimeUnit.values())
                    .filter(unit -> unit != UtilTime.TimeUnit.BEST)
                    .map(unit -> unit.name().toLowerCase()));

    @Inject
    public OfflineMessagesCommand(ClientManager clientManager, OfflineMessagesHandler offlineMessagesHandler) {
        super(clientManager, "offlinemessages", "core.command.offline-messages.description");
        getAliases().add("om");
        playerOnly(input -> offlineMessagesHandler.showMenuForMessagesForClientAfterTime(input.player(), input.client(), period(input)),
                NUMBER, UNIT);
    }

    /**
     * The length of time in milliseconds given by {@link #NUMBER} and {@link #UNIT}.
     */
    static long period(CommandInput input) {
        return UtilTime.toMillis(input.get(NUMBER), input.get(UNIT));
    }
}
