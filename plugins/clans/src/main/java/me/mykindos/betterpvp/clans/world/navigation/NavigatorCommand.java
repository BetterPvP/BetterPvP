package me.mykindos.betterpvp.clans.world.navigation;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.world.sailing.WorldMap;
import me.mykindos.betterpvp.clans.world.ship.Berth;
import me.mykindos.betterpvp.clans.world.ship.ShipService;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Comparator;

/** {@code /navigator}: opens a navigator's map from anywhere in the world, for the ship nearest to the player. */
@Singleton
public class NavigatorCommand extends Command {

    private final ShipService ships;
    private final WorldMap worldMap;

    @Inject
    NavigatorCommand(@NotNull ShipService ships, @NotNull WorldMap worldMap) {
        this.ships = ships;
        this.worldMap = worldMap;
    }

    @Override
    public String getName() {
        return "navigator";
    }

    @Override
    public String getDescription() {
        return "clans.command.navigator.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        ships.berths(player.getWorld()).stream()
                .filter(Berth::isCrewable)
                .min(Comparator.comparingDouble(berth -> berth.getBoard().distanceSquared(player.getLocation())))
                .ifPresentOrElse(berth -> worldMap.open(player, berth.getId()),
                        () -> UtilMessage.message(player, "clans.prefix.ship", "clans.ship.none-moored"));
    }
}
