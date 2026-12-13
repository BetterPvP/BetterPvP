package me.mykindos.betterpvp.core.world.zone.discovery;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import me.mykindos.betterpvp.core.world.zone.GlobalBounds;
import me.mykindos.betterpvp.core.world.zone.Zone;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Players discover zones once, remembered across servers")
class ZoneDiscoveryServiceTest {

    private static final AtomicLong CLIENT_IDS = new AtomicLong(7000);
    private static Database database;

    private ServerMock server;
    private PlayerMock player;
    private Client client;
    private Gamer gamer;
    private ZoneDiscoveryRepository repository;
    private ZoneDiscoveryService service;

    @BeforeAll
    static void database() {
        database = TestPostgres.create(null, "zone_discovery");
    }

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
        final long id = CLIENT_IDS.incrementAndGet();
        database.getDslContext().execute("insert into clients (id, uuid, name) values (" + id + ", '"
                + player.getUniqueId() + "', 'player" + id + "')");
        client = mock(Client.class);
        when(client.getId()).thenReturn(id);
        when(client.getUniqueId()).thenReturn(player.getUniqueId());
        gamer = mock(Gamer.class, RETURNS_DEEP_STUBS);
        final ClientManager clients = mock(ClientManager.class, RETURNS_DEEP_STUBS);
        when(clients.search().online(player)).thenReturn(client);
        when(client.getGamer()).thenReturn(gamer);
        repository = new ZoneDiscoveryRepository(database);
        service = new ZoneDiscoveryService(repository, clients);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("the first visit shows the title, saves the zone and fires the event, the second does nothing")
    void theFirstVisitIsAnnouncedOnce() {
        final Zone harbour = discoverable("harbour", "The Harbour");
        service.loadForClient(client);

        service.discover(player, harbour);
        service.discover(player, harbour);

        verify(gamer.getTitleQueue(), times(1)).add(anyInt(), any());
        server.getPluginManager().assertEventFired(ZoneDiscoveredEvent.class,
                event -> event.getZone().equals(harbour));
        assertEquals(List.of("test:harbour"), keys(repository.listForClient(client.getId()).join()));
        assertEquals("The Harbour", repository.listForClient(client.getId()).join().getFirst().getDisplayName());
    }

    @Test
    @DisplayName("nothing is discovered before the player's discoveries load, or in a zone that isn't discoverable")
    void nothingBeforeLoadingOrOutsideDiscoverableZones() {
        final Zone harbour = discoverable("harbour", "The Harbour");

        service.discover(player, harbour);
        service.loadForClient(client);
        service.discover(player, Zone.builder().key(Key.key("test", "plain")).bounds(new GlobalBounds(null, l -> true))
                .build());

        verify(gamer.getTitleQueue(), never()).add(anyInt(), any());
        assertTrue(repository.listForClient(client.getId()).join().isEmpty());
    }

    @Test
    @DisplayName("a zone found on another server isn't announced again here")
    void discoveriesFollowThePlayer() {
        final Zone harbour = discoverable("harbour", "The Harbour");
        service.loadForClient(client);
        service.discover(player, harbour);

        final ZoneDiscoveryService elsewhere = new ZoneDiscoveryService(repository, mock(ClientManager.class));
        elsewhere.loadForClient(client);
        elsewhere.discover(player, harbour);

        verify(gamer.getTitleQueue(), times(1)).add(anyInt(), any());
    }

    @Test
    @DisplayName("staff can add, remove and reset discoveries, and a removed zone is announced again")
    void staffCanEditDiscoveries() {
        final Zone harbour = discoverable("harbour", "The Harbour");
        final Zone keep = discoverable("keep", "The Keep");
        service.loadForClient(client);

        service.addManual(client, harbour).join();
        service.addManual(client, keep).join();
        assertEquals(Set.of("test:harbour", "test:keep"), Set.copyOf(keys(service.list(client).join())));
        service.discover(player, harbour);
        verify(gamer.getTitleQueue(), never()).add(anyInt(), any());

        service.remove(client, harbour).join();
        assertEquals(List.of("test:keep"), keys(service.list(client).join()));
        service.discover(player, harbour);
        verify(gamer.getTitleQueue(), times(1)).add(anyInt(), any());

        service.reset(client).join();
        assertTrue(service.list(client).join().isEmpty());
        service.clear(player.getUniqueId());
        service.discover(player, keep);
        verify(gamer.getTitleQueue(), times(1)).add(anyInt(), any());
    }

    @Test
    @DisplayName("a zone keeps one id, and its stored name follows the latest display name")
    void aZoneKeepsOneId() {
        final Long first = repository.ensureZoneId("test:renamed", "Old Name").join();
        final Long second = repository.ensureZoneId("test:renamed", "New Name").join();
        repository.insertDiscovery(client.getId(), first).join();
        repository.insertDiscovery(client.getId(), first).join();

        assertEquals(first, second);
        assertEquals(1, repository.listForClient(client.getId()).join().size());
        assertEquals("New Name", repository.listForClient(client.getId()).join().getFirst().getDisplayName());
        assertEquals(first, repository.loadForClient(client.getId()).join().get("test:renamed"));
    }

    private static Zone discoverable(String name, String display) {
        return Zone.builder().key(Key.key("test", name)).displayName(Component.text(display))
                .bounds(new GlobalBounds(null, location -> true))
                .discovery(ZoneDiscovery.builder().subtitle(Component.text(display)).build())
                .build();
    }

    private static List<String> keys(List<ZoneDiscoveryRecord> records) {
        return records.stream().map(ZoneDiscoveryRecord::getZoneKey).toList();
    }
}
