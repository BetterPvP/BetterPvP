package me.mykindos.betterpvp.core.client.punishments.commands;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.command.Command;
import org.bukkit.entity.Player;

@Singleton
public class LegacyPunishmentCommand extends Command {

    @Inject
    LegacyPunishmentCommand(PunishmentAddCommand add, PunishmentCustomCommand custom, PunishmentHistoryCommand history,
                            PunishmentRemoveCommand remove) {
        aliases.add("lp");
        subCommands.add(add);
        subCommands.add(custom);
        subCommands.add(history);
        subCommands.add(remove);
    }

    @Override
    public String getName() {
        return "legacypunish";
    }

    @Override
    public String getDescription() {
        return "core.command.legacy-punishment.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        //base command
    }
}
