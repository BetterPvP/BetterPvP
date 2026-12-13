package me.mykindos.betterpvp.clans.world.ship;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.clans.world.ship.command.ShipCommand;
import me.mykindos.betterpvp.clans.world.ship.crew.CrewListener;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Ships moored at docks, boarding them, their crews, and the {@code /ship} builder command.
 */
public final class ShipsFeature extends BaseFeature {

    @Inject
    ShipsFeature(ShipInteractions interactions, CrewListener crewListener, ShipCommand shipCommand) {
        listen(crewListener);
        tick(interactions);
        command(shipCommand);
    }

}
