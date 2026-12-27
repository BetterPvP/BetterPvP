package me.mykindos.betterpvp.core.command.commands.admin.zone;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.utilities.UtilMessage;

/**
 * Root {@code /zone} command for zone tooling. Holds the {@code list} subcommand and the {@code discovery} group.
 */
@Singleton
public class ZoneCommand extends BrigadierCommand {

    @Inject
    public ZoneCommand(ClientManager clientManager) {
        super(clientManager, "zone", "core.command.zone.description");
        anySender(input -> UtilMessage.message(input.sender(), "core.prefix.zones", "core.command.zone.usage"));
    }
}
