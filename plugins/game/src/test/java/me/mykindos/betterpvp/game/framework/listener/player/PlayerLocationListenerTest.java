package me.mykindos.betterpvp.game.framework.listener.player;

import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.game.GamePlugin;
import me.mykindos.betterpvp.game.framework.ServerController;
import me.mykindos.betterpvp.game.framework.manager.MapManager;
import me.mykindos.betterpvp.game.framework.model.player.Participant;
import me.mykindos.betterpvp.game.framework.model.player.PlayerController;
import me.mykindos.betterpvp.game.framework.model.world.MappedWorld;
import me.mykindos.betterpvp.game.framework.state.GameState;
import me.mykindos.betterpvp.game.impl.domination.Domination;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Where players are put: the lobby's spawn before a match, a spawn point picked by the game for the living during one,
 * the map's spectator spawn for the dead, and the border kills the living who walk off the map.
 */
@DisplayName("Spawns and the map border")
class PlayerLocationListenerTest {

    private final ServerController serverController = mock(ServerController.class, RETURNS_DEEP_STUBS);
    private final PlayerController playerController = mock(PlayerController.class);
    private final MapManager mapManager = mock(MapManager.class);
    private final DamageEventProcessor damage = mock(DamageEventProcessor.class);
    private final Domination game = mock(Domination.class, RETURNS_DEEP_STUBS);
    private final MappedWorld lobby = mock(MappedWorld.class, RETURNS_DEEP_STUBS);
    private final MappedWorld map = mock(MappedWorld.class, RETURNS_DEEP_STUBS);
    private ServerMock server;
    private GamePlugin plugin;
    private World world;
    private Location lobbySpawn;
    private Location spectatorSpawn;
    private Location gameSpawn;
    private PlayerLocationListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("arena");
        lobbySpawn = new Location(world, 0, 100, 0);
        spectatorSpawn = new Location(world, 50, 120, 50);
        gameSpawn = new Location(world, 10, 64, 10);
        when(mapManager.getWaitingLobby()).thenReturn(lobby);
        when(mapManager.getCurrentMap()).thenReturn(map);
        when(lobby.getSpawnpoint().getLocation()).thenReturn(lobbySpawn);
        when(map.getSpawnpoint().getLocation()).thenReturn(spectatorSpawn);
        doReturn(game).when(serverController).getCurrentGame();
        when(serverController.getCurrentState()).thenReturn(GameState.IN_GAME);
        when(playerController.getEverybody()).thenReturn(Map.of());
        plugin = mock(GamePlugin.class);
        when(plugin.isEnabled()).thenReturn(true);
        listener = new PlayerLocationListener(plugin, playerController, serverController, mock(EffectManager.class),
                mapManager, damage);
    }

    @AfterEach
    void tearDown() {
        // Unmocking runs queued teleports, and those apply an effect type that needs Core loaded
        server.getScheduler().cancelTasks(plugin);
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("before a match everyone respawns at the lobby's spawn")
    void lobbyRespawnsAtTheLobby() {
        when(serverController.getCurrentState()).thenReturn(GameState.WAITING);
        final PlayerMock player = participant(true);

        assertEquals(lobbySpawn, respawn(player));
    }

    @Test
    @DisplayName("in a match the living respawn where the game puts them and the dead at the spectator spawn")
    void matchRespawnsByLife() {
        final PlayerMock living = participant(true);
        final PlayerMock dead = participant(false);
        when(game.getConfiguration().getSpawnPointProvider().getSpawnPoint(same(living), same(map), any()))
                .thenReturn(gameSpawn);

        assertEquals(gameSpawn, respawn(living));
        assertEquals(spectatorSpawn, respawn(dead));
    }

    @Test
    @DisplayName("a living player who walks off the map is killed by the border")
    void theBorderKills() {
        final PlayerMock player = participant(true);
        when(map.isInsideBoundingBox(any())).thenReturn(false);

        listener.onBoundLeave(walk(player));

        final ArgumentCaptor<DamageEvent> event = ArgumentCaptor.forClass(DamageEvent.class);
        verify(damage).processDamageEvent(event.capture());
        assertEquals(player, event.getValue().getDamagee());
        assertEquals(Integer.MAX_VALUE, event.getValue().getDamage());
        assertEquals("border", event.getValue().getCause().getName());
    }

    @Test
    @DisplayName("the border spares the dead, and anyone still on the map")
    void theBorderSparesTheDeadAndTheInside() {
        final PlayerMock dead = participant(false);
        when(map.isInsideBoundingBox(any())).thenReturn(false);
        listener.onBoundLeave(walk(dead));

        final PlayerMock inside = participant(true);
        when(map.isInsideBoundingBox(any())).thenReturn(true);
        listener.onBoundLeave(walk(inside));

        verify(damage, never()).processDamageEvent(any());
    }

    @Test
    @DisplayName("nobody is hurt for leaving the lobby")
    void theLobbyHasNoBorderDamage() {
        when(serverController.getCurrentState()).thenReturn(GameState.WAITING);
        when(lobby.isInsideBoundingBox(any())).thenReturn(false);

        listener.onBoundLeave(walk(participant(true)));

        verify(damage, never()).processDamageEvent(any());
    }

    private PlayerMock participant(boolean alive) {
        final PlayerMock player = server.addPlayer();
        final Participant participant = mock(Participant.class);
        when(participant.isAlive()).thenReturn(alive);
        when(playerController.getParticipant(player)).thenReturn(participant);
        return player;
    }

    private Location respawn(PlayerMock player) {
        final PlayerRespawnEvent event = new PlayerRespawnEvent(player, new Location(world, -500, 64, -500), false);
        listener.onRespawn(event);
        return event.getRespawnLocation();
    }

    private PlayerMoveEvent walk(PlayerMock player) {
        return new PlayerMoveEvent(player, new Location(world, 200, 64, 200), new Location(world, 201, 64, 200));
    }

}
