package me.mykindos.betterpvp.core.framework.agones;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.net.PlayerTransfer;
import me.mykindos.betterpvp.core.framework.net.SiteHosts;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import me.mykindos.betterpvp.network.protocol.ServerKicks;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerKickEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Sending on the players a draining server's sites did not move")
class DrainRouteTest {

    private final SiteHosts hosts = mock(SiteHosts.class);
    private final PlayerTransfer transfers = mock(PlayerTransfer.class);
    private final Player player = mock(Player.class);
    private MockedStatic<Core> core;

    @BeforeEach
    void setUp() {
        core = mockStatic(Core.class, RETURNS_DEEP_STUBS);
        core.when(() -> Core.getCurrentRealm().getServer().getName()).thenReturn("here");
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.isOnline()).thenReturn(true);
        when(player.locale()).thenReturn(Locale.ENGLISH);
        when(hosts.hostForRole(anyString(), anyString())).thenReturn(CompletableFuture.completedFuture(Optional.empty()));
        when(hosts.homeFor(any(), anyString())).thenReturn(CompletableFuture.completedFuture(Optional.empty()));
        when(transfers.transferAll(any(), anyString())).thenReturn(CompletableFuture.completedFuture(true));
        when(transfers.transfer(any(Player.class), anyString())).thenReturn(CompletableFuture.completedFuture(true));
    }

    @AfterEach
    void tearDown() {
        core.close();
    }

    private DrainRoute on(ServerRole role) {
        return new DrainRoute(mock(Core.class), hosts, transfers, new RoleGate(role));
    }

    @Test
    @DisplayName("a camp server sends its players home through Placement, so each arrives with an arrival recorded")
    void campGoesHome() {
        when(hosts.homeFor(player.getUniqueId(), "here")).thenReturn(CompletableFuture.completedFuture(Optional.of("camp-2")));

        on(ServerRole.CAMP).sendOn(List.of(player)).join();

        verify(hosts, never()).hostForRole(anyString(), anyString());
        verify(transfers).transfer(player, "camp-2");
    }

    @Test
    @DisplayName("a resource server's players go to another resource server")
    void resourceStaysOnResource() {
        when(hosts.hostForRole("resource", "here")).thenReturn(CompletableFuture.completedFuture(Optional.of("resource-2")));

        on(ServerRole.RESOURCE).sendOn(List.of(player)).join();

        verify(transfers).transferAll(List.of(player), "resource-2");
    }

    @Test
    @DisplayName("dungeon and event players go back to a resource server, where runs start")
    void dungeonAndEventGoToResource() {
        when(hosts.hostForRole("resource", "here")).thenReturn(CompletableFuture.completedFuture(Optional.of("resource-1")));

        on(ServerRole.DUNGEON).sendOn(List.of(player)).join();
        on(ServerRole.EVENT).sendOn(List.of(player)).join();

        verify(hosts, never()).hostForRole(eq("dungeon"), anyString());
        verify(hosts, never()).hostForRole(eq("event"), anyString());
        verify(transfers, times(2)).transferAll(List.of(player), "resource-1");
    }

    @Test
    @DisplayName("with no server of the role, a player goes where they would land joining")
    void noRoleServerGoesHome() {
        when(hosts.homeFor(player.getUniqueId(), "here")).thenReturn(CompletableFuture.completedFuture(Optional.of("spawn-1")));

        on(ServerRole.RESOURCE).sendOn(List.of(player)).join();

        verify(transfers).transfer(player, "spawn-1");
        verify(player, never()).kick(any(Component.class), any(PlayerKickEvent.Cause.class));
    }

    @Test
    @DisplayName("the server itself is never a destination")
    void neverBackHere() {
        when(hosts.hostForRole("spawn", "here")).thenReturn(CompletableFuture.completedFuture(Optional.of("here")));
        when(hosts.homeFor(player.getUniqueId(), "here")).thenReturn(CompletableFuture.completedFuture(Optional.of("here")));

        on(ServerRole.SPAWN).sendOn(List.of(player)).join();

        verify(transfers, never()).transferAll(any(), anyString());
        verify(transfers, never()).transfer(any(Player.class), anyString());
        verifyKickedAsClosing();
    }

    @Test
    @DisplayName("when Placement has nowhere, the player is kicked as closing so the proxy moves them on")
    void nowhereKicksAsClosing() {
        when(hosts.hostForRole(anyString(), anyString())).thenReturn(CompletableFuture.failedFuture(new IllegalStateException("down")));

        on(ServerRole.SPAWN).sendOn(List.of(player)).join();

        verifyKickedAsClosing();
    }

    private void verifyKickedAsClosing() {
        verify(player).kick(argThat(reason -> reason instanceof TranslatableComponent translatable
                && translatable.key().equals(ServerKicks.CLOSING)), eq(PlayerKickEvent.Cause.PLUGIN));
    }
}
