package me.mykindos.betterpvp.core.client.repository;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.ClientConfig;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.events.ClientJoinEvent;
import me.mykindos.betterpvp.core.client.events.ClientQuitEvent;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.gamer.properties.GamerProperty;
import me.mykindos.betterpvp.core.client.properties.ClientProperty;
import me.mykindos.betterpvp.core.client.properties.ClientPropertyUpdateEvent;
import me.mykindos.betterpvp.core.combat.attack.MeleeCombatSettings;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.feature.ConstructorGraph;
import me.mykindos.betterpvp.core.logging.PendingLog;
import me.mykindos.betterpvp.core.logging.SubmittedLogs;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineBase;
import net.kyori.adventure.text.Component;
import org.bukkit.attribute.Attribute;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.ServerLoadEvent;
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

import java.net.InetAddress;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A client's way through a server: they can't load before the server has, loading them lets them in or turns them away,
 * staff and developers get past a full or banned login, joining fills in missing settings and updates a changed name,
 * and leaving records the time played and lets the cached client go.
 */
class ClientListenerTest {

    private ServerMock server;
    private MockedStatic<JavaPlugin> plugins;
    private Core core;
    private ClientManager clients;
    private ClientSQLLayer sql;
    private SearchEngineBase<Client> search;
    private MeleeCombatSettings melee;
    private ClientListener listener;
    private PlayerMock player;
    private Client client;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        core = mock(Core.class);
        plugins = Mockito.mockStatic(JavaPlugin.class, Mockito.CALLS_REAL_METHODS);
        plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(core);
        clients = mock(ClientManager.class);
        sql = mock(ClientSQLLayer.class);
        when(clients.getSqlLayer()).thenReturn(sql);
        search = mock(SearchEngineBase.class);
        when(clients.search()).thenReturn(search);
        melee = mock(MeleeCombatSettings.class);
        when(melee.getPlayerBaseAttackSpeed()).thenReturn(1024.0);
        final TypedConfig<ClientConfig> config = mock(TypedConfig.class);
        when(config.get()).thenReturn(new ClientConfig(true, true, false, 2, "pepper", 5_000, 0, 3_600.0, "shop"));
        listener = new ConstructorGraph(Map.of(Core.class, core, ClientManager.class, clients,
                MeleeCombatSettings.class, melee, TypedConfig.class, config)).get(ClientListener.class);

        player = server.addPlayer("Steve");
        client = client(player.getUniqueId(), "Steve", Rank.PLAYER);
        when(search.online(player)).thenReturn(client);
        when(search.online(player.getUniqueId())).thenReturn(Optional.of(client));
    }

    @AfterEach
    void tearDown() {
        plugins.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("Nobody loads before the server has, then a client that loads gets in and one that doesn't is kicked")
    void loadingWaitsForTheServer() throws Exception {
        final AsyncPlayerPreLoginEvent early = login(AsyncPlayerPreLoginEvent.Result.ALLOWED);
        listener.onLoad(early);
        assertEquals(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, early.getLoginResult());

        when(clients.loadOnline(player.getUniqueId(), "Steve")).thenReturn(CompletableFuture.completedFuture(Optional.of(client)));
        listener.onServerLoad(new ServerLoadEvent(ServerLoadEvent.LoadType.STARTUP));
        assertTrue(client.isOnline(), "players already online are loaded with the server");

        final AsyncPlayerPreLoginEvent loaded = login(AsyncPlayerPreLoginEvent.Result.ALLOWED);
        listener.onLoad(loaded);
        assertEquals(AsyncPlayerPreLoginEvent.Result.ALLOWED, loaded.getLoginResult());

        when(clients.loadOnline(player.getUniqueId(), "Steve")).thenReturn(CompletableFuture.completedFuture(Optional.empty()));
        final AsyncPlayerPreLoginEvent failed = login(AsyncPlayerPreLoginEvent.Result.ALLOWED);
        listener.onLoad(failed);
        assertEquals(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, failed.getLoginResult());
    }

    @Test
    @DisplayName("Staff get past a full server, developers past a ban, and the address is stored hashed with the pepper")
    void loginRulesByRank() throws Exception {
        final AsyncPlayerPreLoginEvent full = login(AsyncPlayerPreLoginEvent.Result.KICK_FULL);
        listener.onPlayerPreLogin(full);
        assertEquals(AsyncPlayerPreLoginEvent.Result.KICK_FULL, full.getLoginResult());
        client.setRank(Rank.TRIAL_MOD);
        listener.onPlayerPreLogin(full);
        assertEquals(AsyncPlayerPreLoginEvent.Result.ALLOWED, full.getLoginResult());

        final AsyncPlayerPreLoginEvent banned = login(AsyncPlayerPreLoginEvent.Result.KICK_BANNED);
        listener.onPlayerPreLogin(banned);
        assertEquals(AsyncPlayerPreLoginEvent.Result.KICK_BANNED, banned.getLoginResult());
        client.setRank(Rank.DEVELOPER);
        listener.onPlayerPreLogin(banned);
        assertEquals(AsyncPlayerPreLoginEvent.Result.ALLOWED, banned.getLoginResult());

        final String hashed = UtilFormat.hashWithSalt(InetAddress.getLoopbackAddress().getHostAddress(), "pepper");
        verify(sql).saveClientAddress(client, hashed);
    }

    @Test
    @DisplayName("Logging in leaves a console line")
    void loggingInLeavesAConsoleLine() {
        try (SubmittedLogs logs = SubmittedLogs.capture()) {
            listener.onPlayerPreLogin(login(AsyncPlayerPreLoginEvent.Result.ALLOWED));

            final List<PendingLog> lines = logs.startingWith("Steve (" + player.getUniqueId() + ") logged in");
            assertEquals(1, lines.size());
            assertEquals("", lines.getFirst().getAction());
        }
    }

    @Test
    @DisplayName("A player is turned away when the server holds the most it may, or when their client never loaded")
    void aFullServerTurnsPlayersAway() throws Exception {
        server.addPlayer("Alex");
        final AsyncPlayerPreLoginEvent full = login(AsyncPlayerPreLoginEvent.Result.ALLOWED);
        listener.onPlayerPreLogin(full);
        assertEquals(AsyncPlayerPreLoginEvent.Result.KICK_FULL, full.getLoginResult());

        when(search.online(player.getUniqueId())).thenReturn(Optional.empty());
        final AsyncPlayerPreLoginEvent unloaded = login(AsyncPlayerPreLoginEvent.Result.ALLOWED);
        listener.onPlayerPreLogin(unloaded);
        assertEquals(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, unloaded.getLoginResult());
        verify(sql, never()).saveClientAddress(eq(client), Mockito.anyString());
    }

    @Test
    @DisplayName("Joining fills in every missing setting, converts an old sidebar flag, makes admins operators and records a new name")
    void joiningFillsInSettings() {
        client.getProperties().getMap().put(ClientProperty.SIDEBAR_MODE.name(), false);
        client.setRank(Rank.ADMIN);
        player.setName("Steve2");

        listener.onPlayerJoin(new PlayerJoinEvent(player, Component.empty()));
        listener.onJoin(new PlayerJoinEvent(player, Component.empty()));

        assertTrue(client.isOnline());
        assertEquals(Boolean.TRUE, client.getProperty(ClientProperty.CHAT_ENABLED).orElseThrow());
        assertEquals("DISABLED", client.getProperty(ClientProperty.SIDEBAR_MODE).orElseThrow());
        assertEquals(Boolean.FALSE, client.getProperty(ClientProperty.MAP_PLAYER_NAMES).orElseThrow());
        assertEquals("", client.getProperty(ClientProperty.MEDIA_CHANNEL).orElseThrow());
        assertEquals(Rank.ShowTag.SHORT.name(), client.getProperty(ClientProperty.SHOW_TAG).orElseThrow());
        assertEquals(0L, (long) client.getProperty(ClientProperty.LAST_LOGIN).orElseThrow());
        assertTrue(player.isOp());
        verify(sql).updateClientName(client, "Steve2");
        assertEquals("Steve2", client.getName());
        assertTrue(player.hasMetadata("clientId"));
    }

    @Test
    @DisplayName("Logging in starts the session clock, and quitting adds the session to the time played")
    void sessionsAreTimed() {
        listener.onClientLogin(new ClientJoinEvent(client, player));
        // MockBukkit players carry no attack speed attribute, so only the missing-attribute path runs here
        assertNull(player.getAttribute(Attribute.ATTACK_SPEED));
        assertTrue(client.getConnectionTime() > 0);

        client.getProperties().getMap().put(ClientProperty.TIME_PLAYED.name(), 60_000L);
        client.setConnectionTime(System.currentTimeMillis() - 5_000);
        listener.onClientQuit(new ClientQuitEvent(client, player));

        final long played = (long) client.getProperty(ClientProperty.TIME_PLAYED).orElseThrow();
        assertTrue(played >= 65_000 && played < 70_000, String.valueOf(played));
        assertTrue((long) client.getGamer().getProperty(GamerProperty.TIME_PLAYED).orElseThrow() >= 5_000);
        verify(clients).saveProperty(eq(client), eq(ClientProperty.TIME_PLAYED.name()), eq(played));
        verify(clients).saveGamerProperty(eq(client.getGamer()), eq(GamerProperty.TIME_PLAYED.name()), Mockito.any());
    }

    @Test
    @DisplayName("Leaving flushes the client's changes and then unloads it, and a stored setting change is not saved again")
    void leavingUnloads() {
        when(clients.getStoredExact(player.getUniqueId())).thenReturn(Optional.of(client));
        when(clients.session(player.getUniqueId())).thenReturn(7L);
        when(clients.flush(player.getUniqueId())).thenReturn(CompletableFuture.completedFuture(null));
        client.setOnline(true);

        listener.onLeave(new PlayerQuitEvent(player, Component.empty(), PlayerQuitEvent.QuitReason.DISCONNECTED));

        assertFalse(client.isOnline());
        verify(clients).unload(client, 7L);

        listener.onSettingsUpdated(new ClientPropertyUpdateEvent(client, "CHAT_ENABLED", true, false, true));
        verify(clients, never()).saveProperty(client, "CHAT_ENABLED", true);
        listener.onSettingsUpdated(new ClientPropertyUpdateEvent(client, "CHAT_ENABLED", true, false));
        verify(clients).saveProperty(client, "CHAT_ENABLED", true);
    }

    @Test
    @DisplayName("A client with nothing left to save is unloaded after the quit event, when the player no longer counts as online")
    void leavingUnloadsAfterTheQuitEvent() {
        when(core.isEnabled()).thenReturn(true);
        when(clients.getStoredExact(player.getUniqueId())).thenReturn(Optional.of(client));
        when(clients.session(player.getUniqueId())).thenReturn(7L);
        when(clients.flush(player.getUniqueId())).thenReturn(CompletableFuture.completedFuture(null));

        listener.onLeave(new PlayerQuitEvent(player, Component.empty(), PlayerQuitEvent.QuitReason.DISCONNECTED));
        verify(clients, never()).unload(client, 7L);

        server.getScheduler().performOneTick();
        verify(clients).unload(client, 7L);
    }

    @Test
    @DisplayName("The periodic update pushes queued properties and stats even when fetching outside data fails")
    void thePeriodicUpdateAlwaysFlushes() {
        listener.processStatUpdates();

        verify(clients).processPropertyUpdates(true);
        verify(clients).processStatUpdates(Mockito.any());
    }

    private AsyncPlayerPreLoginEvent login(AsyncPlayerPreLoginEvent.Result result) {
        final AsyncPlayerPreLoginEvent event = new AsyncPlayerPreLoginEvent("Steve", InetAddress.getLoopbackAddress(),
                player.getUniqueId());
        event.setLoginResult(result);
        return event;
    }

    private static Client client(UUID uuid, String name, Rank rank) {
        return new Client(42, new Gamer(42, uuid.toString()), uuid.toString(), name, rank);
    }
}
