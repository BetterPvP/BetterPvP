package me.mykindos.betterpvp.core.client.repository;

import com.github.benmanes.caffeine.cache.Cache;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.ClientConfig;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.network.PlayerChanges;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.config.FixedConfig;
import me.mykindos.betterpvp.core.database.AsyncDSLContext;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.playerstate.PlayerStateCapture;
import me.mykindos.betterpvp.core.playerstate.PlayerStateStore;
import me.mykindos.betterpvp.core.playerstate.session.PlayerDataFlushes;
import me.mykindos.betterpvp.core.playerstate.session.PlayerDataFlushesFixture;
import me.mykindos.betterpvp.core.playerstate.session.PlayerHandoff;
import me.mykindos.betterpvp.core.playerstate.session.PlayerLeases;
import me.mykindos.betterpvp.sessions.SessionProtocol;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.lang.reflect.Field;
import java.time.Duration;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A server that takes a player over reads them again without losing what it changed and has yet to write, and fences
 * its writes for as long as it holds them.
 */
@DisplayName("A player's arrival on a server")
class ClientArrivalTest {

    private static final String PROTECTION = "REMAINING_PVP_PROTECTION";

    private final UUID id = UUID.randomUUID();
    private final AtomicLong nanos = new AtomicLong();
    private final ClientLoads loads = mock(ClientLoads.class);
    private ClientWrites writes;
    private ClientManager manager;
    private Client held;
    private PlayerDataFlushes flushes;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() throws ReflectiveOperationException {
        MockBukkit.mock();
        final Database database = mock(Database.class);
        final AsyncDSLContext async = mock(AsyncDSLContext.class);
        when(database.getDslContext()).thenReturn(DSL.using(SQLDialect.POSTGRES));
        when(database.getAsyncDslContext()).thenReturn(async);
        when(async.executeAsyncVoid(any())).thenReturn(CompletableFuture.completedFuture(null));
        writes = spy(new ClientWrites(database, FixedConfig.of(ClientConfig.read(new ExtendedYamlConfiguration()))));
        flushes = PlayerDataFlushesFixture.create();
        manager = new ClientManager(mock(Core.class), new ClientSQLLayer(database, writes), loads, writes,
                mock(PlayerChanges.class), flushes, nanos::get);

        held = client();
        final Field store = ClientManager.class.getDeclaredField("store");
        store.setAccessible(true);
        ((Cache<UUID, Client>) store.get(manager)).put(id, held);
        when(loads.byUuid(id)).thenReturn(Optional.of(client()));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("defaults a first login sets before the claim are kept and written under the new lease")
    void defaultsSurviveTheReRead() {
        held.setNewClient(true);
        // As GamerListener does on the client load, before the player is claimed
        held.getGamer().getProperties().getMap().put(PROTECTION, 3_600_000L);
        manager.saveGamerProperty(held.getGamer(), PROTECTION, 3_600_000L);

        manager.arrived(id, 42).join();

        assertEquals(3_600_000L, held.getGamer().getProperties().getMap().get(PROTECTION));
        assertTrue(held.isNewClient());
        verify(writes).saveGamerProperty(held.getGamer(), PROTECTION, 3_600_000L, SessionProtocol.firstVersion(43));
    }

    @Test
    @DisplayName("a reclaim keeps the changes made while the player was handed over, under the new lease")
    void reclaimKeepsUnwrittenChanges() {
        manager.arrived(id, 42).join();
        held.getGamer().getProperties().getMap().put(PROTECTION, 5L);
        manager.saveGamerProperty(held.getGamer(), PROTECTION, 5L);

        manager.arrived(id, 44).join();

        assertEquals(5L, held.getGamer().getProperties().getMap().get(PROTECTION));
        verify(writes).saveGamerProperty(held.getGamer(), PROTECTION, 5L, SessionProtocol.firstVersion(45));
    }

    @Test
    @DisplayName("writes stay fenced however long the player stays")
    void aLongStayStaysFenced() {
        manager.arrived(id, 42).join();
        nanos.addAndGet(TimeUnit.MINUTES.toNanos(15));

        manager.saveGamerProperty(held.getGamer(), PROTECTION, 1L);

        verify(writes).saveGamerProperty(held.getGamer(), PROTECTION, 1L, SessionProtocol.firstVersion(43));
    }

    @Test
    @DisplayName("writes stay fenced for ten minutes after the player is released, then go to whoever holds them")
    void aReleasedPlayerStaysFencedForAWhile() {
        manager.arrived(id, 42).join();
        manager.released(id, 42);

        nanos.addAndGet(TimeUnit.MINUTES.toNanos(9));
        manager.saveGamerProperty(held.getGamer(), PROTECTION, 1L);
        verify(writes).saveGamerProperty(held.getGamer(), PROTECTION, 1L, SessionProtocol.firstVersion(43));

        nanos.addAndGet(TimeUnit.MINUTES.toNanos(2));
        manager.saveGamerProperty(held.getGamer(), PROTECTION, 2L);
        verify(writes).saveGamerProperty(eq(held.getGamer()), eq(PROTECTION), eq(2L), isNull());
    }

    @Test
    @DisplayName("an old lease's release does not unfence the newer lease this server holds the player under")
    void anOldReleaseLeavesTheNewLease() {
        manager.arrived(id, 42).join();
        manager.arrived(id, 44).join();
        manager.released(id, 42);
        nanos.addAndGet(TimeUnit.MINUTES.toNanos(15));

        manager.saveGamerProperty(held.getGamer(), PROTECTION, 1L);

        verify(writes).saveGamerProperty(held.getGamer(), PROTECTION, 1L, SessionProtocol.firstVersion(45));
    }

    @Test
    @DisplayName("a player the handoff releases is unfenced ten minutes later")
    void aReleaseThroughTheHandoffReachesTheClient() {
        final PlayerLeases leases = mock(PlayerLeases.class);
        final PlayerStateStore store = mock(PlayerStateStore.class);
        when(leases.claim(any(), any())).thenReturn(CompletableFuture.completedFuture(OptionalLong.of(42)));
        when(leases.release(any(), anyLong())).thenReturn(CompletableFuture.completedFuture(true));
        when(store.fence(any(), anyLong())).thenReturn(CompletableFuture.completedFuture(null));
        when(store.load(any())).thenReturn(CompletableFuture.completedFuture(Optional.empty()));
        final PlayerHandoff handoff = new PlayerHandoff(leases, store, mock(PlayerStateCapture.class), flushes);

        handoff.arrive(id, Duration.ofSeconds(1)).join();
        handoff.releaseUnjoined(id);
        nanos.addAndGet(TimeUnit.MINUTES.toNanos(11));
        manager.saveGamerProperty(held.getGamer(), PROTECTION, 1L);

        verify(writes).saveGamerProperty(eq(held.getGamer()), eq(PROTECTION), eq(1L), isNull());
    }

    private Client client() {
        return new Client(7L, new Gamer(7L, id.toString()), id.toString(), "Steve", Rank.PLAYER);
    }
}
