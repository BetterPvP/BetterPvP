package me.mykindos.betterpvp.game.framework.module.powerup;

import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.datapoints.PointRegion;
import me.mykindos.betterpvp.game.GamePlugin;
import me.mykindos.betterpvp.game.framework.ServerController;
import me.mykindos.betterpvp.game.framework.manager.MapManager;
import me.mykindos.betterpvp.game.framework.model.player.Participant;
import me.mykindos.betterpvp.game.framework.model.player.PlayerController;
import me.mykindos.betterpvp.game.framework.model.setting.hotbar.HotBarLayoutManager;
import me.mykindos.betterpvp.game.framework.model.stats.StatManager;
import me.mykindos.betterpvp.game.framework.module.powerup.impl.Restock;
import me.mykindos.betterpvp.game.framework.state.GameState;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.PluginLoader;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.MockedConstruction;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Powerups on a map: one for each point region of each type, all up when the match starts, and a living player who
 * steps within reach of an enabled one uses it, unless something cancels the powerup.
 */
@DisplayName("Powerups")
class PowerupsTest {

    private final MapManager mapManager = mock(MapManager.class, RETURNS_DEEP_STUBS);
    private final ServerController serverController = mock(ServerController.class, RETURNS_DEEP_STUBS);
    private final PlayerController playerController = mock(PlayerController.class);
    private ServerMock server;
    private World world;
    private GamePlugin plugin;
    private MockedConstruction<Restock> restocks;
    private PowerupManager manager;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("arena");
        plugin = mock(GamePlugin.class);
        when(plugin.isEnabled()).thenReturn(true);
        when(plugin.getName()).thenReturn("Game");
        // A stand-in plugin has no loader of its own, so it borrows a mock plugin's to register its listeners
        final PluginLoader loader = MockBukkit.createMockPlugin().getPluginLoader();
        when(plugin.getPluginLoader()).thenReturn(loader);
        when(plugin.getServer()).thenReturn(server);
        when(plugin.getDescription()).thenReturn(new PluginDescriptionFile("Game", "1.0", "game.Main"));
        when(serverController.getCurrentState()).thenReturn(GameState.IN_GAME);
        // Joining moves a player too, before the test has said whether they are alive, so everyone starts out dead
        when(playerController.getParticipant(any())).thenReturn(mock(Participant.class));
        // Restock points need a world MockBukkit can't spawn their displays in, so their placement is checked here
        restocks = mockConstruction(Restock.class, (restock, context) -> {
            when(restock.getLocation()).thenReturn(((Location) context.arguments().getFirst()).clone());
            when(restock.isEnabled()).thenReturn(true);
        });
        when(mapManager.getCurrentMap().findRegion(anyString(), eq(PointRegion.class))).thenAnswer(call -> Stream.empty());
        when(mapManager.getCurrentMap().findRegion(eq("restock"), eq(PointRegion.class)))
                .thenAnswer(call -> Stream.of(point(10, 64, 10), point(40, 64, 40)));
        manager = new PowerupManager(mapManager, serverController, mock(HotBarLayoutManager.class), playerController,
                plugin, mock(ClientManager.class), mock(StatManager.class));
    }

    @AfterEach
    void tearDown() {
        restocks.close();
        // Bukkit's handler lists are static, and unmocking only clears plugins MockBukkit loaded itself
        HandlerList.unregisterAll(plugin);
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("set up, there is a powerup for each point region of each type, all activated")
    void oneForEachRegion() {
        final Powerup gem = mock(Powerup.class);
        when(mapManager.getCurrentMap().findRegion(eq("gem"), eq(PointRegion.class)))
                .thenAnswer(call -> Stream.of(point(0, 64, 0)));
        manager.registerPowerupType("gem", region -> gem);

        manager.setup();

        assertEquals(3, manager.getPowerups().size());
        restocks.constructed().forEach(restock -> verify(restock).activate());
        verify(gem).setup();
        verify(gem).activate();
    }

    @Test
    @DisplayName("the nearest powerup is only found within reach and in the same world")
    void nearestWithinReach() {
        manager.setup();

        assertSame(restocks.constructed().getFirst(), manager.getPowerupByNearestLocation(new Location(world, 10.5, 64, 10), 0.75));
        assertNull(manager.getPowerupByNearestLocation(new Location(world, 12, 64, 10), 0.75));
        assertNull(manager.getPowerupByNearestLocation(new Location(server.addSimpleWorld("other"), 10, 64, 10), 0.75));
    }

    @Test
    @DisplayName("a living player stepping onto an enabled powerup uses it")
    void steppingOnUsesIt() {
        manager.setup();
        final PlayerMock player = player(true);

        step(player, 10, 64, 10);

        verify(restocks.constructed().getFirst()).use(player);
    }

    @Test
    @DisplayName("a dead player, a disabled powerup, or a game not in play uses nothing")
    void deadDisabledOrIdleUseNothing() {
        manager.setup();
        final Restock first = restocks.constructed().getFirst();
        step(player(false), 10, 64, 10);
        when(first.isEnabled()).thenReturn(false);
        step(player(true), 10, 64, 10);
        when(first.isEnabled()).thenReturn(true);
        when(serverController.getCurrentState()).thenReturn(GameState.WAITING);
        step(player(true), 10, 64, 10);

        verify(first, never()).use(any());
    }

    @Test
    @DisplayName("a cancelled powerup event stops the powerup being used")
    void cancellingStopsIt() {
        manager.setup();
        server.getPluginManager().registerEvent(ParticipantPowerupEvent.class, mock(Listener.class), EventPriority.NORMAL,
                (listener, event) -> ((ParticipantPowerupEvent) event).setCancelled(true), plugin);

        step(player(true), 10, 64, 10);

        verify(restocks.constructed().getFirst(), never()).use(any());
    }

    @Test
    @DisplayName("torn down, every powerup is torn down and forgotten")
    void tearDownForgetsThem() {
        manager.setup();

        manager.tearDown();

        restocks.constructed().forEach(restock -> verify(restock).tearDown());
        assertTrue(manager.getPowerups().isEmpty());
    }

    private PointRegion point(double x, double y, double z) {
        final PointRegion region = mock(PointRegion.class);
        when(region.getLocation()).thenReturn(new Location(world, x, y, z));
        return region;
    }

    private PlayerMock player(boolean alive) {
        final PlayerMock player = server.addPlayer();
        final Participant participant = mock(Participant.class);
        when(participant.isAlive()).thenReturn(alive);
        when(playerController.getParticipant(player)).thenReturn(participant);
        return player;
    }

    private void step(PlayerMock player, double x, double y, double z) {
        final Location to = new Location(world, x, y, z);
        server.getPluginManager().callEvent(new PlayerMoveEvent(player, to.clone().add(3, 0, 0), to));
    }

}
