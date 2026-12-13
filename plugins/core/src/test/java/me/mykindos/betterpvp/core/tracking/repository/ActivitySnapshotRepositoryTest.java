package me.mykindos.betterpvp.core.tracking.repository;

import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import me.mykindos.betterpvp.core.tracking.ActivitySnapshot;
import me.mykindos.betterpvp.core.tracking.PlayerActivityService;
import me.mykindos.betterpvp.core.tracking.TestActivity;
import me.mykindos.betterpvp.core.tracking.model.GridKey;
import me.mykindos.betterpvp.core.world.model.BPvPWorld;
import org.bukkit.Location;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("The activity snapshot repository")
class ActivitySnapshotRepositoryTest {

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

    @Test
    @DisplayName("a snapshot is saved as one row per cell, and an empty one saves nothing")
    void repository() {
        final Database database = TestPostgres.create(null, "activity");
        final ActivitySnapshotRepository repository = new ActivitySnapshotRepository(database);
        service.recordKill(at(0, 0));
        service.recordPresence(at(-20, 40));

        repository.persist(service.refreshSnapshot(Map.of(GridKey.of(at(0, 0)), 2)));
        repository.persist(new ActivitySnapshot(1L, List.of()));

        final var rows = database.getDslContext().fetch(
                "select world, chunk_x, chunk_z, heat_value, current_players, combat_events from player_activity_snapshots"
                        + " order by heat_value desc");
        assertEquals(2, rows.size());
        assertEquals(BPvPWorld.MAIN_WORLD_NAME, rows.get(0).get("world"));
        assertEquals(5.0, rows.get(0).get("heat_value", Double.class));
        assertEquals(2, rows.get(0).get("current_players", Integer.class));
        assertEquals(1, rows.get(0).get("combat_events", Integer.class));
        assertEquals(-2, rows.get(1).get("chunk_x", Integer.class));
        assertEquals(2, rows.get(1).get("chunk_z", Integer.class));
    }
}
