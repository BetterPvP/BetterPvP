package me.mykindos.betterpvp.core.world.site;

import io.papermc.paper.event.player.AsyncPlayerSpawnLocationEvent;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.events.ClientJoinEvent;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import me.mykindos.betterpvp.core.world.WorldHandler;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.io.StringReader;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A player whose site needs a world opened before they can go back is let in, then sent once it is open: to the spot
 * they left if the site keeps it and the same instance came back, else to its arrival point, else to their fallback.
 */
@DisplayName("Returning a player to a site that has to be opened again")
class ResidencyReturnTest {

    private static final String CATALOGUE = """
            camp:
              world:
                slime: "camps/"
              lifecycle: OWNED
              anchorable: true
              rejoin: RESUME
              rejoin-at: EXACT
            outpost:
              world:
                adopt: "Outpost"
              lifecycle: PERMANENT
              anchorable: true
              rejoin: RESUME
              rejoin-at: SPAWN_POINT
            trial:
              world:
                clone: "templates/trial"
              lifecycle: ON_DEMAND
              rejoin: REINSTANCE
            """;

    private static final UUID PLAYER = UUID.randomUUID();
    private static final long CLIENT_ID = 9L;
    private static final SiteKey CAMP = SiteKey.of("camp", 42L);

    private final Map<String, World> worlds = new HashMap<>();
    private final Map<ResidencyStore.Kind, Residence> stored = new EnumMap<>(ResidencyStore.Kind.class);
    private final LoginArrivals logins = mock(LoginArrivals.class);

    private Realm originalRealm;
    private MockedStatic<Bukkit> bukkit;
    private Placement placement;
    private ResidencyStore store;
    private SiteInstances instances;
    private ClientManager clients;
    private Client client;
    private Player player;
    private Location spawn;
    private Residency residency;

    @BeforeEach
    void setUp() {
        originalRealm = Core.getCurrentRealm();
        Core.setCurrentRealm(new Realm(1, new Server(1, "here"), new Season(1, "test", LocalDate.now())));
        bukkit = Mockito.mockStatic(Bukkit.class);
        bukkit.when(() -> Bukkit.getWorld(anyString())).thenAnswer(call -> worlds.get(call.getArgument(0, String.class)));

        placement = mock(Placement.class);
        store = mock(ResidencyStore.class);
        instances = mock(SiteInstances.class);
        clients = mock(ClientManager.class);
        client = mock(Client.class);
        player = mock(Player.class);
        final WorldHandler worldHandler = mock(WorldHandler.class);
        spawn = new Location(world("world"), 0.5, 70, 0.5);

        when(client.getId()).thenReturn(CLIENT_ID);
        when(clients.getStoredExact(PLAYER)).thenReturn(Optional.of(client));
        when(player.getUniqueId()).thenReturn(PLAYER);
        when(player.getName()).thenReturn("Returner");
        when(instances.find(any())).thenReturn(Optional.empty());
        when(store.load(CLIENT_ID)).thenReturn(stored);
        when(worldHandler.getSpawnLocation()).thenReturn(spawn);

        final SiteRegistry registry = new SiteRegistry(mock(Core.class));
        registry.load(YamlConfiguration.loadConfiguration(new StringReader(CATALOGUE)));
        residency = new Residency(mock(Core.class), clients, store, registry, instances, placement, worldHandler,
                logins);
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
        Core.setCurrentRealm(originalRealm);
    }

    private World world(String name) {
        return worlds.computeIfAbsent(name, key -> {
            final World world = mock(World.class);
            when(world.getName()).thenReturn(key);
            when(world.getSpawnLocation()).thenReturn(new Location(world, 8, 80, 8));
            return world;
        });
    }

    /** A camp left on a server that has since gone, so it has to be opened again wherever it lands. */
    private UUID leftCampElsewhere() {
        final UUID instance = UUID.randomUUID();
        stored.put(ResidencyStore.Kind.RESIDENCE, new Residence(CAMP, instance,
                new ServerLocation("gone", new Location(null, 1.5, 65, 2.5, 90f, 10f))));
        return instance;
    }

    private void reopensAs(SiteHandle handle, CompletableFuture<Boolean> sent) {
        when(placement.locate(eq(handle.getKey()), any())).thenReturn(CompletableFuture.completedFuture(handle));
        when(placement.send(player, handle)).thenReturn(sent);
    }

    private void join() {
        residency.loginLocation(PLAYER);
        residency.rejoin(player);
    }

    @Test
    @DisplayName("the same camp opened again puts the player back on the spot they left")
    void backOnTheSpot() {
        final UUID instance = leftCampElsewhere();
        final World camp = world("camps/42");
        reopensAs(new SiteHandle(instance, CAMP, "here", "camps/42"), CompletableFuture.completedFuture(true));

        join();

        verify(player).teleportAsync(new Location(camp, 1.5, 65, 2.5, 90f, 10f));
    }

    @Test
    @DisplayName("a different instance of the camp, or one whose world isn't here, leaves the player at its arrival")
    void arrivalWhenTheSpotMeansNothing() {
        leftCampElsewhere();
        world("camps/42");
        reopensAs(new SiteHandle(UUID.randomUUID(), CAMP, "here", "camps/42"), CompletableFuture.completedFuture(true));

        join();

        verify(player, never()).teleportAsync(any());
    }

    @Test
    @DisplayName("the same instance whose world isn't loaded here leaves the player where the send put them")
    void sameInstanceElsewhere() {
        final UUID instance = leftCampElsewhere();
        reopensAs(new SiteHandle(instance, CAMP, "there", "camps/42"), CompletableFuture.completedFuture(true));

        join();

        verify(player, never()).teleportAsync(any());
    }

    @Test
    @DisplayName("a send that fails, or a camp that can't be found, sends the player to their fallback")
    void fallbackWhenItFails() {
        final UUID instance = leftCampElsewhere();
        reopensAs(new SiteHandle(instance, CAMP, "here", "camps/42"), CompletableFuture.completedFuture(false));

        join();
        verify(player).teleportAsync(spawn);

        when(placement.locate(eq(CAMP), any())).thenReturn(CompletableFuture.failedFuture(new IllegalStateException("no host")));
        join();
        verify(player, Mockito.times(2)).teleportAsync(spawn);
    }

    @Test
    @DisplayName("a site that always opens a new instance waits for one, and lands the player at its arrival")
    void reinstance() {
        stored.put(ResidencyStore.Kind.RESIDENCE, new Residence(SiteKey.of("trial"), UUID.randomUUID(),
                new ServerLocation("here", new Location(world("sites/trial/a"), 1, 2, 3))));
        reopensAs(new SiteHandle(UUID.randomUUID(), SiteKey.of("trial"), "here", "sites/trial/b"),
                CompletableFuture.completedFuture(true));

        assertTrue(residency.loginLocation(PLAYER).isEmpty(), "nothing is chosen until it is open");
        residency.rejoin(player);

        verify(placement).locate(eq(SiteKey.of("trial")), any());
        verify(player, never()).teleportAsync(any());
    }

    @Test
    @DisplayName("a site resting dormant is woken rather than walked into")
    void dormant() {
        final World outpost = world("Outpost");
        final SiteInstance instance = new SiteInstance(UUID.randomUUID(), SiteKey.of("outpost"), "Outpost",
                SiteInstance.State.DORMANT);
        when(instances.find(instance.getId())).thenReturn(Optional.of(instance));
        stored.put(ResidencyStore.Kind.RESIDENCE, new Residence(SiteKey.of("outpost"), instance.getId(),
                new ServerLocation("here", new Location(outpost, 1, 2, 3))));
        reopensAs(new SiteHandle(instance.getId(), SiteKey.of("outpost"), "here", "Outpost"),
                CompletableFuture.completedFuture(true));

        assertTrue(residency.loginLocation(PLAYER).isEmpty());
        residency.rejoin(player);

        verify(placement).locate(eq(SiteKey.of("outpost")), any());
        verify(player, never()).teleportAsync(any());
    }

    @Test
    @DisplayName("a live instance whose world isn't loaded here can't be resumed, so the player goes to spawn")
    void readyButUnloaded() {
        final SiteInstance instance = new SiteInstance(UUID.randomUUID(), SiteKey.of("outpost"), "Outpost",
                SiteInstance.State.READY);
        when(instances.find(instance.getId())).thenReturn(Optional.of(instance));
        stored.put(ResidencyStore.Kind.RESIDENCE, new Residence(SiteKey.of("outpost"), instance.getId(),
                new ServerLocation("here", new Location(null, 1, 2, 3))));

        assertEquals(Optional.of(spawn), residency.loginLocation(PLAYER));
    }

    @Test
    @DisplayName("a player with no loaded client is left where the server put them")
    void noClient() {
        when(clients.getStoredExact(PLAYER)).thenReturn(Optional.empty());

        assertTrue(residency.loginLocation(PLAYER).isEmpty());
        verify(store, never()).load(CLIENT_ID);
    }

    @Test
    @DisplayName("someone already online when the server came up has their rows read on join, and isn't moved")
    void alreadyOnline() {
        leftCampElsewhere();

        residency.onJoin(new ClientJoinEvent(client, player));
        residency.rejoin(player);

        verify(store).load(CLIENT_ID);
        verify(placement, never()).locate(any(), any());
    }

    @Test
    @DisplayName("the login position is chosen while connecting, for a player whose site takes them back now")
    void spawnLocationWhileConnecting() {
        final World outpost = world("Outpost");
        final SiteInstance instance = new SiteInstance(UUID.randomUUID(), SiteKey.of("outpost"), "Outpost",
                SiteInstance.State.READY);
        when(instances.find(instance.getId())).thenReturn(Optional.of(instance));
        stored.put(ResidencyStore.Kind.RESIDENCE, new Residence(SiteKey.of("outpost"), instance.getId(),
                new ServerLocation("here", new Location(outpost, 1, 2, 3))));
        final AsyncPlayerSpawnLocationEvent event = mock(AsyncPlayerSpawnLocationEvent.class, Answers.RETURNS_DEEP_STUBS);
        when(event.getConnection().getProfile().getId()).thenReturn(PLAYER);

        residency.onSpawnLocation(event);

        verify(event).setSpawnLocation(outpost.getSpawnLocation());
    }

    @Test
    @DisplayName("a connection without a profile id is left alone")
    void spawnLocationWithoutId() {
        final AsyncPlayerSpawnLocationEvent event = mock(AsyncPlayerSpawnLocationEvent.class, Answers.RETURNS_DEEP_STUBS);
        when(event.getConnection().getProfile().getId()).thenReturn(null);

        residency.onSpawnLocation(event);

        verify(event, never()).setSpawnLocation(any());
        verify(clients, never()).getStoredExact(any());
    }

    @Test
    @DisplayName("a player somebody sent, such as staff sent to the server itself, is not resumed into a site here")
    void sentPlayerIsNotResumed() {
        final World outpost = world("Outpost");
        final SiteInstance instance = new SiteInstance(UUID.randomUUID(), SiteKey.of("outpost"), "Outpost",
                SiteInstance.State.READY);
        when(instances.find(instance.getId())).thenReturn(Optional.of(instance));
        stored.put(ResidencyStore.Kind.RESIDENCE, new Residence(SiteKey.of("outpost"), instance.getId(),
                new ServerLocation("here", new Location(outpost, 1, 2, 3))));
        when(logins.wasSent(PLAYER)).thenReturn(true);
        final AsyncPlayerSpawnLocationEvent event = mock(AsyncPlayerSpawnLocationEvent.class, Answers.RETURNS_DEEP_STUBS);
        when(event.getConnection().getProfile().getId()).thenReturn(PLAYER);

        residency.onSpawnLocation(event);

        verify(event, never()).setSpawnLocation(any());
    }
}
