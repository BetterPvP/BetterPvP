package me.mykindos.betterpvp.clans.world.ship;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.clans.world.ship.command.ShipCommand;
import me.mykindos.betterpvp.clans.world.ship.crew.CrewListener;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.framework.role.RunsOn;
import me.mykindos.betterpvp.core.framework.role.ServerRole;

/**
 * Ships moored at docks, boarding them, their crews, and the {@code /ship} builder command. It runs on the servers that
 * have docks, the same ones voyages run on.
 */
@RunsOn({ServerRole.SPAWN, ServerRole.RESOURCE, ServerRole.CAMP})
public final class ShipsFeature extends BaseFeature {

    @Inject
    ShipsFeature(ShipInteractions interactions, CrewListener crewListener, ShipCommand shipCommand) {
        listen(crewListener);
        tick(interactions);
        command(shipCommand);
    }

}
