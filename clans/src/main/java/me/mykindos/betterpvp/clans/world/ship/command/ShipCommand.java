package me.mykindos.betterpvp.clans.world.ship.command;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.utilities.UtilMessage;

/**
 * Root {@code /ship} command for builder tooling on moored vessels. Holds {@code list}, {@code disable} and
 * {@code enable}, the way to see the dock underneath a hull without editing the map.
 */
@Singleton
public class ShipCommand extends BrigadierCommand {

    @Inject
    public ShipCommand(ClientManager clientManager) {
        super(clientManager, "ship", "clans.command.ship.description");
        anySender(input -> UtilMessage.message(input.sender(), "clans.prefix.ships", "clans.command.ship.usage"));
    }
}
