package me.mykindos.betterpvp.core.world.logger.commands.subcommands;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import me.mykindos.betterpvp.core.world.logger.WorldLogHandler;
import org.bukkit.Location;
import org.bukkit.Material;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Restoring a chunk replays the latest logged place or break of each block in the player's chunk")
class RestoreChunkSubCommandTest {

    private static final AtomicLong IDS = new AtomicLong(1);

    private ServerMock server;
    private WorldMock world;
    private PlayerMock player;
    private Realm originalRealm;
    private Database database;
    private RestoreChunkSubCommand restoreChunk;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("griefed");
        player = server.addPlayer();
        player.teleport(new Location(world, 5, 64, 5));
        originalRealm = Core.getCurrentRealm();
        Core.setCurrentRealm(new Realm(4, new Server(4, "restorechunk"), new Season(4, "test", LocalDate.now())));
        database = TestPostgres.create(null, "restorechunk");
        database.getDslContext().execute("create table world_logs_realm_4 partition of world_logs for values in (4)");
        database.getDslContext().execute(
                "create table world_logs_metadata_realm_4 partition of world_logs_metadata for values in (4)");
        final Core core = mock(Core.class);
        when(core.isEnabled()).thenReturn(true);
        when(core.getName()).thenReturn("Core");
        restoreChunk = new RestoreChunkSubCommand(core, mock(WorldLogHandler.class), database);
    }

    @AfterEach
    void tearDown() {
        Core.setCurrentRealm(originalRealm);
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a block whose last log is a place gets the logged material, one whose last log is a break is cleared")
    void replaysTheLatestChange() {
        logged("griefed", 1, 64, 1, "BLOCK_PLACE", "OAK_PLANKS", Duration.ofDays(2));
        logged("griefed", 2, 64, 2, "BLOCK_PLACE", "STONE", Duration.ofDays(2));
        logged("griefed", 2, 64, 2, "BLOCK_BREAK", "STONE", Duration.ofDays(1));
        logged("griefed", 3, 64, 3, "BLOCK_BREAK", "DIRT", Duration.ofDays(2));
        logged("griefed", 3, 64, 3, "BLOCK_PLACE", "BRICKS", Duration.ofHours(1));
        world.getBlockAt(2, 64, 2).setType(Material.STONE);

        restoreChunk.execute(player, mock(Client.class));

        tickUntil(() -> world.getBlockAt(3, 64, 3).getType() == Material.BRICKS);
        assertEquals(Material.OAK_PLANKS, world.getBlockAt(1, 64, 1).getType());
        assertEquals(Material.AIR, world.getBlockAt(2, 64, 2).getType());
    }

    @Test
    @DisplayName("blocks in another chunk or another world, and other kinds of log, are left alone")
    void onlyThisChunk() {
        logged("griefed", 15, 64, 15, "BLOCK_PLACE", "GLASS", Duration.ofMinutes(5));
        logged("griefed", 16, 64, 0, "BLOCK_PLACE", "GLASS", Duration.ofMinutes(5));
        logged("griefed", 0, 64, -1, "BLOCK_PLACE", "GLASS", Duration.ofMinutes(5));
        logged("elsewhere", 4, 64, 4, "BLOCK_PLACE", "GLASS", Duration.ofMinutes(5));
        logged("griefed", 6, 64, 6, "BLOCK_EXPLODE", "GLASS", Duration.ofMinutes(5));

        restoreChunk.execute(player, mock(Client.class));

        tickUntil(() -> world.getBlockAt(15, 64, 15).getType() == Material.GLASS);
        assertEquals(Material.AIR, world.getBlockAt(16, 64, 0).getType());
        assertEquals(Material.AIR, world.getBlockAt(0, 64, -1).getType());
        assertEquals(Material.AIR, world.getBlockAt(4, 64, 4).getType());
        assertEquals(Material.AIR, world.getBlockAt(6, 64, 6).getType());
    }

    @Test
    @DisplayName("a logged material that no longer exists is skipped without stopping the rest")
    void unknownMaterial() {
        logged("griefed", 7, 64, 7, "BLOCK_PLACE", "NOT_A_BLOCK", Duration.ofMinutes(5));
        logged("griefed", 8, 64, 8, "BLOCK_PLACE", "GLASS", Duration.ofMinutes(5));

        restoreChunk.execute(player, mock(Client.class));

        tickUntil(() -> world.getBlockAt(8, 64, 8).getType() == Material.GLASS);
        assertEquals(Material.AIR, world.getBlockAt(7, 64, 7).getType());
    }

    @Test
    @DisplayName("a chunk with more changes than one tick's worth is replayed over several ticks")
    void manyChanges() {
        for (int x = 0; x < 16; x++) {
            logged("griefed", x, 64, 9, "BLOCK_PLACE", "GLASS", Duration.ofMinutes(5));
            logged("griefed", x, 65, 9, "BLOCK_PLACE", "GLASS", Duration.ofMinutes(5));
        }

        restoreChunk.execute(player, mock(Client.class));

        tickUntil(() -> world.getBlockAt(15, 65, 9).getType() == Material.GLASS
                && world.getBlockAt(0, 64, 9).getType() == Material.GLASS);
        for (int x = 0; x < 16; x++) {
            assertEquals(Material.GLASS, world.getBlockAt(x, 64, 9).getType());
            assertEquals(Material.GLASS, world.getBlockAt(x, 65, 9).getType());
        }
    }

    /** The query runs off the main thread, so tick until its replay shows up. */
    private void tickUntil(BooleanSupplier done) {
        final long deadline = System.currentTimeMillis() + 10_000;
        while (!done.getAsBoolean() && System.currentTimeMillis() < deadline) {
            server.getScheduler().performTicks(1);
            Thread.onSpinWait();
        }
        server.getScheduler().performTicks(5);
        assertTrue(done.getAsBoolean(), "the restore never finished");
    }

    private void logged(String worldName, int x, int y, int z, String action, String material, Duration ago) {
        final long id = IDS.getAndIncrement();
        database.getDslContext().execute("insert into world_logs (id, realm, world, block_x, block_y, block_z, action, "
                + "material, time) values (" + id + ", 4, '" + worldName + "', " + x + ", " + y + ", " + z + ", '"
                + action + "', '" + material + "', " + Instant.now().minus(ago).toEpochMilli() + ")");
    }
}
