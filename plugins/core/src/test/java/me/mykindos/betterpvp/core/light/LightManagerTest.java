package me.mykindos.betterpvp.core.light;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Light;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A player carrying a light shows everyone in their world a light block where they stand, at the level of their
 * brightest light, dimmer under water. It follows them, and goes when the light does.
 */
@DisplayName("Player lights")
class LightManagerTest {

    private final LightManager lights = new LightManager();
    private ServerMock server;
    private WorldMock world;
    private Watcher carrier;
    private Watcher watcher;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("lit");
        carrier = new Watcher(server, "Carrier");
        server.addPlayer(carrier);
        watcher = new Watcher(server, "Watcher");
        server.addPlayer(watcher);
        carrier.teleport(new Location(world, 0, 64, 0));
        watcher.teleport(new Location(world, 5, 64, 0));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a light shows everyone in the world a light block of its level where the player stands")
    void shows() {
        lights.setLight(carrier, "torch", 12);

        final Light shown = (Light) watcher.seen.get(carrier.getLocation().toBlockLocation());
        assertEquals(Material.LIGHT, shown.getMaterial());
        assertEquals(12, shown.getLevel());
        assertFalse(shown.isWaterlogged());
        assertTrue(carrier.seen.containsKey(carrier.getLocation().toBlockLocation()));
    }

    @Test
    @DisplayName("under water the light is one dimmer and waterlogged, and inside a solid block it isn't shown")
    void waterAndSolid() {
        world.getBlockAt(0, 64, 0).setType(Material.WATER);
        lights.setLight(carrier, "torch", 12);
        final Light underwater = (Light) watcher.seen.get(new Location(world, 0, 64, 0));
        assertEquals(11, underwater.getLevel());
        assertTrue(underwater.isWaterlogged());

        world.getBlockAt(3, 64, 3).setType(Material.STONE);
        lights.addLight(new BPvPLight(carrier.getUniqueId(), "lantern", 15), new Location(world, 3, 64, 3));
        assertFalse(watcher.seen.containsKey(new Location(world, 3, 64, 3)));
    }

    @Test
    @DisplayName("the brightest of a player's lights is shown, and it follows them, leaving the real block behind")
    void follows() {
        lights.setLight(carrier, "torch", 8);
        lights.setLight(carrier, "hat", 14);
        assertEquals(List.of(14, 8), lights.getLightsOfPlayer(carrier.getUniqueId()).stream()
                .map(BPvPLight::getLevel).toList());

        final Location from = carrier.getLocation().toBlockLocation();
        final Location to = new Location(world, 1, 64, 0);
        lights.updateLight(carrier.getUniqueId(), to, from);

        assertEquals(Material.AIR, watcher.seen.get(from).getMaterial());
        assertEquals(14, ((Light) watcher.seen.get(to)).getLevel());
    }

    @Test
    @DisplayName("a player without lights shows nothing as they move")
    void noLights() {
        lights.updateLight(carrier.getUniqueId(), new Location(world, 1, 64, 0), carrier.getLocation());

        assertTrue(watcher.seen.isEmpty());
    }

    @Test
    @DisplayName("turning a source off, or to level 0, removes its light and shows the real block again")
    void turnsOff() {
        lights.setLight(carrier, "torch", 10);

        lights.setLight(carrier, "torch", 0);

        assertTrue(lights.getLightsOfPlayer(carrier.getUniqueId()).isEmpty());
        assertEquals(Material.AIR, watcher.seen.get(carrier.getLocation().toBlockLocation()).getMaterial());
    }

    @Test
    @DisplayName("turning one source off leaves the player's other light shining")
    void otherSourceStays() {
        lights.setLight(carrier, "torch", 10);
        lights.setLight(carrier, "hat", 6);

        lights.removeLight(carrier.getUniqueId(), "torch");

        assertEquals(6, ((Light) watcher.seen.get(carrier.getLocation().toBlockLocation())).getLevel());
    }

    @Test
    @DisplayName("removing all of a player's lights shows the real block where they stand")
    void removeAll() {
        lights.setLight(carrier, "torch", 10);

        lights.removeAllLights(carrier.getUniqueId());

        assertEquals(Material.AIR, watcher.seen.get(carrier.getLocation().toBlockLocation()).getMaterial());
    }

    @Test
    @DisplayName("a player who quits leaves no light of theirs behind")
    void quitClearsTheLights() {
        lights.setLight(carrier, "torch", 10);
        lights.setLight(carrier, "hat", 6);
        lights.setLight(watcher, "torch", 8);

        lights.removeAllLights(carrier.getUniqueId());

        assertTrue(lights.getLightsOfPlayer(carrier.getUniqueId()).isEmpty());
        assertEquals(1, lights.getObjects().size());
    }

    @Test
    @DisplayName("a player's lights are found by an equal id, not only the same id object")
    void foundByAnEqualId() {
        lights.setLight(carrier, "hat", 6);
        final UUID id = carrier.getUniqueId();
        final UUID rejoined = new UUID(id.getMostSignificantBits(), id.getLeastSignificantBits());

        assertEquals(1, lights.getLightsOfPlayer(rejoined).size());
        lights.removeAllLights(rejoined);
        assertTrue(lights.getObjects().isEmpty());
    }

    /** A player that remembers the last fake block shown at each place. */
    private static final class Watcher extends PlayerMock {

        private final Map<Location, BlockData> seen = new HashMap<>();

        Watcher(ServerMock server, String name) {
            super(server, name);
        }

        @Override
        public void sendBlockChange(Location location, BlockData data) {
            seen.put(location.toBlockLocation(), data);
        }
    }
}
