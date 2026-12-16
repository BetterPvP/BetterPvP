package me.mykindos.betterpvp.core.world.site;

import io.papermc.paper.event.player.AsyncPlayerSpawnLocationEvent;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.events.ClientJoinEvent;
import me.mykindos.betterpvp.core.framework.net.Arrival;
import me.mykindos.betterpvp.core.framework.net.LocalSiteDirectory;
import me.mykindos.betterpvp.core.framework.net.PlayerTransfer;
import me.mykindos.betterpvp.core.framework.net.RemoteInstance;
import me.mykindos.betterpvp.core.framework.net.SiteHosts;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import me.mykindos.betterpvp.core.playerstate.session.PlayerHandoff;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.io.StringReader;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@DisplayName("Reading why a player came while they log in, and spawning them in their site")
class LoginArrivalsTest {

    private static final String HERE = "camp-1";
    private static final String THERE = "camp-2";
    private static final SiteKey CAMP = SiteKey.of("camp", 42L);
    private static final String CAMP_WORLD = "sites/camp/42";

    private static final String CATALOGUE = """
            camp:
              world:
                own: "camps/"
              lifecycle: OWNED
            """;

    private Realm originalRealm;
    private MockedStatic<Bukkit> bukkit;
    private SiteRegistry registry;
    private final SiteInstances instances = mock(SiteInstances.class);
    private final Placement placement = mock(Placement.class);
    private final LocalPlacement local = mock(LocalPlacement.class);
    private final PlayerHandoff handoff = mock(PlayerHandoff.class);
    private final SiteHosts hosts = mock(SiteHosts.class);
    private final PlayerTransfer transfers = mock(PlayerTransfer.class);
    private final Residency residency = mock(Residency.class);
    private final LocalSiteDirectory directory = spy(new LocalSiteDirectory());
    private final Player player = mock(Player.class);
    private final UUID id = UUID.randomUUID();
    private final Location landing = mock(Location.class);
    private final SiteInstance camp = new SiteInstance(UUID.randomUUID(), CAMP, CAMP_WORLD, SiteInstance.State.READY);

    @BeforeEach
    void setUp() {
        originalRealm = Core.getCurrentRealm();
        Core.setCurrentRealm(new Realm(1, new Server(1, HERE), new Season(1, "test", LocalDate.now())));
        registry = new SiteRegistry(mock(Core.class));
        registry.load(YamlConfiguration.loadConfiguration(new StringReader(CATALOGUE)));

        final World world = mock(World.class);
        bukkit = Mockito.mockStatic(Bukkit.class);
        bukkit.when(() -> Bukkit.getWorld(CAMP_WORLD)).thenReturn(world);
        when(landing.isWorldLoaded()).thenReturn(true);
        when(local.landingIn(eq(world), any(), any())).thenReturn(landing);
        when(instances.find(camp.getId())).thenReturn(Optional.of(camp));

        when(player.getUniqueId()).thenReturn(id);
        when(player.getName()).thenReturn("Arrived");
        when(player.isOnline()).thenReturn(true);
        when(placement.send(any(), any(), any())).thenReturn(CompletableFuture.completedFuture(true));
        when(transfers.transfer(any(Player.class), anyString())).thenReturn(CompletableFuture.completedFuture(true));
        when(hosts.homeFor(any(), anyString())).thenReturn(CompletableFuture.completedFuture(Optional.empty()));
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
        Core.setCurrentRealm(originalRealm);
    }

    private LoginArrivals logins(long openMillis) {
        return new LoginArrivals(mock(Core.class), registry, instances, directory, placement, local, handoff, openMillis);
    }

    private Arrivals arrivals(LoginArrivals logins) {
        return new Arrivals(mock(Core.class), registry, instances, directory, hosts, transfers, placement, residency,
                logins, new RoleGate(ServerRole.CAMP));
    }

    private AsyncPlayerPreLoginEvent preLogin() {
        final AsyncPlayerPreLoginEvent event = mock(AsyncPlayerPreLoginEvent.class);
        when(event.getUniqueId()).thenReturn(id);
        when(event.getName()).thenReturn("Arrived");
        when(event.getLoginResult()).thenReturn(AsyncPlayerPreLoginEvent.Result.ALLOWED);
        return event;
    }

    private AsyncPlayerPreLoginEvent logIn(LoginArrivals logins) {
        final AsyncPlayerPreLoginEvent event = preLogin();
        logins.onPreLogin(event);
        logins.awaitOpening(event);
        return event;
    }

    private AsyncPlayerSpawnLocationEvent spawn(LoginArrivals logins) {
        final AsyncPlayerSpawnLocationEvent event = mock(AsyncPlayerSpawnLocationEvent.class, Answers.RETURNS_DEEP_STUBS);
        when(event.getConnection().getProfile().getId()).thenReturn(id);
        logins.onSpawnLocation(event);
        return event;
    }

    private Arrival sentTo(String server, boolean seated) {
        return new Arrival(new RemoteInstance(camp.getId(), CAMP.getSiteId(), CAMP.getOwnerId(), server, CAMP_WORLD,
                true, 0), null, seated);
    }

    @Test
    @DisplayName("a camp whose lease is held here opens during login, and the player spawns at its landing point")
    void leaseHereSpawnsAtLanding() {
        when(placement.locate(eq(CAMP), any())).thenReturn(CompletableFuture.completedFuture(
                new SiteHandle(camp.getId(), CAMP, HERE, CAMP_WORLD)));
        directory.expect(id, sentTo(HERE, false)).join();
        final LoginArrivals logins = logins(1_000L);

        logIn(logins);
        final AsyncPlayerSpawnLocationEvent event = spawn(logins);

        verify(event).setSpawnLocation(landing);
        verify(handoff).keepSpawn(id);
        assertTrue(logins.wasSent(id));
    }

    @Test
    @DisplayName("a player landed at login is not moved again on join, and gives back their travel seat once")
    void landedAtLoginHappensOnce() {
        when(placement.locate(eq(CAMP), any())).thenReturn(CompletableFuture.completedFuture(
                new SiteHandle(camp.getId(), CAMP, HERE, CAMP_WORLD)));
        directory.expect(id, sentTo(HERE, true)).join();
        final LoginArrivals logins = logins(1_000L);
        final Arrivals arrivals = arrivals(logins);

        logIn(logins);
        spawn(logins);
        arrivals.onJoin(new ClientJoinEvent(mock(Client.class), player));

        verify(placement, times(1)).locate(eq(CAMP), any());
        verify(placement, never()).send(any(), any(), any());
        verify(directory, times(1)).release(camp.getId(), 1);
        verifyNoInteractions(transfers, residency);
        assertFalse(logins.take(id).isPresent(), "the login is handed over once");
    }

    @Test
    @DisplayName("an open that outlasts the bound joins as usual, and Arrivals lands the player after they join")
    void slowOpenFallsBackToJoin() {
        when(placement.locate(eq(CAMP), any()))
                .thenReturn(new CompletableFuture<>())
                .thenReturn(CompletableFuture.completedFuture(new SiteHandle(camp.getId(), CAMP, HERE, CAMP_WORLD)));
        directory.expect(id, sentTo(HERE, false)).join();
        final LoginArrivals logins = logins(50L);
        final Arrivals arrivals = arrivals(logins);

        final AsyncPlayerPreLoginEvent login = logIn(logins);
        final AsyncPlayerSpawnLocationEvent event = spawn(logins);
        arrivals.onJoin(new ClientJoinEvent(mock(Client.class), player));

        verify(login, never()).disallow(any(AsyncPlayerPreLoginEvent.Result.class), any(Component.class));
        verify(event, never()).setSpawnLocation(any());
        verify(handoff, never()).keepSpawn(any());
        verify(placement).send(player, new SiteHandle(camp.getId(), CAMP, HERE, CAMP_WORLD), null);
    }

    @Test
    @DisplayName("an arrival for another server opens nothing during login, and is redirected after join")
    void otherServerDoesNothingAtLogin() {
        directory.expect(id, sentTo(THERE, false)).join();
        final LoginArrivals logins = logins(1_000L);

        logIn(logins);
        final AsyncPlayerSpawnLocationEvent event = spawn(logins);

        verifyNoInteractions(placement, instances);
        verify(event, never()).setSpawnLocation(any());
        assertTrue(logins.take(id).orElseThrow().getArrival().isPresent(), "the join still gets the arrival");
    }

    @Test
    @DisplayName("a direct arrival opens nothing and marks the player as sent, so Residency leaves them alone")
    void directArrivalOpensNothing() {
        directory.expect(id, Arrival.direct(HERE)).join();
        final LoginArrivals logins = logins(1_000L);

        logIn(logins);
        final AsyncPlayerSpawnLocationEvent event = spawn(logins);

        verifyNoInteractions(placement, instances);
        verify(event, never()).setSpawnLocation(any());
        assertTrue(logins.wasSent(id));
    }

    @Test
    @DisplayName("a player nobody sent is not marked as sent")
    void unsentIsLeftToResidency() {
        final LoginArrivals logins = logins(1_000L);

        logIn(logins);

        assertFalse(logins.wasSent(id));
    }

    @Test
    @DisplayName("a login turned away puts the arrival back and gives up the seat it was counted in")
    void failedLoginPutsArrivalBack() {
        when(placement.locate(eq(CAMP), any())).thenReturn(CompletableFuture.completedFuture(
                new SiteHandle(camp.getId(), CAMP, HERE, CAMP_WORLD)));
        final Arrival arrival = sentTo(HERE, false);
        directory.expect(id, arrival).join();
        final LoginArrivals logins = logins(1_000L);
        final AsyncPlayerPreLoginEvent event = preLogin();

        logins.onPreLogin(event);
        when(event.getLoginResult()).thenReturn(AsyncPlayerPreLoginEvent.Result.KICK_OTHER);
        logins.awaitOpening(event);

        assertFalse(logins.wasSent(id));
        assertTrue(directory.claimArrival(id).join().isPresent(), "the next attempt still knows why they came");
        verify(instances).abandon(eq(camp), any());
        verify(directory, never()).release(any(), anyInt());
    }

    @Test
    @DisplayName("a client that disconnects while its login waits gives up its seat later, and its arrival is not put back")
    void abandonedLoginGivesUpItsSeat() {
        when(placement.locate(eq(CAMP), any())).thenReturn(CompletableFuture.completedFuture(
                new SiteHandle(camp.getId(), CAMP, HERE, CAMP_WORLD)));
        directory.expect(id, sentTo(HERE, false)).join();
        final LoginArrivals logins = logins(1_000L);
        logIn(logins);

        logins.releaseAbandoned(System.currentTimeMillis() + 60_000L);
        verify(instances, never()).abandon(any(), any());

        logins.releaseAbandoned(System.currentTimeMillis() + 180_000L);

        verify(instances).abandon(eq(camp), any());
        assertFalse(logins.wasSent(id));
        assertFalse(directory.claimArrival(id).join().isPresent());
    }
}
