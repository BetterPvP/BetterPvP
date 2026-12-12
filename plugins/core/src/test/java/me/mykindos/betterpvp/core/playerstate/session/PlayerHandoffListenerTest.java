package me.mykindos.betterpvp.core.playerstate.session;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.agones.ServerDrainEvent;
import net.kyori.adventure.text.Component;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;

import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The server side of a handoff: claim on pre-login and refuse a player another server holds, load on join, save on
 * quit and drain, renew claims, autosave, and give a player up when another server wants them.
 */
@DisplayName("The handoff listener")
class PlayerHandoffListenerTest {

    private final PlayerHandoff handoff = mock(PlayerHandoff.class);
    private ServerMock server;
    private PlayerMock player;
    private PlayerHandoffListener listener;
    private Consumer<UUID> wanted;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
        when(handoff.isActive()).thenReturn(true);
        when(handoff.quit(any())).thenReturn(CompletableFuture.completedFuture(null));
        when(handoff.leave(any())).thenReturn(CompletableFuture.completedFuture(null));
        when(handoff.handOver(any())).thenReturn(CompletableFuture.completedFuture(null));
        // A Core that isn't enabled runs its tasks straight away
        listener = new PlayerHandoffListener(mock(Core.class), handoff);
        final ArgumentCaptor<Consumer<UUID>> listening = ArgumentCaptor.forClass(Consumer.class);
        verify(handoff).onWanted(listening.capture());
        wanted = listening.getValue();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a player this server claims is let in, and one held elsewhere, or whose claim fails, is turned away")
    void preLogin() {
        when(handoff.arrive(eq(player.getUniqueId()), any())).thenReturn(CompletableFuture.completedFuture(true));
        final AsyncPlayerPreLoginEvent claimed = login(player.getUniqueId());
        listener.onPreLogin(claimed);
        verify(claimed, never()).disallow(any(AsyncPlayerPreLoginEvent.Result.class), any(Component.class));

        final UUID held = UUID.randomUUID();
        when(handoff.arrive(eq(held), any())).thenReturn(CompletableFuture.completedFuture(false));
        final AsyncPlayerPreLoginEvent refused = login(held);
        listener.onPreLogin(refused);
        verify(refused).disallow(eq(AsyncPlayerPreLoginEvent.Result.KICK_OTHER), any(Component.class));

        final UUID broken = UUID.randomUUID();
        when(handoff.arrive(eq(broken), any())).thenReturn(CompletableFuture.failedFuture(new IllegalStateException("down")));
        final AsyncPlayerPreLoginEvent failed = login(broken);
        listener.onPreLogin(failed);
        verify(failed).disallow(eq(AsyncPlayerPreLoginEvent.Result.KICK_OTHER), any(Component.class));
    }

    @Test
    @DisplayName("a login already refused, or a server without sessions, claims nothing")
    void preLoginSkipped() {
        final AsyncPlayerPreLoginEvent banned = login(player.getUniqueId());
        when(banned.getLoginResult()).thenReturn(AsyncPlayerPreLoginEvent.Result.KICK_BANNED);
        listener.onPreLogin(banned);

        when(handoff.isActive()).thenReturn(false);
        listener.onPreLogin(login(player.getUniqueId()));
        listener.onJoin(new PlayerJoinEvent(player, (Component) null));
        listener.onQuit(quit());
        listener.onDrain(new ServerDrainEvent());
        listener.heartbeat();
        listener.autosave();

        verify(handoff, never()).arrive(any(), any());
        verify(handoff, never()).join(any());
        verify(handoff, never()).quit(any());
        verify(handoff, never()).heartbeat();
        verify(handoff, never()).owned();
    }

    @Test
    @DisplayName("joining loads the player's state, quitting saves and releases them")
    void joinAndQuit() {
        when(handoff.owned()).thenReturn(Set.of(player.getUniqueId()));
        listener.onJoin(new PlayerJoinEvent(player, (Component) null));
        assertTrue(player.isOnline());
        listener.onQuit(quit());

        verify(handoff).join(player);
        verify(handoff).quit(player);
    }

    @Test
    @DisplayName("a player whose claim was given up while they were still connecting is sent back, not let play unsaved")
    void joinWithoutClaim() {
        when(handoff.owned()).thenReturn(Set.of());

        listener.onJoin(new PlayerJoinEvent(player, (Component) null));

        assertFalse(player.isOnline());
        verify(handoff, never()).join(player);
    }

    @Test
    @DisplayName("a draining server releases everyone before they're moved")
    void drain() {
        final PlayerMock other = server.addPlayer();

        listener.onDrain(new ServerDrainEvent());

        verify(handoff).leave(player);
        verify(handoff).leave(other);
    }

    @Test
    @DisplayName("the heartbeat renews claims and releases claims for players who never joined")
    void heartbeat() {
        listener.heartbeat();

        verify(handoff).heartbeat();
        verify(handoff).releaseAbandoned(Set.of(player.getUniqueId()));
    }

    @Test
    @DisplayName("autosave saves every player owned here, and kicks one whose save was fenced off by a newer claim")
    void autosave() {
        final UUID gone = UUID.randomUUID();
        when(handoff.owned()).thenReturn(Set.of(player.getUniqueId(), gone));
        when(handoff.save(player)).thenReturn(CompletableFuture.completedFuture(true));

        listener.autosave();
        verify(handoff).save(player);
        assertTrue(player.isOnline());

        when(handoff.save(player)).thenReturn(CompletableFuture.completedFuture(false));
        listener.autosave();
        assertFalse(player.isOnline());
    }

    @Test
    @DisplayName("a player wanted elsewhere is handed over, and kicked if they're still here but no longer owned")
    void wantedOnline() {
        when(handoff.reclaim(eq(player), any(Duration.class))).thenReturn(CompletableFuture.completedFuture(false));

        wanted.accept(player.getUniqueId());

        verify(handoff).handOver(player);
        verify(handoff).reclaim(eq(player), any(Duration.class));
        assertFalse(player.isOnline());
    }

    @Test
    @DisplayName("a player wanted elsewhere who's taken back stays, and one still connecting is let go at once")
    void wantedKeptOrUnjoined() {
        when(handoff.reclaim(eq(player), any(Duration.class))).thenReturn(CompletableFuture.completedFuture(true));
        wanted.accept(player.getUniqueId());
        assertTrue(player.isOnline());

        final UUID connecting = UUID.randomUUID();
        wanted.accept(connecting);
        verify(handoff).releaseUnjoined(connecting);
    }

    private AsyncPlayerPreLoginEvent login(UUID id) {
        final AsyncPlayerPreLoginEvent login = mock(AsyncPlayerPreLoginEvent.class);
        when(login.getUniqueId()).thenReturn(id);
        when(login.getName()).thenReturn("Joiner");
        when(login.getLoginResult()).thenReturn(AsyncPlayerPreLoginEvent.Result.ALLOWED);
        return login;
    }

    private PlayerQuitEvent quit() {
        final PlayerQuitEvent quit = mock(PlayerQuitEvent.class);
        when(quit.getPlayer()).thenReturn(player);
        return quit;
    }
}
