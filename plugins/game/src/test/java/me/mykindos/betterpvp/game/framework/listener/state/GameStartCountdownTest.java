package me.mykindos.betterpvp.game.framework.listener.state;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.utilities.model.display.component.PermanentComponent;
import me.mykindos.betterpvp.game.GamePlugin;
import me.mykindos.betterpvp.game.framework.ServerController;
import me.mykindos.betterpvp.game.framework.TestServerControllers;
import me.mykindos.betterpvp.game.framework.manager.MapManager;
import me.mykindos.betterpvp.game.framework.model.player.PlayerController;
import me.mykindos.betterpvp.game.framework.model.world.MappedWorld;
import me.mykindos.betterpvp.game.framework.state.GameState;
import me.mykindos.betterpvp.game.impl.ctf.CaptureTheFlag;
import me.mykindos.betterpvp.game.impl.ctf.model.CTFConfiguration;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The ten-second countdown that opens a match: what it announces, how long it runs and what stops it.
 */
class GameStartCountdownTest {

    private final MapManager mapManager = mock(MapManager.class);
    private final Gamer gamer = mock(Gamer.class, RETURNS_DEEP_STUBS);
    private ServerMock server;
    private ServerController controller;
    private GameStartHandler handler;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        final GamePlugin plugin = mock(GamePlugin.class);
        when(plugin.isEnabled()).thenReturn(true);
        final MappedWorld map = mock(MappedWorld.class, RETURNS_DEEP_STUBS);
        when(map.isLoaded()).thenReturn(true);
        when(map.getMetadata().getName()).thenReturn("Sunken Ruins");
        when(mapManager.getCurrentMap()).thenReturn(map);
        final CaptureTheFlag game = mock(CaptureTheFlag.class);
        final CTFConfiguration configuration = mock(CTFConfiguration.class, RETURNS_DEEP_STUBS);
        when(configuration.getName()).thenReturn("Capture the Flag");
        when(game.getConfiguration()).thenReturn(configuration);
        when(game.getDescription()).thenReturn(Component.text("Bring the enemy flag home."));
        final Client client = mock(Client.class);
        when(client.getGamer()).thenReturn(gamer);
        final ClientManager clientManager = mock(ClientManager.class);
        when(clientManager.getOnline()).thenReturn(Set.of(client));

        controller = TestServerControllers.create();
        handler = new GameStartHandler(plugin, clientManager, controller, mapManager, mock(PlayerController.class));
        controller.setGame(game);
        controller.transitionTo(GameState.STARTING);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void theMatchOpensWithItsGameAndMap() {
        final PlayerMock player = server.addPlayer();

        controller.transitionTo(GameState.IN_GAME);

        final String chat = chat(player);
        assertTrue(chat.contains("Game - Capture the Flag"), chat);
        assertTrue(chat.contains("Bring the enemy flag home."), chat);
        assertTrue(chat.contains("Map - Sunken Ruins"), chat);
    }

    @Test
    void theCountdownRunsForTenSeconds() {
        controller.transitionTo(GameState.IN_GAME);
        assertTrue(handler.isCountdownActive());

        server.getScheduler().performTicks(199);
        assertTrue(handler.isCountdownActive());

        server.getScheduler().performTicks(1);
        assertFalse(handler.isCountdownActive());
    }

    @Test
    void everyoneIsToldTheGameStartedWhenItEnds() {
        controller.transitionTo(GameState.IN_GAME);

        server.getScheduler().performTicks(200);

        verify(gamer.getActionBar()).add(eq(2), any());
    }

    @Test
    void leavingTheMatchEarlyStopsTheCountdown() {
        controller.transitionTo(GameState.IN_GAME);
        server.getScheduler().performTicks(20);

        controller.transitionTo(GameState.ENDING);
        server.getScheduler().performTicks(200);

        assertFalse(handler.isCountdownActive());
        verify(gamer.getActionBar(), never()).add(eq(2), any());
    }

    @Test
    void theCountdownBarShowsTheSecondsLeftAndGoesWithIt() {
        controller.transitionTo(GameState.IN_GAME);
        final ArgumentCaptor<PermanentComponent> bar = ArgumentCaptor.forClass(PermanentComponent.class);
        verify(gamer.getActionBar()).add(eq(3), bar.capture());

        server.getScheduler().performTicks(60);
        final String shown = PlainTextComponentSerializer.plainText().serialize(bar.getValue().getProvider().apply(gamer));
        assertTrue(shown.startsWith("Game Start"), shown);
        assertTrue(shown.endsWith(" 7.0s"), shown);

        server.getScheduler().performTicks(140);
        assertNull(bar.getValue().getProvider().apply(gamer));
    }

    private static String chat(PlayerMock player) {
        final StringBuilder seen = new StringBuilder();
        Component message;
        while ((message = player.nextComponentMessage()) != null) {
            seen.append(PlainTextComponentSerializer.plainText().serialize(message)).append('\n');
        }
        return seen.toString();
    }
}
