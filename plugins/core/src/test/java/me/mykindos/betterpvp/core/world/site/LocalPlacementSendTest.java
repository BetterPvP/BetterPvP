package me.mykindos.betterpvp.core.world.site;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import me.mykindos.betterpvp.core.utilities.WorldDatapoints;
import me.mykindos.betterpvp.datapoints.PerspectiveRegion;
import me.mykindos.betterpvp.datapoints.PointRegion;
import me.mykindos.betterpvp.datapoints.Region;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;
import org.mockito.MockedStatic;

import java.io.StringReader;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletionException;

import static org.bukkit.configuration.file.YamlConfiguration.loadConfiguration;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

/**
 * A party sent into an instance on this server all land on one spot: the landing asked for if the site has it, else
 * one of the site's arrival markers, else the world's spawn.
 */
@DisplayName("Sending a party into a site instance")
class LocalPlacementSendTest {

    private static final String CATALOGUE = """
            harbour:
              world:
                clone: "templates/harbour"
              admission: open
              arrival:
                marker: dock
                distribution: first
            spawn:
              world:
                clone: "templates/spawn"
              admission: open
            """;

    private ServerMock server;
    private MockedStatic<WorldDatapoints> mapper;
    private Realm originalRealm;
    private WorldMock world;
    private SiteLandings landings;
    private LocalPlacement placement;
    private PlayerMock first;
    private PlayerMock second;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        originalRealm = Core.getCurrentRealm();
        Core.setCurrentRealm(new Realm(1, new Server(1, "here"), new Season(1, "test-season", LocalDate.now())));
        mapper = mockStatic(WorldDatapoints.class);
        mapper.when(() -> WorldDatapoints.readRegions(any())).thenReturn(Optional.empty());
        world = server.addSimpleWorld("sites/harbour/a1");
        world.setSpawnLocation(0, 64, 0);
        final SiteRegistry registry = new SiteRegistry(mock(Core.class));
        registry.load(loadConfiguration(new StringReader(CATALOGUE)));
        landings = new SiteLandings();
        placement = new LocalPlacement(registry, mock(SiteInstances.class), landings);
        first = TeleportingPlayer.join(server, "First");
        second = TeleportingPlayer.join(server, "Second");
    }

    @AfterEach
    void tearDown() {
        mapper.close();
        Core.setCurrentRealm(originalRealm);
        MockBukkit.unmock();
    }

    private SiteHandle handle(String site, String server, String worldName) {
        return new SiteHandle(UUID.randomUUID(), SiteKey.of(site), server, worldName);
    }

    private void markers(PerspectiveRegion... regions) {
        final List<Region> collection = new ArrayList<>(List.of(regions));
        collection.add(new PointRegion("dock", new Location(world, 50, 64, 50)));
        mapper.when(() -> WorldDatapoints.readRegions(world)).thenReturn(Optional.of(collection));
    }

    @Test
    @DisplayName("the whole party lands together on the site's first arrival marker")
    void landsOnTheArrivalMarker() {
        markers(new PerspectiveRegion("beach", new Location(world, 5, 64, 5)),
                new PerspectiveRegion("dock", new Location(world, 10, 65, 20)),
                new PerspectiveRegion("Dock", new Location(world, 30, 65, 40)));

        assertTrue(placement.sendAll(List.of(first, second), handle("harbour", "here", world.getName()), null).join());

        assertEquals(new Location(world, 10, 65, 20), first.getLocation());
        assertEquals(new Location(world, 10, 65, 20), second.getLocation());
    }

    @Test
    @DisplayName("a landing the site has wins over its arrival markers")
    void namedLanding() {
        markers(new PerspectiveRegion("dock", new Location(world, 10, 65, 20)));
        landings.register("harbour", "boat", in -> Optional.of(new Location(in, 7, 70, 7)));

        placement.sendAll(List.of(first), handle("harbour", "here", world.getName()), "boat").join();
        assertEquals(new Location(world, 7, 70, 7), first.getLocation());

        placement.sendAll(List.of(second), handle("harbour", "here", world.getName()), "cave").join();
        assertEquals(new Location(world, 10, 65, 20), second.getLocation());
    }

    @Test
    @DisplayName("with no arrival marker, or no site by that name, the party lands on the world's spawn")
    void fallsBackToSpawn() {
        placement.sendAll(List.of(first), handle("harbour", "here", world.getName()), null).join();
        assertEquals(world.getSpawnLocation(), first.getLocation());

        placement.sendAll(List.of(second), handle("gone", "here", world.getName()), null).join();
        assertEquals(world.getSpawnLocation(), second.getLocation());
    }

    @Test
    @DisplayName("nobody to send, or an instance whose world isn't loaded, sends nobody")
    void sendsNobody() {
        final Location before = first.getLocation();

        assertFalse(placement.sendAll(List.<Player>of(), handle("harbour", "here", world.getName()), null).join());
        assertFalse(placement.sendAll(List.of(first), handle("harbour", "here", "sites/harbour/gone"), null).join());

        assertEquals(before, first.getLocation());
    }

    @Test
    @DisplayName("an instance on another server is refused, as there's no way to deliver there yet")
    void remoteInstance() {
        final World before = first.getWorld();

        final CompletionException thrown = assertThrows(CompletionException.class,
                () -> placement.sendAll(List.of(first), handle("harbour", "there", world.getName()), null).join());

        assertInstanceOf(UnsupportedOperationException.class, thrown.getCause());
        assertEquals(before, first.getWorld());
    }
}
