package me.mykindos.betterpvp.core.world.site;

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
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@DisplayName("What a server does with a player who has just joined it")
class ArrivalsTest {

    private static final String HERE = "camp-1";
    private static final String THERE = "camp-2";
    private static final SiteKey CAMP = SiteKey.of("camp", 42L);

    private static final String CATALOGUE = """
            hub:
              world:
                clone: "templates/hub"
              lifecycle: POOLED
            camp:
              world:
                own: "camps/"
              lifecycle: OWNED
            spawn:
              world:
                adopt: "spawn"
              lifecycle: PERMANENT
            """;

    private Realm originalRealm;
    private SiteRegistry registry;
    private final SiteInstances instances = mock(SiteInstances.class);
    private final SiteHosts hosts = mock(SiteHosts.class);
    private final PlayerTransfer transfers = mock(PlayerTransfer.class);
    private final Placement placement = mock(Placement.class);
    private final Residency residency = mock(Residency.class);
    private final Player player = mock(Player.class);
    private final SharedDirectory directory = new SharedDirectory();

    /** A directory other servers read, the way a network's is. */
    private static class SharedDirectory extends LocalSiteDirectory {
        @Override
        public boolean isShared() {
            return true;
        }
    }

    @BeforeEach
    void setUp() {
        originalRealm = Core.getCurrentRealm();
        Core.setCurrentRealm(new Realm(1, new Server(1, HERE), new Season(1, "test", LocalDate.now())));
        registry = new SiteRegistry(mock(Core.class));
        registry.load(YamlConfiguration.loadConfiguration(new StringReader(CATALOGUE)));

        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getName()).thenReturn("Arrived");
        when(player.isOnline()).thenReturn(true);
        when(placement.send(any(), any(), any())).thenReturn(CompletableFuture.completedFuture(true));
        when(transfers.transfer(any(Player.class), anyString())).thenReturn(CompletableFuture.completedFuture(true));
        when(hosts.homeFor(any(), anyString())).thenReturn(CompletableFuture.completedFuture(Optional.empty()));
    }

    @AfterEach
    void tearDown() {
        Core.setCurrentRealm(originalRealm);
    }

    private Arrivals on(ServerRole role, LocalSiteDirectory directory) {
        return new Arrivals(mock(Core.class), registry, instances, directory, hosts, transfers, placement, residency,
                mock(LoginArrivals.class), new RoleGate(role));
    }

    private void join(Arrivals arrivals) {
        arrivals.onJoin(new ClientJoinEvent(mock(Client.class), player));
    }

    private static RemoteInstance instance(SiteKey key, String server) {
        return new RemoteInstance(UUID.randomUUID(), key.getSiteId(), key.getOwnerId(), server, "", true, 0);
    }

    @Test
    @DisplayName("an arrival naming another server goes where Placement says, rather than opening a copy here")
    void arrivalForAnotherServerRedirects() {
        final SiteHandle leaseHolder = new SiteHandle(SiteHandle.PENDING, CAMP, THERE, "");
        when(placement.locate(eq(CAMP), any())).thenReturn(CompletableFuture.completedFuture(leaseHolder));
        directory.expect(player.getUniqueId(), new Arrival(instance(CAMP, THERE), null, false)).join();

        join(on(ServerRole.CAMP, directory));

        verify(placement).send(player, leaseHolder, null);
        verify(instances, never()).locate(any(), any());
    }

    @Test
    @DisplayName("a camp sent here still follows its lease, so a stale arrival never opens a duplicate")
    void campArrivalHereFollowsTheLease() {
        final SiteHandle leaseHolder = new SiteHandle(SiteHandle.PENDING, CAMP, THERE, "");
        when(placement.locate(eq(CAMP), any())).thenReturn(CompletableFuture.completedFuture(leaseHolder));
        directory.expect(player.getUniqueId(), new Arrival(instance(CAMP, HERE), null, false)).join();

        join(on(ServerRole.CAMP, directory));

        verify(placement).send(player, leaseHolder, null);
        verify(instances, never()).locate(any(), any());
    }

    @Test
    @DisplayName("a player who cannot be landed is sent home through Placement")
    void failedLandingGoesHome() {
        when(placement.locate(eq(CAMP), any())).thenReturn(CompletableFuture.failedFuture(new IllegalStateException("down")));
        when(hosts.homeFor(player.getUniqueId(), HERE)).thenReturn(CompletableFuture.completedFuture(Optional.of("spawn-1")));
        directory.expect(player.getUniqueId(), new Arrival(instance(CAMP, HERE), null, false)).join();

        join(on(ServerRole.CAMP, directory));

        verify(transfers).transfer(player, "spawn-1");
    }

    @Test
    @DisplayName("a home on this server that cannot be landed in sends the player to spawn, not home a second time")
    void failedHomeHereGoesToSpawn() {
        final SiteHandle spawn = new SiteHandle(UUID.randomUUID(), SiteKey.of("spawn"), "spawn-1", "spawn");
        when(placement.locate(eq(SiteKey.of("spawn")), any())).thenReturn(CompletableFuture.completedFuture(spawn));
        when(hosts.homeFor(player.getUniqueId(), HERE)).thenAnswer(call -> {
            directory.expect(player.getUniqueId(), new Arrival(instance(CAMP, HERE), null, false)).join();
            return CompletableFuture.completedFuture(Optional.of(HERE));
        });
        when(placement.locate(eq(CAMP), any())).thenReturn(CompletableFuture.failedFuture(new IllegalStateException("down")));

        join(on(ServerRole.CAMP, directory));

        verify(placement).locate(eq(CAMP), any());
        verify(hosts).homeFor(player.getUniqueId(), HERE);
        verify(placement).send(player, spawn, null);
        verify(transfers, never()).transfer(any(Player.class), anyString());
    }

    @Test
    @DisplayName("a player whose spawn cannot be reached either stays on this server where they are")
    void unreachableSpawnLeavesThePlayerHere() {
        when(placement.locate(any(), any())).thenReturn(CompletableFuture.failedFuture(new IllegalStateException("down")));
        directory.expect(player.getUniqueId(), new Arrival(instance(CAMP, HERE), null, false)).join();

        join(on(ServerRole.CAMP, directory));

        verify(placement).locate(eq(SiteKey.of("spawn")), any());
        verify(placement, never()).send(any(), any(), any());
        verify(transfers, never()).transfer(any(Player.class), anyString());
        verify(player, never()).kick(any());
        verify(player, never()).teleportAsync(any());
    }

    @Test
    @DisplayName("a direct arrival opens nothing, routes nowhere and leaves Residency alone")
    void directArrivalDoesNothing() {
        directory.expect(player.getUniqueId(), Arrival.direct(HERE)).join();

        join(on(ServerRole.CAMP, directory));

        verifyNoInteractions(placement, instances, hosts, transfers, residency);
    }

    @Test
    @DisplayName("on a camp server of a network, a player nobody sent is sent home instead of left in the default world")
    void unsentCampJoinGoesHome() {
        when(hosts.homeFor(player.getUniqueId(), HERE)).thenReturn(CompletableFuture.completedFuture(Optional.of("spawn-1")));

        join(on(ServerRole.CAMP, directory));

        verify(transfers).transfer(player, "spawn-1");
        verify(residency, never()).rejoin(any());
    }

    @Test
    @DisplayName("when Placement knows no home, a player nobody sent is left to Residency")
    void noHomeFallsBackToResidency() {
        join(on(ServerRole.CAMP, directory));

        verify(residency).rejoin(player);
    }

    @Test
    @DisplayName("on a single server, a player nobody sent is left to Residency as before")
    void singleServerUsesResidency() {
        join(on(ServerRole.ALL, new LocalSiteDirectory()));

        verify(residency).rejoin(player);
        verifyNoInteractions(hosts, transfers);
    }

    @Test
    @DisplayName("a player nobody sent to a spawn server is left to Residency")
    void otherRolesUseResidency() {
        join(on(ServerRole.SPAWN, directory));

        verify(residency).rejoin(player);
        verifyNoInteractions(hosts);
    }

    @Test
    @DisplayName("an unowned site sent here opens here, and an arrival that held no seat leaves other parties' seats")
    void unownedArrivalHereOpensLocally() {
        final SiteInstance here = new SiteInstance(UUID.randomUUID(), SiteKey.of("hub"), "sites/hub/local",
                SiteInstance.State.READY);
        when(instances.locate(any(), any())).thenReturn(CompletableFuture.completedFuture(here));
        assertTrue(directory.reserve(here.getId(), 2, 2).join());
        final RemoteInstance sentFor = new RemoteInstance(here.getId(), "hub", SiteKey.NO_OWNER, HERE,
                here.getWorldName(), true, 0);
        directory.expect(player.getUniqueId(), new Arrival(sentFor, null, false)).join();

        join(on(ServerRole.SPAWN, directory));

        verify(placement).send(player, new SiteHandle(here.getId(), SiteKey.of("hub"), HERE, here.getWorldName()), null);
        verify(placement, never()).locate(any(), any());
        assertFalse(directory.reserve(here.getId(), 1, 2).join(), "the other party's seats were given away");
    }
}
