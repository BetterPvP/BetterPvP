package me.mykindos.betterpvp.core.framework.metrics;

import com.sun.management.HotSpotDiagnosticMXBean;
import net.kyori.adventure.text.Component;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.ServerLoadEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.lang.management.ManagementFactory;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

@DisplayName("The free heap Java keeps")
class EmptyServerHeapTest {

    private static final List<Integer> EMPTY = List.of(10, 25);

    private final HotSpotDiagnosticMXBean java = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
    private final List<Integer> usual = kept();
    private final EmptyServerHeap heap = new EmptyServerHeap();
    private ServerMock server;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        java.setVMOption("MaxHeapFreeRatio", usual.get(1).toString());
        java.setVMOption("MinHeapFreeRatio", usual.get(0).toString());
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("is small while the server is empty and back to usual from the first player until the last one leaves")
    void followsWhetherAnyoneIsOnline() {
        assertNotEquals(EMPTY, usual);
        heap.onServerLoad(new ServerLoadEvent(ServerLoadEvent.LoadType.STARTUP));
        assertEquals(EMPTY, kept());

        final PlayerMock first = join("First");
        assertEquals(usual, kept());
        final PlayerMock second = join("Second");

        quit(first);
        assertEquals(usual, kept(), "somebody is still on");
        quit(second);
        assertEquals(EMPTY, kept());
    }

    @Test
    @DisplayName("stays as usual when plugins reload with players on")
    void aReloadWithPlayersOnKeepsIt() {
        server.addPlayer();
        heap.onServerLoad(new ServerLoadEvent(ServerLoadEvent.LoadType.RELOAD));
        assertEquals(usual, kept());
    }

    private PlayerMock join(String name) {
        final PlayerMock player = server.addPlayer(name);
        heap.onJoin(new PlayerJoinEvent(player, Component.empty()));
        return player;
    }

    /** The event comes while the player still counts as online, as on a real server. */
    private void quit(PlayerMock player) {
        heap.onQuit(new PlayerQuitEvent(player, Component.empty(), PlayerQuitEvent.QuitReason.DISCONNECTED));
        player.disconnect();
    }

    private List<Integer> kept() {
        return List.of(Integer.parseInt(java.getVMOption("MinHeapFreeRatio").getValue()),
                Integer.parseInt(java.getVMOption("MaxHeapFreeRatio").getValue()));
    }
}
