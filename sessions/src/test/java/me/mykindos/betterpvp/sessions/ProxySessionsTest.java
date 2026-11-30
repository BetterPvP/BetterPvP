package me.mykindos.betterpvp.sessions;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A proxy lets an account in only when the service accepts it, and tells the service everything it has. */
class ProxySessionsTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(1);

    private final SessionCalls calls = mock(SessionCalls.class);
    private final ProxySessions sessions = new ProxySessions(calls);
    private final UUID player = UUID.randomUUID();

    ProxySessionsTest() {
        when(calls.origin()).thenReturn("proxy-1");
    }

    @Test
    void anAcceptedLoginLetsThePlayerIn() {
        answer(SessionProtocol.LOGIN, Map.of(SessionProtocol.RESULT, SessionProtocol.ACCEPTED));

        assertTrue(sessions.login(player, "Steve", TIMEOUT).join());
        verify(calls).ask(SessionProtocol.LOGIN, Map.of(SessionProtocol.PLAYER, player.toString(),
                SessionProtocol.NAME, "Steve", SessionProtocol.PROXY, "proxy-1"), TIMEOUT);
    }

    @Test
    void aRefusedLoginKeepsThePlayerOut() {
        answer(SessionProtocol.LOGIN, Map.of(SessionProtocol.RESULT, SessionProtocol.REFUSED));

        assertFalse(sessions.login(player, "Steve", TIMEOUT).join());
    }

    @Test
    void anAnswerWithoutAResultKeepsThePlayerOut() {
        answer(SessionProtocol.LOGIN, Map.of());

        assertFalse(sessions.login(player, "Steve", TIMEOUT).join());
    }

    @Test
    void aLogoutNamesThePlayerAndThisProxy() {
        answer(SessionProtocol.LOGOUT, Map.of(SessionProtocol.RESULT, SessionProtocol.RELEASED));

        sessions.logout(player, TIMEOUT).join();

        verify(calls).ask(SessionProtocol.LOGOUT, Map.of(SessionProtocol.PLAYER, player.toString(),
                SessionProtocol.PROXY, "proxy-1"), TIMEOUT);
    }

    @Test
    void aConnectionTellsTheServerThePlayerIsOn() {
        sessions.connected(player, "camp-2");

        verify(calls).tell(SessionProtocol.CONNECTED, Map.of(SessionProtocol.PLAYER, player.toString(),
                SessionProtocol.PROXY, "proxy-1", SessionProtocol.SERVER, "camp-2"));
    }

    @Test
    void aHeartbeatListsEveryAccountWithItsServerOrNone() {
        final UUID moving = UUID.randomUUID();
        final Map<UUID, String> names = new LinkedHashMap<>();
        names.put(player, "Steve");
        names.put(moving, "Alex");

        sessions.heartbeat(names, Map.of(player, "spawn-1"));

        @SuppressWarnings("unchecked") final ArgumentCaptor<Map<String, String>> told = ArgumentCaptor.forClass(Map.class);
        verify(calls).tell(eq(SessionProtocol.PROXY_HEARTBEAT), told.capture());
        assertEquals("proxy-1", told.getValue().get(SessionProtocol.PROXY));
        assertEquals(List.of(new PlayerWhereabouts(player, "Steve", "proxy-1", "spawn-1"),
                        new PlayerWhereabouts(moving, "Alex", "proxy-1", null)),
                PlayerWhereabouts.decode(told.getValue().get(SessionProtocol.PLAYERS)));
    }

    @Test
    void aHeartbeatWithNobodyListsNobody() {
        sessions.heartbeat(Map.of(), Map.of());

        verify(calls).tell(SessionProtocol.PROXY_HEARTBEAT, Map.of(SessionProtocol.PROXY, "proxy-1",
                SessionProtocol.PLAYERS, ""));
    }

    private void answer(String topic, Map<String, String> payload) {
        when(calls.ask(eq(topic), anyMap(), any(Duration.class))).thenReturn(CompletableFuture.completedFuture(payload));
    }

}
