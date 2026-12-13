package me.mykindos.betterpvp.core.cooldowns.persistent;

import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.database.AsyncDSLContext;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A persistent cooldown is a row in the shared database: it runs from when it starts, ends early when cleared, reads
 * as over once it expires, and reads as still running when the database can't answer.
 */
class PersistentCooldownServiceTest {

    // The migrations seed client 1
    private static final long CLIENT = 1;

    private static Database database;
    private final Player player = mock(Player.class);
    private PersistentCooldownRepository repository;
    private PersistentCooldownService cooldowns;

    @BeforeAll
    static void start() {
        database = TestPostgres.create(null, "persistent_cooldowns");
    }

    @BeforeEach
    void setUp() {
        database.getDslContext().execute("DELETE FROM player_cooldowns");
        final ClientManager clients = mock(ClientManager.class, RETURNS_DEEP_STUBS);
        when(clients.search().online(player).getId()).thenReturn(CLIENT);
        repository = new PersistentCooldownRepository(database);
        cooldowns = new PersistentCooldownService(repository, clients);
    }

    @Test
    void aCooldownNeverStartedIsNotRunning() {
        assertEquals(Duration.ZERO, cooldowns.remaining(player, "pickaxe").join());
        assertFalse(cooldowns.isOnCooldown(player, "pickaxe").join());
    }

    @Test
    void aStartedCooldownRunsForItsDuration() {
        cooldowns.start(player, "pickaxe", Duration.ofMinutes(10)).join();

        final Duration remaining = cooldowns.remaining(player, "pickaxe").join();
        assertTrue(remaining.compareTo(Duration.ofMinutes(9)) > 0 && remaining.compareTo(Duration.ofMinutes(10)) <= 0,
                "remaining " + remaining);
        assertTrue(cooldowns.isOnCooldown(player, "pickaxe").join());
        assertFalse(cooldowns.isOnCooldown(player, "reward").join(), "each key is its own cooldown");
    }

    @Test
    void startingAgainRestartsIt() {
        cooldowns.start(player, "pickaxe", Duration.ofMinutes(10)).join();
        cooldowns.start(player, "pickaxe", Duration.ofSeconds(30)).join();

        assertTrue(cooldowns.remaining(player, "pickaxe").join().compareTo(Duration.ofSeconds(30)) <= 0);
    }

    @Test
    void aClearedCooldownIsOver() {
        cooldowns.start(player, "pickaxe", Duration.ofMinutes(10)).join();

        cooldowns.clear(player, "pickaxe").join();

        assertFalse(cooldowns.isOnCooldown(player, "pickaxe").join());
    }

    @Test
    void pruningDropsOnlyExpiredRows() {
        repository.set(CLIENT, "old", 1_000).join();
        repository.set(CLIENT, "live", Long.MAX_VALUE).join();

        assertEquals(1, repository.pruneExpired(System.currentTimeMillis()).join());
        cooldowns.pruneExpired();

        assertEquals(0, repository.expiresAt(CLIENT, "old").join());
        assertEquals(Long.MAX_VALUE, repository.expiresAt(CLIENT, "live").join());
    }

    @Test
    void aCooldownTheDatabaseCannotReadIsStillRunning() {
        final Database broken = mock(Database.class);
        final AsyncDSLContext context = mock(AsyncDSLContext.class);
        when(broken.getAsyncDslContext()).thenReturn(context);
        final IllegalStateException down = new IllegalStateException("down");
        when(context.executeAsync(any())).thenReturn(CompletableFuture.failedFuture(down));
        when(context.executeAsyncVoid(any())).thenReturn(CompletableFuture.failedFuture(down));
        final PersistentCooldownRepository failing = new PersistentCooldownRepository(broken);

        assertEquals(Long.MAX_VALUE, failing.expiresAt(CLIENT, "pickaxe").join());
        assertEquals(0, failing.pruneExpired(0).join());
        failing.set(CLIENT, "pickaxe", 5).join();
        failing.clear(CLIENT, "pickaxe").join();
    }
}
