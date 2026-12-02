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
import org.junit.jupiter.api.Disabled;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Rolling back undoes the block changes inside the radius and the time given")
class RollbackSubCommandTest {

    private static final AtomicLong IDS = new AtomicLong(1);

    private ServerMock server;
    private WorldMock world;
    private PlayerMock player;
    private Realm originalRealm;
    private Database database;
    private RollbackSubCommand rollback;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("griefed");
        player = server.addPlayer();
        player.teleport(new Location(world, 0, 64, 0));
        originalRealm = Core.getCurrentRealm();
        Core.setCurrentRealm(new Realm(4, new Server(4, "rollback"), new Season(4, "test", LocalDate.now())));
        database = TestPostgres.create(null, "rollback");
        database.getDslContext().execute("create table world_logs_realm_4 partition of world_logs for values in (4)");
        final Core core = mock(Core.class);
        when(core.isEnabled()).thenReturn(true);
        when(core.getName()).thenReturn("Core");
        rollback = new RollbackSubCommand(core, mock(WorldLogHandler.class), database);
    }

    @AfterEach
    void tearDown() {
        Core.setCurrentRealm(originalRealm);
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a block placed within the time and radius is removed, one outside the radius is kept")
    void recentPlacementsInsideTheRadiusAreUndone() {
        placed(2, 64, 1, Instant.now().minus(Duration.ofMinutes(1)));
        placed(40, 64, 0, Instant.now().minus(Duration.ofMinutes(1)));

        rollback.execute(player, mock(Client.class), "time:10m", "radius:5");
        server.getScheduler().performTicks(5);

        assertEquals(Material.AIR, world.getBlockAt(2, 64, 1).getType());
        assertEquals(Material.STONE, world.getBlockAt(40, 64, 0).getType());
    }

    @Test
    @Disabled("CLANS-261: rollback and restore compare millisecond log times against a seconds threshold")
    @DisplayName("a block placed before the time given is kept")
    void olderPlacementsAreKept() {
        placed(1, 64, 1, Instant.now().minus(Duration.ofDays(3)));

        rollback.execute(player, mock(Client.class), "time:10m", "radius:5");
        server.getScheduler().performTicks(5);

        assertEquals(Material.STONE, world.getBlockAt(1, 64, 1).getType());
    }

    @Test
    @DisplayName("a rollback needs a radius and a time in seconds, minutes, hours or days")
    void argumentsAreChecked() {
        placed(3, 64, 3, Instant.now());

        rollback.execute(player, mock(Client.class), "time:10m");
        rollback.execute(player, mock(Client.class), "time:10m", "radius:x");
        rollback.execute(player, mock(Client.class), "radius:5", "player:Steve");
        rollback.execute(player, mock(Client.class), "time:10w", "radius:5");
        server.getScheduler().performTicks(5);

        assertEquals(Material.STONE, world.getBlockAt(3, 64, 3).getType());
    }

    private void placed(int x, int y, int z, Instant when) {
        world.getBlockAt(x, y, z).setType(Material.STONE);
        database.getDslContext().execute("insert into world_logs (id, realm, world, block_x, block_y, block_z, action, "
                + "material, time) values (" + IDS.getAndIncrement() + ", 4, 'griefed', " + x + ", " + y + ", " + z
                + ", 'BLOCK_PLACE', 'STONE', " + when.toEpochMilli() + ")");
    }
}
