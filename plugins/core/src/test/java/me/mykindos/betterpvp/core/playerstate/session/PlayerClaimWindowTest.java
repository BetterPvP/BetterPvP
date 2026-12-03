package me.mykindos.betterpvp.core.playerstate.session;

import me.mykindos.betterpvp.core.playerstate.PlayerState;
import me.mykindos.betterpvp.core.playerstate.PlayerStateCapture;
import me.mykindos.betterpvp.core.playerstate.PlayerStateStore;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A player claimed at pre-login keeps their claim while their client connects, and gives it up once they go elsewhere. */
class PlayerClaimWindowTest {

    private final UUID id = UUID.randomUUID();
    private final AtomicLong now = new AtomicLong(1_000_000);
    private final PlayerLeases leases = mock(PlayerLeases.class);
    private final PlayerStateStore store = mock(PlayerStateStore.class);
    private final PlayerStateCapture capture = mock(PlayerStateCapture.class);
    private final PlayerState state = mock(PlayerState.class);
    private PlayerHandoff handoff;

    @BeforeEach
    void setUp() {
        when(leases.claim(any(), any())).thenReturn(CompletableFuture.completedFuture(OptionalLong.of(3)));
        when(leases.release(any(), anyLong())).thenReturn(CompletableFuture.completedFuture(true));
        when(store.fence(any(), anyLong())).thenReturn(CompletableFuture.completedFuture(null));
        when(store.load(id)).thenReturn(CompletableFuture.completedFuture(Optional.of(state)));
        handoff = new PlayerHandoff(leases, store, capture, player -> CompletableFuture.completedFuture(null), now::get);
        assertTrue(handoff.arrive(id, Duration.ofSeconds(1)).join());
    }

    @Test
    void aPlayerStillDownloadingThePackAfterHalfAMinuteKeepsTheirClaimAndState() {
        now.addAndGet(31_000);
        handoff.releaseAbandoned(Set.of());

        final Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(id);
        handoff.join(player);

        verify(capture).apply(player, state);
        verify(leases, never()).release(any(), anyLong());
        assertEquals(Set.of(id), handoff.owned());
    }

    @Test
    void aClaimNobodyJoinsIsReleasedInTheEnd() {
        now.addAndGet(Duration.ofMinutes(2).toMillis() + 1);
        handoff.releaseAbandoned(Set.of());

        verify(leases).release(id, 3);
        assertEquals(Set.of(), handoff.owned());
    }

    @Test
    void anotherServerWantingAPlayerWhoHasNotJoinedGetsThemAtOnce() {
        assertTrue(handoff.releaseUnjoined(id));

        verify(leases).release(id, 3);
        assertEquals(Set.of(), handoff.owned());
    }
}
