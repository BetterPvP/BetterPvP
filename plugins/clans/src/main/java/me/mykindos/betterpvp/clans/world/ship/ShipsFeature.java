package me.mykindos.betterpvp.clans.world.ship;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.navigation.NavigatorCommand;
import me.mykindos.betterpvp.clans.world.ship.command.ShipCommand;
import me.mykindos.betterpvp.clans.world.ship.crew.CrewListener;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.framework.role.RunsOn;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import me.mykindos.betterpvp.core.world.content.WorldSites;

/**
 * Ships moored at docks, boarding them, their crews, the {@code /ship} builder command and the {@code /navigator} staff
 * command. Every camp has a ship at its berth. It runs on the servers that have docks, the same ones voyages run on.
 */
@RunsOn({ServerRole.SPAWN, ServerRole.RESOURCE, ServerRole.CAMP})
public final class ShipsFeature extends BaseFeature {

    @Inject
    ShipsFeature(ShipService ships, WorldSites sites, CrewListener crewListener, ShipCommand shipCommand,
                 NavigatorCommand navigatorCommand) {
        ships.fill(sites.selector(Camps.SITE_ID), "ship1");
        listen(ships, crewListener);
        command(shipCommand, navigatorCommand);
    }

}
