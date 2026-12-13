package me.mykindos.betterpvp.core.network;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.agones.DrainRoute;
import me.mykindos.betterpvp.core.framework.agones.ServerDrainEvent;
import me.mykindos.betterpvp.core.framework.net.BusMessage;
import me.mykindos.betterpvp.core.framework.net.SiteDirectory;
import me.mykindos.betterpvp.core.playerstate.session.PlayerHandoffListener;
import me.mykindos.betterpvp.core.world.site.Placement;
import me.mykindos.betterpvp.core.world.site.SiteHandle;
import me.mykindos.betterpvp.core.world.site.SiteInstance;
import me.mykindos.betterpvp.core.world.site.SiteInstances;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import me.mykindos.betterpvp.core.world.site.UnownedSiteDrainMove;
import me.mykindos.betterpvp.network.protocol.RolloutMessages;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockito.MockedStatic;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("A server on an older version")
class RolloutDrainTest {

    private static Network network;

    @BeforeAll
    static void start() throws Exception {
        MockBukkit.mock();
        network = new Network();
    }

    @AfterAll
    static void stop() throws Exception {
        if (network != null) {
            network.close();
        }
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("hears it is outdated from placement, and its Spawn players go to Spawn on a current server")
    void spawnPlayersMoveToCurrentServer() throws Exception {
        network.offer("spawn", "spawn-a", "spawn-b");
        final FakeServer outdated = network.server("spawn-a");
        final FakeServer current = network.server("spawn-b");

        final CompletableFuture<BusMessage> told = new CompletableFuture<>();
        outdated.getBus().subscribe(RolloutMessages.OUTDATED, message -> {
            if ("spawn-a".equals(message.getOrDefault(RolloutMessages.SERVER, ""))) {
                told.complete(message);
            }
        });
        network.outdate("spawn-a");
        assertEquals("placement", told.get(10, TimeUnit.SECONDS).getOrigin());

        final SiteInstance instance = new SiteInstance(UUID.randomUUID(), SiteKey.of("spawn"), "spawn",
                SiteInstance.State.READY);
        final Set<UUID> players = ConcurrentHashMap.newKeySet();
        for (int i = 0; i < 2; i++) {
            final UUID id = UUID.randomUUID();
            outdated.arrive(id);
            instance.addOccupant(id);
            players.add(id);
        }

        final SiteInstances instances = mock(SiteInstances.class);
        when(instances.all()).thenReturn(List.of(instance));
        final SiteDirectory directory = mock(SiteDirectory.class);
        when(directory.isShared()).thenReturn(true);
        final DrainRoute fallback = mock(DrainRoute.class);
        final Set<UUID> claimed = ConcurrentHashMap.newKeySet();
        final List<String> sentTo = new ArrayList<>();
        final Placement placement = sendingTo(Map.of("spawn-b", current), claimed, sentTo);

        final Plugin plugin = MockBukkit.createMockPlugin();
        MockBukkit.getMock().getPluginManager().registerEvents(new PlayerHandoffListener(mock(Core.class), outdated.getHandoff()), plugin);
        MockBukkit.getMock().getPluginManager().registerEvents(
                new UnownedSiteDrainMove(instances, directory, outdated.getHosts(), placement, fallback), plugin);
        try (MockedStatic<Core> core = mockStatic(Core.class, RETURNS_DEEP_STUBS)) {
            core.when(() -> Core.getCurrentRealm().getServer().getName()).thenReturn("spawn-a");
            MockBukkit.getMock().getPluginManager().callEvent(new ServerDrainEvent());
            Network.await("spawn-b to claim both players", () -> claimed.equals(players));
        }
        // MockBukkit cannot answer whether the server is stopping, which the quit listener asks
        HandlerList.unregisterAll(plugin);

        assertEquals(List.of("spawn-b"), sentTo);
        assertEquals("spawn-b", current.hostOf("spawn", SiteKey.NO_OWNER, false),
                "placement still offers the outdated server");
        verify(fallback, never()).sendOn(any());
    }

    /** Sends players the way the proxy does, which starts with the next server claiming them. */
    private static Placement sendingTo(Map<String, FakeServer> servers, Set<UUID> claimed, List<String> sentTo) {
        final Placement placement = mock(Placement.class);
        when(placement.sendEach(any(), any())).thenAnswer(call -> {
            final Collection<Player> travellers = call.getArgument(0);
            final SiteHandle handle = call.getArgument(1);
            sentTo.add(handle.getServer());
            final FakeServer target = servers.get(handle.getServer());
            final List<Player> left = new CopyOnWriteArrayList<>();
            final List<CompletableFuture<Void>> moves = new ArrayList<>();
            for (Player traveller : travellers) {
                final UUID id = traveller.getUniqueId();
                moves.add(target.getHandoff().arrive(id, Duration.ofSeconds(20)).thenAccept(granted -> {
                    if (granted) {
                        claimed.add(id);
                    } else {
                        left.add(traveller);
                    }
                }));
            }
            return CompletableFuture.allOf(moves.toArray(CompletableFuture[]::new)).thenApply(unused -> List.copyOf(left));
        });
        return placement;
    }
}
