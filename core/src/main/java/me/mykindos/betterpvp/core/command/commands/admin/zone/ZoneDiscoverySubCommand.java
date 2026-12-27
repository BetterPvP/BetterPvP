package me.mykindos.betterpvp.core.command.commands.admin.zone;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.utilities.UtilMessage;

/**
 * {@code /zone discovery <list|add|remove|reset> ...} groups the zone-discovery management subcommands.
 */
@Singleton
@BrigadierSubCommand(ZoneCommand.class)
public class ZoneDiscoverySubCommand extends BrigadierCommand {

    @Inject
    public ZoneDiscoverySubCommand(ClientManager clientManager) {
        super(clientManager, "discovery", "core.command.zone.discovery.description");
        anySender(input -> UtilMessage.message(input.sender(), "core.prefix.zones", "core.command.zone.discovery.usage"));
    }
}
