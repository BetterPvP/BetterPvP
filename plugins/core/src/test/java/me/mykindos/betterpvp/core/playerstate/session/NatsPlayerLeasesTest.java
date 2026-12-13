package me.mykindos.betterpvp.core.playerstate.session;

import me.mykindos.betterpvp.sessions.SessionCalls;
import me.mykindos.betterpvp.sessions.SessionProtocol;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Leases through the sessions service: a claim waits as long as asked plus the service's own time, and only a grant
 * gives an epoch; a release counts only once the service says released; and a request for a player held here is the
 * only one this server hears.
 */
@DisplayName("Player leases over NATS")
class NatsPlayerLeasesTest {

    private static final UUID PLAYER = UUID.randomUUID();

    private SessionCalls calls;
    private NatsPlayerLeases leases;

    @BeforeEach
    void setUp() {
        calls = mock(SessionCalls.class);
        when(calls.origin()).thenReturn("spawn-1");
        leases = new NatsPlayerLeases(calls, Duration.ofSeconds(2));
    }

    private void answers(String topic, Map<String, String> answer) {
        when(calls.ask(eq(topic), any(), any())).thenReturn(CompletableFuture.completedFuture(answer));
    }

    @Test
    @DisplayName("is always in use")
    void active() {
        assertTrue(leases.isActive());
    }

    @Test
    @DisplayName("a granted claim carries its epoch, and asks for the wait plus the service's time")
    void grantedClaim() {
        answers(SessionProtocol.CLAIM, Map.of(SessionProtocol.RESULT, SessionProtocol.GRANTED, SessionProtocol.EPOCH, "12"));

        assertEquals(OptionalLong.of(12), leases.claim(PLAYER, Duration.ofSeconds(3)).join());

        verify(calls).ask(SessionProtocol.CLAIM, Map.of(SessionProtocol.PLAYER, PLAYER.toString(),
                SessionProtocol.SERVER, "spawn-1", SessionProtocol.WAIT, "3000"), Duration.ofSeconds(5));
    }

    @Test
    @DisplayName("a claim the service holds elsewhere gives nothing")
    void heldClaim() {
        answers(SessionProtocol.CLAIM, Map.of(SessionProtocol.RESULT, SessionProtocol.HELD));

        assertEquals(OptionalLong.empty(), leases.claim(PLAYER, Duration.ZERO).join());
    }

    @Test
    @DisplayName("a release is done only when the service says released")
    void release() {
        answers(SessionProtocol.RELEASE, Map.of(SessionProtocol.RESULT, SessionProtocol.RELEASED));
        assertTrue(leases.release(PLAYER, 4).join());
        verify(calls).ask(SessionProtocol.RELEASE, Map.of(SessionProtocol.PLAYER, PLAYER.toString(),
                SessionProtocol.SERVER, "spawn-1", SessionProtocol.EPOCH, "4"), Duration.ofSeconds(2));

        answers(SessionProtocol.RELEASE, Map.of(SessionProtocol.RESULT, SessionProtocol.STALE));
        assertFalse(leases.release(PLAYER, 3).join());
    }

    @Test
    @DisplayName("a heartbeat tells the service every lease held here")
    void heartbeat() {
        final Map<UUID, Long> held = Map.of(PLAYER, 9L);

        leases.heartbeat(held);

        verify(calls).tell(SessionProtocol.HEARTBEAT, Map.of(SessionProtocol.SERVER, "spawn-1",
                SessionProtocol.LEASES, SessionProtocol.encodeLeases(held)));
    }

    @Test
    @DisplayName("only a request for a player held by this server reaches the listener")
    @SuppressWarnings("unchecked")
    void wanted() {
        final List<UUID> wanted = new ArrayList<>();
        leases.onWanted(wanted::add);
        final ArgumentCaptor<Consumer<Map<String, String>>> listener = ArgumentCaptor.forClass(Consumer.class);
        verify(calls).listen(eq(SessionProtocol.WANTED), listener.capture());

        final UUID other = UUID.randomUUID();
        listener.getValue().accept(Map.of(SessionProtocol.HOLDER, "camp-3", SessionProtocol.PLAYER, other.toString()));
        listener.getValue().accept(Map.of(SessionProtocol.HOLDER, "spawn-1", SessionProtocol.PLAYER, PLAYER.toString()));

        assertEquals(List.of(PLAYER), wanted);
    }
}
