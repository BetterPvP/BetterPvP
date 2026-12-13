package me.mykindos.betterpvp.core.tracking;

import me.mykindos.betterpvp.core.tracking.model.GridKey;
import me.mykindos.betterpvp.core.tracking.model.HeatCell;
import me.mykindos.betterpvp.core.tracking.model.ZoneClassification;
import me.mykindos.betterpvp.core.world.model.BPvPWorld;
import org.bukkit.Location;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * Activity tracking heats up each chunk where players stand, fight and kill, cools every chunk over time, and ranks
 * them into hotspots, active, quiet and empty ground.
 */
@DisplayName("Activity tracking")
class ActivityTrackingTest {

    private final PlayerActivityService service = TestActivity.service();
    private ServerMock server;
    private WorldMock main;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        main = server.addSimpleWorld(BPvPWorld.MAIN_WORLD_NAME);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private Location at(int x, int z) {
        return new Location(main, x, 64, z);
    }

    @Nested
    @DisplayName("the heat grid")
    class Grid {

        @Test
        @DisplayName("presence, combat and kills heat the chunk they happen in, by their weights")
        void heats() {
            service.recordPresence(at(1, 1));
            service.recordCombat(at(15, 15));
            service.recordKill(at(8, 8));
            service.recordPresence(at(16, 0));

            assertEquals(8, service.getHeatAt(at(0, 0)));
            assertEquals(1, service.getHeatAt(at(20, 0)));
            assertEquals(0, service.getHeatAt(at(-1, 0)));
            final HeatCell cell = service.getCells().get(new GridKey(BPvPWorld.MAIN_WORLD_NAME, 0, 0));
            assertEquals(1, cell.getTotalVisits());
            assertEquals(2, cell.getCombatEvents());
        }

        @Test
        @DisplayName("heat decays by its factor, cells that cool too far are dropped, and the peak is remembered")
        void decays() {
            for (int i = 0; i < 4; i++) {
                service.recordPresence(at(0, 0));
            }
            service.recordPresence(at(40, 40));

            service.decay();

            assertEquals(2, service.getHeatAt(at(0, 0)));
            assertEquals(1, service.getCells().size());
            assertEquals(4, service.getCells().get(GridKey.of(at(0, 0))).getPeakHeat());
        }

        @Test
        @DisplayName("heat is classed as hotspot, active, quiet or empty by its thresholds")
        void classifies() {
            assertEquals(ZoneClassification.HOTSPOT, service.classify(30));
            assertEquals(ZoneClassification.ACTIVE, service.classify(29.9));
            assertEquals(ZoneClassification.ACTIVE, service.classify(15));
            assertEquals(ZoneClassification.QUIET, service.classify(6));
            assertEquals(ZoneClassification.EMPTY, service.classify(5.9));
            assertEquals(ZoneClassification.EMPTY, service.getClassification(at(100, 100)));
        }

        @Test
        @DisplayName("a snapshot ranks cells hottest first, with the live player counts given")
        void snapshots() {
            assertNull(service.getSnapshot());
            assertTrue(service.getTopHotspots(3).isEmpty());
            for (int i = 0; i < 7; i++) {
                service.recordKill(at(0, 0));
            }
            service.recordKill(at(32, 0));
            service.recordPresence(at(64, 0));

            final ActivitySnapshot snapshot = service.refreshSnapshot(Map.of(GridKey.of(at(0, 0)), 3));

            assertEquals(List.of(35.0, 5.0, 1.0), snapshot.entries().stream().map(ActivitySnapshot.Entry::heatValue).toList());
            final ActivitySnapshot.Entry hottest = snapshot.entries().getFirst();
            assertEquals(3, hottest.currentPlayers());
            assertEquals(7, hottest.combatEvents());
            assertEquals(ZoneClassification.HOTSPOT, hottest.classification());
            assertEquals(0, snapshot.entries().get(1).currentPlayers());
            assertEquals(2, service.getTopHotspots(2).size());
            assertEquals(snapshot, service.getSnapshot());
        }
    }
}
