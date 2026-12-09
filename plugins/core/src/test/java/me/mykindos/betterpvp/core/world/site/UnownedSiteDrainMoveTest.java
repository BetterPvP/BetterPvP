package me.mykindos.betterpvp.core.world.site;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.agones.DrainRoute;
import me.mykindos.betterpvp.core.framework.agones.ServerDrainEvent;
import me.mykindos.betterpvp.core.framework.net.SiteDirectory;
import me.mykindos.betterpvp.core.framework.net.SiteHosts;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * When this server drains, the players in each unowned site such as Spawn are moved to the same site on another
 * server, and anybody who can't be placed there goes by the drain route.
 */
@DisplayName("Moving players out of unowned sites on drain")
class UnownedSiteDrainMoveTest {

    private final SiteInstances instances = mock(SiteInstances.class);
    private final SiteDirectory directory = mock(SiteDirectory.class);
    private final SiteHosts hosts = mock(SiteHosts.class);
    private final Placement placement = mock(Placement.class);
    private final DrainRoute route = mock(DrainRoute.class);
    private final UnownedSiteDrainMove move = new UnownedSiteDrainMove(instances, directory, hosts, placement, route);
    private ServerMock server;
    private Realm originalRealm;
    private PlayerMock first;
    private PlayerMock second;
    private SiteInstance spawn;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        originalRealm = Core.getCurrentRealm();
        Core.setCurrentRealm(new Realm(4, new Server(4, "spawn-1"), new Season(4, "test", LocalDate.now())));
        first = server.addPlayer();
        second = server.addPlayer();
        spawn = new SiteInstance(UUID.randomUUID(), SiteKey.of("spawn"), "sites/spawn_1", SiteInstance.State.READY);
        spawn.addOccupant(first.getUniqueId());
        spawn.addOccupant(second.getUniqueId());
        spawn.addOccupant(UUID.randomUUID());
        when(instances.all()).thenReturn(List.of(spawn));
        when(directory.isShared()).thenReturn(true);
        when(hosts.hostFor(anyString(), anyLong(), anyBoolean(), anyString()))
                .thenReturn(CompletableFuture.completedFuture(Optional.of("spawn-2")));
        when(placement.sendEach(any(), any())).thenReturn(CompletableFuture.completedFuture(List.of()));
        when(route.sendOn(any())).thenReturn(CompletableFuture.completedFuture(null));
    }

    @AfterEach
    void tearDown() {
        Core.setCurrentRealm(originalRealm);
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("the online players in Spawn are claimed and sent to Spawn on the server chosen for it")
    void movesToAnotherServer() {
        final ServerDrainEvent drain = new ServerDrainEvent();

        move.onDrain(drain);

        assertTrue(drain.isClaimed(first));
        assertTrue(drain.isClaimed(second));
        final ArgumentCaptor<SiteHandle> handle = ArgumentCaptor.forClass(SiteHandle.class);
        verify(placement).sendEach(eqPlayers(first, second), handle.capture());
        assertEquals("spawn-2", handle.getValue().getServer());
        assertEquals(SiteKey.of("spawn"), handle.getValue().getKey());
        assertEquals(SiteHandle.PENDING, handle.getValue().getInstanceId());
        verify(hosts).hostFor("spawn", SiteKey.NO_OWNER, false, "spawn-1");
        verify(route, never()).sendOn(any());
    }

    @Test
    @DisplayName("with no other server for the site, or only this one, they go by the drain route")
    void noOtherHost() {
        when(hosts.hostFor(anyString(), anyLong(), anyBoolean(), anyString()))
                .thenReturn(CompletableFuture.completedFuture(Optional.empty()));
        move.move(spawn.getKey(), List.of(first)).join();

        when(hosts.hostFor(anyString(), anyLong(), anyBoolean(), anyString()))
                .thenReturn(CompletableFuture.completedFuture(Optional.of("spawn-1")));
        assertFalse(move.move(spawn.getKey(), List.of(second)).join());

        verify(placement, never()).sendEach(any(), any());
        verify(route).sendOn(List.of(first));
        verify(route).sendOn(List.of(second));
    }

    @Test
    @DisplayName("a placement that fails or refuses sends them by the drain route instead")
    void failedPlacement() {
        when(placement.sendEach(any(), any())).thenReturn(CompletableFuture.failedFuture(new IllegalStateException("down")));
        assertFalse(move.move(spawn.getKey(), List.of(first)).join());

        when(placement.sendEach(any(), any())).thenReturn(CompletableFuture.completedFuture(List.of(second)));
        assertFalse(move.move(spawn.getKey(), List.of(second)).join());

        verify(route).sendOn(List.of(first));
        verify(route).sendOn(List.of(second));
    }

    @Test
    @DisplayName("when only some could be sent, only those left behind go by the drain route")
    void partlySent() {
        when(placement.sendEach(any(), any())).thenReturn(CompletableFuture.completedFuture(List.of(second)));

        assertFalse(move.move(spawn.getKey(), List.of(first, second)).join());

        verify(route).sendOn(List.of(second));
        verify(route, never()).sendOn(List.of(first, second));
    }

    @Test
    @DisplayName("players already claimed, and owned sites such as camps, are left to others")
    void leavesOthersAlone() {
        final SiteInstance camp = new SiteInstance(UUID.randomUUID(), SiteKey.of("camp", 9L), "sites/camp_9",
                SiteInstance.State.READY);
        final PlayerMock camper = server.addPlayer();
        camp.addOccupant(camper.getUniqueId());
        when(instances.all()).thenReturn(List.of(camp, spawn));
        final ServerDrainEvent drain = new ServerDrainEvent();
        drain.claim(first);

        move.onDrain(drain);

        assertFalse(drain.isClaimed(camper));
        verify(placement).sendEach(eqPlayers(second), any());
    }

    @Test
    @DisplayName("without a shared directory there's no other server, so nobody is moved")
    void notShared() {
        when(directory.isShared()).thenReturn(false);
        final ServerDrainEvent drain = new ServerDrainEvent();

        move.onDrain(drain);

        assertFalse(drain.isClaimed(first));
        verify(hosts, never()).hostFor(anyString(), anyLong(), anyBoolean(), anyString());
    }

    @Test
    @DisplayName("a site with nobody online in it moves nobody")
    void empty() {
        first.disconnect();
        second.disconnect();

        move.onDrain(new ServerDrainEvent());

        verify(hosts, never()).hostFor(anyString(), anyLong(), anyBoolean(), anyString());
    }

    private static Collection<Player> eqPlayers(Player... players) {
        return argThat(sent -> sent.size() == players.length
                && sent.containsAll(List.of(players)));
    }
}
