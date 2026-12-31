package me.mykindos.betterpvp.clans.world.navigation;

import me.mykindos.betterpvp.clans.world.sailing.WorldMap;
import me.mykindos.betterpvp.clans.world.ship.Berth;
import me.mykindos.betterpvp.clans.world.ship.ShipService;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static me.mykindos.betterpvp.clans.testing.Messages.told;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class NavigatorCommandTest {

    private final ShipService ships = mock(ShipService.class);
    private final WorldMap map = mock(WorldMap.class);
    private final World world = mock(World.class);
    private final Player player = mock(Player.class);
    private final NavigatorCommand command = new NavigatorCommand(ships, map);

    @BeforeEach
    void setUp() {
        when(player.getWorld()).thenReturn(world);
        when(player.getLocation()).thenReturn(new Location(world, 0, 64, 0));
    }

    private Berth berth(String id, double x, boolean ship) {
        final Location at = new Location(world, x, 64, 0);
        return new Berth(id, "dock", "galleon", at, at, ship ? BoundingBox.of(at, 5, 5, 5) : null, 8);
    }

    @Test
    void theMapOpensForTheNearestShip() {
        when(ships.berths(world)).thenReturn(List.of(berth("far", 300, true), berth("near", 200, true), berth("empty", 10, false)));

        command.execute(player, null);

        verify(map).open(player, "near");
    }

    @Test
    void aWorldWithoutAShipSaysSo() {
        when(ships.berths(world)).thenReturn(List.of(berth("empty", 10, false)));

        command.execute(player, null);

        assertTrue(told(player, "clans.ship.none-moored"));
        verifyNoInteractions(map);
    }
}
