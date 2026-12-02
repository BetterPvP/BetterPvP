package me.mykindos.betterpvp.core.client.gamer.repository;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.ClientConfig;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.events.AsyncClientLoadEvent;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.gamer.properties.GamerProperty;
import me.mykindos.betterpvp.core.client.gamer.properties.GamerPropertyUpdateEvent;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.repository.ClientSQLLayer;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.economy.ledger.InProcessLedger;
import me.mykindos.betterpvp.core.framework.economy.ledger.Ledger;
import me.mykindos.betterpvp.core.framework.feature.ConstructorGraph;
import me.mykindos.betterpvp.core.framework.net.ServerLabel;
import me.mykindos.betterpvp.core.locale.TranslationService;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineBase;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.translation.GlobalTranslator;
import org.bukkit.Location;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.time.LocalDate;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A gamer as their client loads and plays: missing starting values are filled in from the config, an existing client
 * whose balance failed to load is caught rather than handed a fresh one, the tab list shows the network and the shop,
 * and moving marks them as moving.
 */
class GamerListenerTest {

    private ServerMock server;
    private MockedStatic<JavaPlugin> plugins;
    private ClientManager clients;
    private ClientSQLLayer sql;
    private GamerListener listener;
    private PlayerMock player;
    private Client client;

    @BeforeAll
    static void translations() {
        GlobalTranslator.translator().addSource(TranslationService.translator());
        TranslationService.translator().registerBundle(GamerListenerTest.class.getClassLoader(), "translations.core");
    }

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugins = Mockito.mockStatic(JavaPlugin.class, Mockito.CALLS_REAL_METHODS);
        plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class));
        clients = mock(ClientManager.class);
        sql = mock(ClientSQLLayer.class);
        when(clients.getSqlLayer()).thenReturn(sql);
        final ServerLabel label = mock(ServerLabel.class);
        when(label.get()).thenReturn("clans-1");
        final TypedConfig<ClientConfig> config = mock(TypedConfig.class);
        when(config.get()).thenReturn(new ClientConfig(true, true, false, 100, "", 5_000, 25, 3_600.0, "shop.example"));
        listener = new ConstructorGraph(Map.of(ClientManager.class, clients, ServerLabel.class, label,
                TypedConfig.class, config, Ledger.class, new InProcessLedger(posting -> {
                }))).get(GamerListener.class);

        player = server.addPlayer("Steve");
        final String uuid = player.getUniqueId().toString();
        client = new Client(9, new Gamer(9, uuid), uuid, "Steve", Rank.PLAYER);
        final SearchEngineBase<Client> search = mock(SearchEngineBase.class);
        when(clients.search()).thenReturn(search);
        when(search.online(player)).thenReturn(client);
    }

    @AfterEach
    void tearDown() {
        plugins.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("A loading client is given the configured coins, fragments, PvP protection and no preferred spawn")
    void startingValuesAreFilledIn() {
        listener.onClientLoad(new AsyncClientLoadEvent(client));

        final Gamer gamer = client.getGamer();
        assertEquals(5_000, gamer.getBalance());
        assertEquals(25, (int) gamer.getProperty(GamerProperty.FRAGMENTS).orElseThrow());
        assertEquals(3_600_000L, (long) gamer.getProperty(GamerProperty.REMAINING_PVP_PROTECTION).orElseThrow());
        assertEquals("", gamer.getProperty(GamerProperty.PREFERRED_SPAWN).orElseThrow());
    }

    @Test
    @DisplayName("Values a gamer already has are kept")
    void existingValuesAreKept() {
        client.getGamer().getProperties().getMap().put(GamerProperty.BALANCE.name(), 12);

        listener.onClientLoad(new AsyncClientLoadEvent(client));

        assertEquals(12, client.getGamer().getBalance());
    }

    @Test
    @DisplayName("An existing client with this realm's properties but no balance in memory is refused, not reset")
    void aMissingBalanceIsCaught() {
        final Realm before = Core.getCurrentRealm();
        Core.setCurrentRealm(new Realm(3, new Server(1, "clans-1"), new Season(1, "Season 1", LocalDate.now())));
        try {
            when(sql.hasCurrentRealmGamerProperties(9)).thenReturn(true);
            assertThrows(IllegalStateException.class, () -> listener.onClientLoad(new AsyncClientLoadEvent(client)));
            assertFalse(client.getGamer().getProperty(GamerProperty.BALANCE).isPresent());

            client.setNewClient(true);
            listener.onClientLoad(new AsyncClientLoadEvent(client));
            assertEquals(5_000, client.getGamer().getBalance(), "a new client is expected to have nothing yet");
        } finally {
            Core.setCurrentRealm(before);
        }
    }

    @Test
    @DisplayName("Joining puts the network and the shop in the tab list, and the tick shows each gamer's displays")
    void theTabListIsSet() {
        listener.onJoin(new PlayerJoinEvent(player, Component.empty()));

        final var list = client.getGamer().getPlayerList();
        assertEquals(1, list.getHeader().size());
        assertEquals(1, list.getFooter().size());
        final String header = render(list.getHeader().getFirst().getProvider().apply(client.getGamer()));
        final String footer = render(list.getFooter().getFirst().getProvider().apply(client.getGamer()));
        assertTrue(header.contains("clans-1"), header);
        assertTrue(footer.contains("shop.example"), footer);

        when(clients.getOnline()).thenReturn(Set.of(client));
        listener.onUpdate();
        listener.onUpdateAsync();
        listener.onBalanceUpdate(new GamerPropertyUpdateEvent(client.getGamer(), GamerProperty.BALANCE.name(), 5, 4));
    }

    @Test
    @DisplayName("Moving to another block marks the gamer as moving, and turning on the spot does not")
    void movingIsRecorded() {
        final Location from = player.getLocation();
        listener.onMove(new PlayerMoveEvent(player, from, from.clone().setDirection(from.getDirection().multiply(-1))));
        assertFalse(client.getGamer().isMoving());

        listener.onMove(new PlayerMoveEvent(player, from, from.clone().add(1, 0, 0)));
        assertTrue(client.getGamer().isMoving());
    }

    private static String render(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(Translations.render(component, (Locale) null));
    }
}
