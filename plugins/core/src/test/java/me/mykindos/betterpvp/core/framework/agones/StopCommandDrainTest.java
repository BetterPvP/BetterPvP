package me.mykindos.betterpvp.core.framework.agones;

import me.mykindos.betterpvp.core.framework.net.NetworkLayer;
import me.mykindos.betterpvp.core.framework.net.PlayerTransfer;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.server.ServerCommandEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Stopping a network server from a command")
class StopCommandDrainTest {

    private final ServerDrain drain = mock(ServerDrain.class);
    private final PlayerTransfer transfer = mock(PlayerTransfer.class);
    private final CommandMap commands = mock(CommandMap.class);
    private final Command stop = mock(Command.class);
    private final CommandSender staff = mock(CommandSender.class);
    private MockedStatic<Bukkit> bukkit;
    private StopCommandDrain listener;

    @BeforeEach
    void setUp() {
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getCommandMap).thenReturn(commands);
        for (String label : Set.of("stop", "minecraft:stop", "restart", "spigot:restart")) {
            when(commands.getCommand(label)).thenReturn(stop);
        }
        when(stop.testPermissionSilent(staff)).thenReturn(true);
        when(transfer.isAvailable()).thenReturn(true);

        final NetworkLayer network = mock(NetworkLayer.class);
        when(network.transfer()).thenReturn(transfer);
        listener = new StopCommandDrain(drain, network);
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    @Test
    @DisplayName("/stop and /restart, with or without a namespace, drain instead of stopping")
    void stopsDrain() {
        assertTrue(listener.stops(staff, "stop"));
        assertTrue(listener.stops(staff, "minecraft:stop"));
        assertTrue(listener.stops(staff, "restart now"));
        assertTrue(listener.stops(staff, "spigot:restart"));
        verify(drain, times(4)).drain();
    }

    @Test
    @DisplayName("the console's /stop is cancelled and drains")
    void consoleStopIsCancelled() {
        final ServerCommandEvent event = new ServerCommandEvent(staff, "stop");
        listener.onServerCommand(event);

        assertTrue(event.isCancelled());
        verify(drain).drain();
    }

    @Test
    @DisplayName("a player's /stop is cancelled and drains")
    void playerStopIsCancelled() {
        final Player player = mock(Player.class);
        when(stop.testPermissionSilent(player)).thenReturn(true);
        final PlayerCommandPreprocessEvent event = new PlayerCommandPreprocessEvent(player, "/stop", Set.of());
        listener.onPlayerCommand(event);

        assertTrue(event.isCancelled());
        verify(drain).drain();
    }

    @Test
    @DisplayName("someone not allowed to stop the server cannot start a drain")
    void needsThePermission() {
        final CommandSender player = mock(CommandSender.class);

        assertFalse(listener.stops(player, "stop"));
        verify(drain, never()).drain();
    }

    @Test
    @DisplayName("a server that cannot send players anywhere stops the usual way")
    void loneServerStopsAsUsual() {
        when(transfer.isAvailable()).thenReturn(false);

        assertFalse(listener.stops(staff, "stop"));
        verify(drain, never()).drain();
    }

    @Test
    @DisplayName("other commands are left alone")
    void otherCommandsPass() {
        assertFalse(listener.stops(staff, "stopwatch"));
        assertFalse(listener.stops(staff, "list"));
        verify(commands, never()).getCommand(any());
        verify(drain, never()).drain();
    }
}
