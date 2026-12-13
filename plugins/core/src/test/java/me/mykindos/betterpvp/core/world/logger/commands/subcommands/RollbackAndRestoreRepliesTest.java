package me.mykindos.betterpvp.core.world.logger.commands.subcommands;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import me.mykindos.betterpvp.core.world.logger.WorldLogHandler;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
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
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Rollback and restore say what's wrong with their arguments before touching anything, say when nothing was logged,
 * and replay what was, loading the chunks it lies in.
 */
@DisplayName("Rollback and restore replies")
class RollbackAndRestoreRepliesTest {

    private static final AtomicLong IDS = new AtomicLong(1_000);
    private static final String ROLLBACK = "core.command.worldlogger.rollback.";
    private static final String RESTORE = "core.command.worldlogger.restore.";
    private static final String COMMON = "core.command.worldlogger.common.";

    private ServerMock server;
    private WorldMock world;
    private PlayerMock player;
    private Realm originalRealm;
    private Database database;
    private RollbackSubCommand rollback;
    private RestoreSubCommand restore;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("replies");
        player = server.addPlayer();
        player.teleport(new Location(world, 0, 64, 0));
        originalRealm = Core.getCurrentRealm();
        Core.setCurrentRealm(new Realm(6, new Server(6, "replies"), new Season(6, "test", LocalDate.now())));
        database = TestPostgres.create(null, "replies");
        database.getDslContext().execute("create table world_logs_realm_6 partition of world_logs for values in (6)");
        database.getDslContext().execute(
                "create table world_logs_metadata_realm_6 partition of world_logs_metadata for values in (6)");
        final Core core = mock(Core.class);
        when(core.isEnabled()).thenReturn(true);
        when(core.getName()).thenReturn("Core");
        rollback = new RollbackSubCommand(core, mock(WorldLogHandler.class), database);
        restore = new RestoreSubCommand(core, mock(WorldLogHandler.class), database);
    }

    @AfterEach
    void tearDown() {
        Core.setCurrentRealm(originalRealm);
        MockBukkit.unmock();
    }

    private void logged(int x, int z, String action, String material, Instant when) {
        database.getDslContext().execute("insert into world_logs (id, realm, world, block_x, block_y, block_z, action, "
                + "material, time) values (" + IDS.getAndIncrement() + ", 6, 'replies', " + x + ", 64, " + z + ", '"
                + action + "', '" + material + "', " + when.toEpochMilli() + ")");
    }

    private static Instant ago(Duration duration) {
        return Instant.now().minus(duration);
    }

    /** What the player was told after running {@code command}, waiting for {@code count} replies at most. */
    private List<String> replies(Command command, int count, String... args) {
        command.execute(player, mock(Client.class), args);
        final List<String> keys = new ArrayList<>();
        final long deadline = System.currentTimeMillis() + 5_000;
        int seen = 0;
        while (seen < count && System.currentTimeMillis() < deadline) {
            final Component next = player.nextComponentMessage();
            if (next == null) {
                Thread.onSpinWait();
                continue;
            }
            seen++;
            collect(next, keys);
        }
        server.getScheduler().performTicks(5);
        keys.removeIf(key -> key.startsWith("core.prefix"));
        return keys;
    }

    private static void collect(Component component, List<String> keys) {
        if (component instanceof TranslatableComponent translatable) {
            keys.add(translatable.key());
        }
        component.children().forEach(child -> collect(child, keys));
    }

    @Test
    @DisplayName("each is named and described for the command list")
    void names() {
        assertEquals("rollback", rollback.getName());
        assertEquals("core.command.rollback.description", rollback.getDescription());
        assertEquals("restore", restore.getName());
        assertEquals("core.command.restore.description", restore.getDescription());
    }

    @Test
    @DisplayName("a restore with too few arguments shows how it's used")
    void restoreUsage() {
        assertEquals(List.of(RESTORE + "usage", RESTORE + "example"), replies(restore, 2, "radius:5"));
        assertEquals(List.of(ROLLBACK + "usage", ROLLBACK + "example"), replies(rollback, 2));
    }

    @Test
    @DisplayName("a restore needs a whole radius and a time in seconds, minutes, hours or days")
    void restoreArguments() {
        assertEquals(List.of(RESTORE + "radius.invalid"), replies(restore, 1, "radius:x", "time:1h"));
        assertEquals(List.of(RESTORE + "radius.required"), replies(restore, 1, "time:1h", "player:Steve"));
        assertEquals(List.of(RESTORE + "time.required"), replies(restore, 1, "radius:5", "player:Steve"));
        assertEquals(List.of(RESTORE + "time.invalid"), replies(restore, 1, "radius:5", "time:5w"));
        assertEquals(List.of(RESTORE + "time.invalid"), replies(restore, 1, "radius:5", "time:soon"));
    }

    @Test
    @DisplayName("a rollback says which argument is missing or wrong")
    void rollbackArguments() {
        assertEquals(List.of(COMMON + "invalid_radius"), replies(rollback, 1, "radius:x", "time:1h"));
        assertEquals(List.of(COMMON + "radius_required"), replies(rollback, 1, "time:1h", "player:Steve"));
        assertEquals(List.of(COMMON + "time_required"), replies(rollback, 1, "radius:5", "player:Steve"));
        assertEquals(List.of(COMMON + "invalid_time_format"), replies(rollback, 1, "radius:5", "time:5w"));
    }

    @Test
    @DisplayName("with nothing logged in the time given, both say so")
    void nothingLogged() {
        logged(1, 1, "BLOCK_PLACE", "STONE", ago(Duration.ofMinutes(5)));

        assertEquals(List.of(RESTORE + "start", RESTORE + "none"), replies(restore, 2, "radius:5", "time:30s"));
        assertEquals(List.of(ROLLBACK + "start", ROLLBACK + "none"), replies(rollback, 2, "radius:5", "time:30s"));
        assertEquals(Material.AIR, world.getBlockAt(1, 64, 1).getType());
    }

    @Test
    @DisplayName("a restore over days replays the latest change at each spot, loading its chunk first")
    void restoreReplaysTheLatest() {
        logged(300, 0, "BLOCK_PLACE", "OAK_PLANKS", ago(Duration.ofHours(30)));
        logged(300, 0, "BLOCK_BREAK", "OAK_PLANKS", ago(Duration.ofHours(20)));
        logged(361, 0, "BLOCK_PLACE", "BRICKS", ago(Duration.ofHours(10)));
        logged(302, 0, "BLOCK_PLACE", "NOT_A_BLOCK", ago(Duration.ofHours(10)));
        world.getBlockAt(300, 64, 0).setType(Material.DIRT);

        assertEquals(List.of(RESTORE + "start", RESTORE + "completed"), replies(restore, 2, "radius:400", "time:2d"));

        assertEquals(Material.AIR, world.getBlockAt(300, 64, 0).getType());
        assertEquals(Material.BRICKS, world.getBlockAt(361, 64, 0).getType());
        assertEquals(Material.AIR, world.getBlockAt(302, 64, 0).getType());
    }

    @Test
    @DisplayName("a rollback over hours undoes breaks too, and skips a block it doesn't know")
    void rollbackUndoesBreaks() {
        logged(2, 2, "BLOCK_BREAK", "GLASS", ago(Duration.ofHours(2)));
        logged(3, 2, "BLOCK_BREAK", "NOT_A_BLOCK", ago(Duration.ofHours(2)));
        logged(400, 2, "BLOCK_PLACE", "STONE", ago(Duration.ofHours(2)));
        world.getBlockAt(400, 64, 2).setType(Material.STONE);

        assertEquals(List.of(ROLLBACK + "start", ROLLBACK + "completed"), replies(rollback, 2, "radius:500", "time:3h"));

        assertEquals(Material.GLASS, world.getBlockAt(2, 64, 2).getType());
        assertEquals(Material.AIR, world.getBlockAt(3, 64, 2).getType());
        assertEquals(Material.AIR, world.getBlockAt(400, 64, 2).getType());
    }

    @Test
    @DisplayName("a rollback for one player finds nothing when that player changed nothing")
    void rollbackForOnePlayer() {
        logged(2, 2, "BLOCK_PLACE", "STONE", ago(Duration.ofMinutes(1)));

        assertEquals(List.of(ROLLBACK + "start", ROLLBACK + "none"),
                replies(rollback, 2, "radius:5", "time:1d", "player:Nobody"));
    }
}
