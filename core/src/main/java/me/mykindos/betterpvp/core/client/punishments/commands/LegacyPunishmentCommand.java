package me.mykindos.betterpvp.core.client.punishments.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;

@Singleton
public class LegacyPunishmentCommand extends BrigadierCommand {

    @Inject
    public LegacyPunishmentCommand(ClientManager clientManager) {
        super(clientManager, "legacypunish", "core.command.legacy-punishment.description");
        getAliases().add("lp");
    }
}
