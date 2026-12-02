package me.mykindos.betterpvp.core.world.logger;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Block changes are logged per realm, read back newest first and purged after a week")
class WorldLogRepositoryTest {

    private Realm originalRealm;
    private Database database;
    private WorldLogRepository repository;

    @BeforeEach
    void setUp() {
        originalRealm = Core.getCurrentRealm();
        Core.setCurrentRealm(new Realm(3, new Server(3, "logs"), new Season(3, "test", LocalDate.now())));
        database = TestPostgres.create(null, "world_logs");
        // A core that isn't enabled runs the purge timer once, straight away.
        repository = new WorldLogRepository(database, mock(Core.class));
    }

    @AfterEach
    void tearDown() {
        Core.setCurrentRealm(originalRealm);
    }

    @Test
    @DisplayName("a block's logs come back newest first with their metadata, ten to a page")
    void logsComeBackNewestFirst() {
        final Instant now = Instant.now();
        final List<WorldLog> logs = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            logs.add(log(5, 64, 5, WorldLogAction.BLOCK_PLACE, now.minusSeconds(i))
                    .metadata("PlayerName", "builder" + i).build());
        }
        logs.add(log(6, 64, 5, WorldLogAction.BLOCK_BREAK, now).metadata("Source", "Explosion").build());

        repository.saveLogs(logs);
        final WorldLogSession first = session(5, 64, 5);
        repository.processSession(first, 1);
        final WorldLogSession second = session(5, 64, 5);
        repository.processSession(second, 2);

        assertEquals(10, first.getData().size());
        assertEquals(1, first.getPages());
        assertEquals("builder0", first.getData().getFirst().getMetadata().get("PlayerName"));
        assertEquals("BLOCK_PLACE", first.getData().getFirst().getAction());
        assertEquals(List.of("builder10", "builder11"), second.getData().stream()
                .map(entry -> entry.getMetadata().get("PlayerName")).toList());
        final WorldLogSession other = session(6, 64, 5);
        repository.processSession(other, 1);
        assertEquals(1, other.getData().size());
        assertEquals(Map.of("Source", "Explosion"), other.getData().getFirst().getMetadata());
    }

    @Test
    @DisplayName("a metadata value longer than 255 characters is cut to 252 and an ellipsis")
    void longMetadataIsCut() {
        repository.saveLogs(List.of(log(1, 1, 1, WorldLogAction.BLOCK_BREAK, Instant.now())
                .metadata("Note", "x".repeat(300)).build()));

        final WorldLogSession session = session(1, 1, 1);
        repository.processSession(session, 1);

        assertEquals("x".repeat(252) + "...", session.getData().getFirst().getMetadata().get("Note"));
    }

    @Test
    @DisplayName("purging drops this realm's logs older than the cutoff and keeps the rest")
    void purgingDropsOldLogs() {
        repository.saveLogs(List.of(
                log(2, 2, 2, WorldLogAction.BLOCK_PLACE, Instant.now().minus(Duration.ofDays(10)))
                        .metadata("PlayerName", "old").build(),
                log(2, 2, 2, WorldLogAction.BLOCK_BREAK, Instant.now().minus(Duration.ofDays(1)))
                        .metadata("PlayerName", "new").build()));
        repository.saveLogs(List.of());

        repository.purgeLogs(7);

        final WorldLogSession session = session(2, 2, 2);
        repository.processSession(session, 1);
        assertEquals(List.of("BLOCK_BREAK"), session.getData().stream().map(WorldLog::getAction).toList());
    }

    @Test
    @DisplayName("creating the realm's partitions again is harmless, and a block with no logs reads empty")
    void partitionsAreIdempotent() {
        repository.createPartitions();
        new WorldLogRepository(database, mock(Core.class));

        final WorldLogSession session = session(9, 9, 9);
        repository.processSession(session, 1);
        assertTrue(session.getData().isEmpty());
    }

    @Test
    @Disabled("CLANS-259: a log with no metadata stops the inspected list at that row")
    @DisplayName("a log with no metadata still shows, along with the older logs after it")
    void aLogWithoutMetadataStillShows() {
        final Instant now = Instant.now();
        repository.saveLogs(List.of(
                log(4, 4, 4, WorldLogAction.BLOCK_BREAK, now).build(),
                log(4, 4, 4, WorldLogAction.BLOCK_PLACE, now.minusSeconds(5)).metadata("PlayerName", "a").build()));

        final WorldLogSession session = session(4, 4, 4);
        repository.processSession(session, 1);

        assertEquals(2, session.getData().size());
    }

    private static WorldLog.WorldLogBuilder log(int x, int y, int z, WorldLogAction action, Instant time) {
        return WorldLog.builder().world("overworld").blockX(x).blockY(y).blockZ(z).action(action)
                .material("STONE").metadata(new HashMap<>()).time(time);
    }

    private static WorldLogSession session(int x, int y, int z) {
        final World world = mock(World.class);
        when(world.getName()).thenReturn("overworld");
        final Block block = mock(Block.class);
        when(block.getWorld()).thenReturn(world);
        when(block.getX()).thenReturn(x);
        when(block.getY()).thenReturn(y);
        when(block.getZ()).thenReturn(z);
        final WorldLogSession session = new WorldLogSession();
        session.setBlock(block);
        return session;
    }
}
