package me.mykindos.betterpvp.core.playerstate.session;

import me.mykindos.betterpvp.core.framework.net.LabelLeases;
import me.mykindos.betterpvp.core.framework.net.NetworkLayer;
import me.mykindos.betterpvp.sessions.PlayerWhereabouts;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Every player online on the network, each shown with their server's label, or its name when it has none. */
@DisplayName("Locating players")
class PlayerLocatorTest {

    private final NetworkRoster roster = mock(NetworkRoster.class);
    private final NetworkLayer network = mock(NetworkLayer.class);
    private final LabelLeases labels = mock(LabelLeases.class);
    private final PlayerWhereabouts atSpawn = new PlayerWhereabouts(UUID.randomUUID(), "Steve", "proxy-1", "spawn-a1b2");
    private final PlayerWhereabouts atCamp = new PlayerWhereabouts(UUID.randomUUID(), "Alex", "proxy-1", "camp-c3d4");
    private final PlayerWhereabouts moving = new PlayerWhereabouts(UUID.randomUUID(), "Sam", "proxy-2", null);

    @Test
    @DisplayName("players are shown with their server's label, its name when it has no label, and no label between servers")
    void labels() throws IOException {
        when(roster.online()).thenReturn(CompletableFuture.completedFuture(List.of(atSpawn, atCamp, moving)));
        when(network.labels()).thenReturn(labels);
        when(labels.labelsByServer()).thenReturn(Map.of("spawn-a1b2", "Spawn 1"));

        final List<PlayerLocator.LocatedPlayer> located = new PlayerLocator(roster, network).locate().join();

        assertSame(atSpawn, located.get(0).getWhereabouts());
        assertEquals("Spawn 1", located.get(0).getLabel());
        assertEquals("camp-c3d4", located.get(1).getLabel());
        assertNull(located.get(2).getLabel());
    }

    @Test
    @DisplayName("when the labels can't be read, players are shown with their server names")
    void unreadableLabels() throws IOException {
        when(roster.online()).thenReturn(CompletableFuture.completedFuture(List.of(atSpawn)));
        when(network.labels()).thenReturn(labels);
        when(labels.labelsByServer()).thenThrow(new IOException("bus down"));

        final List<PlayerLocator.LocatedPlayer> located = new PlayerLocator(roster, network).locate().join();

        assertEquals("spawn-a1b2", located.getFirst().getLabel());
    }
}
