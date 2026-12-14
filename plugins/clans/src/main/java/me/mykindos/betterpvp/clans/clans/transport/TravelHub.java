package me.mykindos.betterpvp.clans.clans.transport;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.world.WorldHandler;
import me.mykindos.betterpvp.core.world.zone.ZoneManager;
import org.bukkit.entity.Player;

/**
 * Opens the travel hub, and holds what the hub menu and its waypoints need to find and reach each destination.
 */
@Getter
@Singleton
public class TravelHub {

    private final Clans clans;
    private final ClanManager clanManager;
    private final ClientManager clientManager;
    private final ZoneManager zoneManager;
    private final WorldHandler worldHandler;

    @Inject
    TravelHub(Clans clans, ClanManager clanManager, ClientManager clientManager, ZoneManager zoneManager,
              WorldHandler worldHandler) {
        this.clans = clans;
        this.clanManager = clanManager;
        this.clientManager = clientManager;
        this.zoneManager = zoneManager;
        this.worldHandler = worldHandler;
    }

    public ClanTravelHubMenu menu(Player player, Client client) {
        return new ClanTravelHubMenu(player, client, this);
    }
}
