package me.mykindos.betterpvp.core.client.repository;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.events.AsyncClientLoadEvent;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.network.PlayerChange;
import me.mykindos.betterpvp.core.client.network.PlayerChanges;
import me.mykindos.betterpvp.core.client.stats.impl.IStat;
import me.mykindos.betterpvp.core.playerstate.session.PlayerDataFlushesFixture;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.notNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Where a server's clients come from and go: loaded from the database for a joining player, looked up offline,
 * unloaded once the player leaves, and saved with a note to the server holding a player who isn't here.
 */
class ClientManagerTest {

    private ServerMock server;
    private MockedStatic<JavaPlugin> plugins;
    private final ClientSQLLayer sql = mock(ClientSQLLayer.class);
    private final ClientLoads loads = mock(ClientLoads.class);
    private final ClientWrites writes = mock(ClientWrites.class);
    private final PlayerChanges changes = mock(PlayerChanges.class);
    private final List<Object> events = new CopyOnWriteArrayList<>();
    private ClientManager manager;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        final Core core = mock(Core.class);
        plugins = Mockito.mockStatic(JavaPlugin.class, Mockito.CALLS_REAL_METHODS);
        plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(core);
        server.getPluginManager().registerEvents(new Recorder(), MockBukkit.createMockPlugin());
        when(writes.flush(any(UUID.class), anyBoolean())).thenReturn(CompletableFuture.completedFuture(null));
        when(writes.flushStats(any(), any())).thenReturn(CompletableFuture.completedFuture(null));
        when(sql.save(any())).thenReturn(CompletableFuture.completedFuture(null));
        manager = new ClientManager(core, sql, loads, writes, changes, PlayerDataFlushesFixture.create());
    }

    @AfterEach
    void tearDown() {
        plugins.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("A joining player with no record gets a new one, stored online, and each join starts a new session")
    void aNewPlayerIsCreated() {
        final UUID id = UUID.randomUUID();
        final Client created = client(id, "Steve", Rank.PLAYER);
        when(loads.byUuid(id)).thenReturn(Optional.empty());
        when(sql.create(id, "Steve")).thenReturn(created);

        final Client loaded = manager.loadOnline(id, "Steve").join().orElseThrow();

        assertSame(created, loaded);
        assertTrue(loaded.isOnline());
        assertSame(created, manager.getStoredExact(id).orElseThrow());
        assertEquals(1, manager.session(id));
        assertTrue(events.stream().anyMatch(AsyncClientLoadEvent.class::isInstance));
    }

    @Test
    @DisplayName("A client already held is updated in place from the database, so references to it stay good")
    void aHeldClientIsUpdatedInPlace() {
        final UUID id = UUID.randomUUID();
        final Client held = client(id, "Steve", Rank.PLAYER);
        manager.load(held);
        when(loads.byUuid(id)).thenReturn(Optional.of(client(id, "Steve", Rank.ADMIN)));

        final Client loaded = manager.loadOnline(id, "Steve").join().orElseThrow();

        assertSame(held, loaded);
        assertEquals(Rank.ADMIN, held.getRank());
    }

    @Test
    @DisplayName("A player already playing here is answered from memory without reading the database")
    void aPlayerHereIsAnsweredFromMemory() {
        final PlayerMock player = server.addPlayer();
        final Client held = client(player.getUniqueId(), player.getName(), Rank.PLAYER);
        manager.load(held);

        assertSame(held, manager.loadOnline(player.getUniqueId(), player.getName()).join().orElseThrow());
        verify(loads, never()).byUuid(any());
    }

    @Test
    @DisplayName("A database failure while joining leaves no client rather than failing the join")
    void aFailedLoadIsEmpty() {
        final UUID id = UUID.randomUUID();
        when(loads.byUuid(id)).thenThrow(new IllegalStateException("database down"));

        assertTrue(manager.loadOnline(id, "Steve").join().isEmpty());
        assertTrue(manager.getStoredExact(id).isEmpty());
    }

    @Test
    @DisplayName("Offline lookups use the held copy first, by UUID or by name in any case, and the database after")
    void offlineLookups() {
        final UUID id = UUID.randomUUID();
        final Client held = client(id, "Steve", Rank.PLAYER);
        manager.load(held);

        assertSame(held, manager.loadOffline(id).orElseThrow());
        assertSame(held, manager.loadOffline("steve").orElseThrow());
        verifyNoInteractions(sql);

        final UUID otherId = UUID.randomUUID();
        final Client stored = client(otherId, "Alex", Rank.PLAYER);
        when(loads.byUuid(otherId)).thenReturn(Optional.of(stored));
        when(loads.byName("Nobody")).thenReturn(Optional.empty());

        assertSame(stored, manager.loadOffline(otherId).orElseThrow());
        assertTrue(manager.loadOffline("Nobody").isEmpty());
        assertTrue(manager.loadOffline((UUID) null).isEmpty());
    }

    @Test
    @DisplayName("A client is unloaded once its player has left, and only by the session that loaded it")
    void unloading() {
        final PlayerMock player = server.addPlayer();
        final Client here = client(player.getUniqueId(), player.getName(), Rank.PLAYER);
        final UUID goneId = UUID.randomUUID();
        final Client gone = client(goneId, "Gone", Rank.PLAYER);
        manager.load(here);
        manager.load(gone);

        manager.unload(here);
        assertTrue(manager.getStoredExact(player.getUniqueId()).isPresent());

        manager.unload(gone, 5);
        assertTrue(manager.getStoredExact(goneId).isPresent());

        manager.unload(gone, manager.session(goneId));
        assertTrue(manager.getStoredExact(goneId).isEmpty());
    }

    @Test
    @DisplayName("Online clients are those whose player is here, and rank and combat lists come from them")
    void onlineQueries() {
        final PlayerMock admin = server.addPlayer();
        final PlayerMock player = server.addPlayer();
        final Client adminClient = client(admin.getUniqueId(), admin.getName(), Rank.ADMIN);
        final Client playerClient = client(player.getUniqueId(), player.getName(), Rank.PLAYER);
        manager.load(adminClient);
        manager.load(playerClient);
        manager.load(client(UUID.randomUUID(), "Away", Rank.ADMIN));
        playerClient.getGamer().setLastDamaged(System.currentTimeMillis());

        assertEquals(3, manager.getLoaded().size());
        assertEquals(Set.of(adminClient, playerClient), manager.getOnline());
        assertEquals(Set.<Player>of(admin), Set.copyOf(manager.getPlayersOfRank(Rank.MODERATOR)));
        assertEquals(List.<Player>of(player), manager.getPlayersInCombat());
        assertEquals(List.<Player>of(admin), manager.getPlayersOutOfCombat());
        assertTrue(manager.isInCombat(player));
        assertFalse(manager.isMoving(player));

        manager.sendMessageToRank("Staff", Component.text("hello"), Rank.ADMIN);
        assertNotNull(admin.nextComponentMessage());
        assertNull(player.nextComponentMessage());
    }

    @Test
    @DisplayName("A property of a player on another server is written now and that server is told, one here waits for the batch")
    void propertiesOfPlayersElsewhereAreAnnounced() {
        final PlayerMock player = server.addPlayer();
        final Client here = client(player.getUniqueId(), player.getName(), Rank.PLAYER);
        final UUID awayId = UUID.randomUUID();
        final Client away = client(awayId, "Away", Rank.PLAYER);

        manager.saveProperty(here, "CHAT", true);
        manager.saveProperty(away, "CHAT", true);

        verify(writes).saveProperty(here, "CHAT", true, null);
        verify(changes, timeout(2_000)).announce(awayId, PlayerChange.PROPERTIES);
        verify(changes, never()).announce(eq(player.getUniqueId()), any());
    }

    @Test
    @DisplayName("Once this server claims a player, their writes carry the claim's version ceiling")
    void anArrivalSetsTheCeiling() {
        final UUID id = UUID.randomUUID();
        final Client held = client(id, "Steve", Rank.PLAYER);
        manager.load(held);
        when(loads.byUuid(id)).thenReturn(Optional.of(client(id, "Steve", Rank.MODERATOR)));

        manager.arrived(id, 3).join();
        manager.saveProperty(held, "CHAT", true);
        manager.saveGamerProperty(held.getGamer(), "BALANCE", 5);

        assertEquals(Rank.MODERATOR, held.getRank());
        verify(writes).saveProperty(eq(held), eq("CHAT"), eq(true), notNull());
        verify(writes).saveGamerProperty(eq(held.getGamer()), eq("BALANCE"), eq(5), notNull());
    }

    @Test
    @DisplayName("Saving a client tells the other servers its rank changed once the write lands")
    void aSaveAnnouncesTheRank() {
        final UUID id = UUID.randomUUID();
        final Client client = client(id, "Steve", Rank.ADMIN);

        manager.save(client);

        verify(changes).announce(id, PlayerChange.RANK);
    }

    @Test
    @DisplayName("Ignoring and un-ignoring change the client's list and the database")
    void ignores() {
        final Client client = client(UUID.randomUUID(), "Steve", Rank.PLAYER);
        final Client target = client(UUID.randomUUID(), "Alex", Rank.PLAYER);

        manager.saveIgnore(client, target);
        assertTrue(client.getIgnores().contains(target.getUniqueId()));
        verify(sql).saveIgnore(client, target);

        manager.removeIgnore(client, target);
        assertFalse(client.getIgnores().contains(target.getUniqueId()));
        verify(sql).removeIgnore(client, target);
    }

    @Test
    @DisplayName("Property and stat batches go to the database layer")
    void batchesGoToTheDatabase() {
        when(writes.flushAll(false)).thenReturn(CompletableFuture.completedFuture(null));
        manager.processPropertyUpdates(false).join();
        manager.processStatUpdates(null).join();

        verify(writes).flushAll(false);
        verify(writes).flushStats(Set.of(), null);
    }

    @Test
    @DisplayName("A stat added for a player held here but playing on another server is written and that server is told")
    void anOfflineStatIsAnnounced() {
        // Held here, the lookup answers on this thread, where the Core lookup is stubbed
        final UUID id = UUID.randomUUID();
        final Client stored = client(id, "Away", Rank.PLAYER);
        manager.load(stored);

        final IStat stat = mock(IStat.class);
        when(stat.isSavable()).thenReturn(true);

        manager.incrementStatOffline(id, stat, 2.0);

        verify(changes, timeout(2_000)).announce(id, PlayerChange.STATS);
        verify(writes, timeout(2_000)).flush(id, true);
        verify(writes, timeout(2_000)).flushStats(eq(Set.of(stored)), any());
    }

    private static Client client(UUID id, String name, Rank rank) {
        return new Client(1, new Gamer(1, id.toString()), id.toString(), name, rank);
    }

    public class Recorder implements Listener {

        @EventHandler
        public void onLoad(AsyncClientLoadEvent event) {
            events.add(event);
        }
    }
}
