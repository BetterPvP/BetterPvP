package me.mykindos.betterpvp.core.playerstate.session;

import me.mykindos.betterpvp.core.playerstate.PlayerState;
import me.mykindos.betterpvp.core.playerstate.PlayerStateCapture;
import me.mykindos.betterpvp.core.playerstate.PlayerStateStore;
import me.mykindos.betterpvp.sessions.SessionProtocol;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A player's life on one server: claimed and loaded before they join, saved with a rising version while they play,
 * then flushed, saved and released when they leave or are handed to another server.
 */
@DisplayName("Handing a player between servers")
class PlayerHandoffLifecycleTest {

    private static final long EPOCH = 3;
    private static final long FENCE = SessionProtocol.firstVersion(EPOCH);
    private static final Duration WAIT = Duration.ofSeconds(1);

    private final PlayerLeases leases = mock(PlayerLeases.class);
    private final PlayerStateStore store = mock(PlayerStateStore.class);
    private final PlayerStateCapture capture = mock(PlayerStateCapture.class);
    private final PlayerDataFlush flush = mock(PlayerDataFlush.class);
    private final AtomicLong now = new AtomicLong(1_000_000);
    private final PlayerHandoff handoff = new PlayerHandoff(leases, store, capture, flush, now::get);
    private final UUID id = UUID.randomUUID();
    private final Player player = mock(Player.class);

    @BeforeEach
    void setUp() {
        when(player.getUniqueId()).thenReturn(id);
        when(player.getName()).thenReturn("Steve");
        when(leases.claim(any(), any())).thenReturn(CompletableFuture.completedFuture(OptionalLong.of(EPOCH)));
        when(leases.release(any(), anyLong())).thenReturn(CompletableFuture.completedFuture(true));
        when(store.fence(any(), anyLong())).thenReturn(CompletableFuture.completedFuture(null));
        when(store.load(any())).thenReturn(CompletableFuture.completedFuture(Optional.empty()));
        when(store.save(any())).thenReturn(CompletableFuture.completedFuture(true));
        when(flush.arrived(any(), anyLong())).thenReturn(CompletableFuture.completedFuture(null));
        when(flush.flush(any())).thenReturn(CompletableFuture.completedFuture(null));
        when(capture.capture(any(), anyLong())).thenAnswer(invocation -> state(invocation.getArgument(1)));
    }

    @Test
    @DisplayName("arriving claims the player, fences older saves, reads their data, and loads their state for the join")
    void arrives() {
        final PlayerState saved = state(FENCE - 5);
        when(store.load(id)).thenReturn(CompletableFuture.completedFuture(Optional.of(saved)));

        assertTrue(handoff.arrive(id, WAIT).join());

        final InOrder order = inOrder(leases, store, flush);
        order.verify(leases).claim(id, WAIT);
        order.verify(store).fence(id, FENCE);
        order.verify(flush).arrived(id, EPOCH);
        order.verify(store).load(id);
        assertEquals(Set.of(id), handoff.owned());

        handoff.join(player);
        handoff.join(player);
        verify(capture, times(1)).apply(player, saved);
    }

    @Test
    @DisplayName("a player another server holds isn't arrived, and nothing is loaded")
    void heldElsewhere() {
        when(leases.claim(any(), any())).thenReturn(CompletableFuture.completedFuture(OptionalLong.empty()));

        assertFalse(handoff.arrive(id, WAIT).join());

        verify(store, never()).load(any());
        assertTrue(handoff.owned().isEmpty());
    }

    @Test
    @DisplayName("each save while playing goes one version past the last, and a player not owned here isn't saved")
    void saves() {
        assertFalse(handoff.save(player).join());

        handoff.arrive(id, WAIT).join();
        handoff.save(player).join();
        handoff.save(player).join();

        final ArgumentCaptor<PlayerState> saved = ArgumentCaptor.forClass(PlayerState.class);
        verify(store, times(2)).save(saved.capture());
        assertEquals(List.of(FENCE + 1, FENCE + 2), saved.getAllValues().stream().map(PlayerState::getVersion).toList());
    }

    @Test
    @DisplayName("arriving reads the player's data and loads their state at the same time, once the fence is up")
    void readsAndLoadsTogether() {
        final CompletableFuture<Void> reading = new CompletableFuture<>();
        when(flush.arrived(id, EPOCH)).thenReturn(reading);

        final CompletableFuture<Boolean> arriving = handoff.arrive(id, WAIT);

        verify(store).load(id);
        assertFalse(arriving.isDone());
        reading.complete(null);
        assertTrue(arriving.join());
    }

    @Test
    @DisplayName("leaving writes what's unsaved, saves the player and releases them, in that order")
    void leaves() {
        handoff.arrive(id, WAIT).join();

        handoff.quit(player).join();

        final InOrder order = inOrder(flush, store, leases);
        order.verify(flush).flush(id);
        order.verify(store).save(any());
        order.verify(leases).release(id, EPOCH);
        verify(flush).released(id, EPOCH);
        assertTrue(handoff.owned().isEmpty());
    }

    @Test
    @DisplayName("a stale save on the way out still releases the player")
    void staleSaveStillReleases() {
        when(store.save(any())).thenReturn(CompletableFuture.completedFuture(false));
        handoff.arrive(id, WAIT).join();

        handoff.quit(player).join();

        verify(leases).release(id, EPOCH);
    }

    @Test
    @DisplayName("a failed write or save on the way out is tried again before the player is released")
    void retriesOnTheWayOut() throws Exception {
        when(flush.flush(id))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("db down")))
                .thenReturn(CompletableFuture.completedFuture(null));
        when(store.save(any()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("db down")))
                .thenReturn(CompletableFuture.completedFuture(true));
        handoff.arrive(id, WAIT).join();

        handoff.quit(player).get(10, TimeUnit.SECONDS);

        verify(flush, times(2)).flush(id);
        final ArgumentCaptor<PlayerState> saved = ArgumentCaptor.forClass(PlayerState.class);
        verify(store, times(2)).save(saved.capture());
        assertEquals(saved.getAllValues().get(0).getVersion(), saved.getAllValues().get(1).getVersion(),
                "the retry saves the same version, so a save that landed isn't written twice");
        verify(leases).release(id, EPOCH);
    }

    @Test
    @DisplayName("a player handed over isn't saved again when their old connection quits")
    void handedOver() {
        handoff.handOver(player).join();
        verify(store, never()).save(any());

        handoff.arrive(id, WAIT).join();
        handoff.handOver(player).join();
        handoff.quit(player).join();

        verify(store, times(1)).save(any());
        verify(leases, times(1)).release(id, EPOCH);
    }

    @Test
    @DisplayName("a player whose move failed is owned again, unless another server kept them")
    void reclaims() {
        assertFalse(handoff.reclaim(player, WAIT).join());

        handoff.arrive(id, WAIT).join();
        assertTrue(handoff.reclaim(player, WAIT).join());

        handoff.handOver(player).join();
        when(leases.claim(any(), any())).thenReturn(CompletableFuture.completedFuture(OptionalLong.of(EPOCH + 1)));
        assertTrue(handoff.reclaim(player, WAIT).join());
        verify(store).fence(id, SessionProtocol.firstVersion(EPOCH + 1));
        assertEquals(Set.of(id), handoff.owned());

        handoff.handOver(player).join();
        when(leases.claim(any(), any())).thenReturn(CompletableFuture.completedFuture(OptionalLong.empty()));
        assertFalse(handoff.reclaim(player, WAIT).join());
    }

    @Test
    @DisplayName("claims nobody joined within the grace are released unsaved, others are kept")
    void abandoned() {
        final UUID late = UUID.randomUUID();
        final UUID playing = UUID.randomUUID();
        handoff.arrive(id, WAIT).join();
        handoff.arrive(playing, WAIT).join();
        now.addAndGet(Duration.ofMinutes(3).toMillis());
        handoff.arrive(late, WAIT).join();

        handoff.releaseAbandoned(Set.of(playing));

        verify(leases).release(id, EPOCH);
        verify(flush).released(id, EPOCH);
        verify(leases, never()).release(late, EPOCH);
        verify(leases, never()).release(playing, EPOCH);
        verify(store, never()).save(any());
        assertEquals(Set.of(late, playing), handoff.owned());
    }

    @Test
    @DisplayName("a claimed player who hasn't joined is let go at once when another server wants them")
    void unjoined() {
        assertFalse(handoff.releaseUnjoined(id));

        handoff.arrive(id, WAIT).join();
        assertTrue(handoff.releaseUnjoined(id));

        verify(leases).release(id, EPOCH);
        verify(flush).released(id, EPOCH);
        assertTrue(handoff.owned().isEmpty());
    }

    @Test
    @DisplayName("the heartbeat renews every lease held here, and wanted players and activity come from the leases")
    void leases() {
        handoff.arrive(id, WAIT).join();
        handoff.heartbeat();
        verify(leases).heartbeat(Map.of(id, EPOCH));

        @SuppressWarnings("unchecked")
        final Consumer<UUID> listener = mock(Consumer.class);
        handoff.onWanted(listener);
        verify(leases).onWanted(listener);

        when(leases.isActive()).thenReturn(true);
        assertTrue(handoff.isActive());
    }

    private PlayerState state(long version) {
        return PlayerState.builder()
                .playerId(id)
                .version(version)
                .inventory(Map.of())
                .enderChest(Map.of())
                .effects(List.of())
                .gameMode(GameMode.SURVIVAL)
                .build();
    }
}
