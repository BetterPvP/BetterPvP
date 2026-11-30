package me.mykindos.betterpvp.game.framework.listener.state;

import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.game.GamePlugin;
import me.mykindos.betterpvp.game.framework.ServerController;
import me.mykindos.betterpvp.game.framework.TestServerControllers;
import me.mykindos.betterpvp.game.framework.manager.MapManager;
import me.mykindos.betterpvp.game.framework.model.player.PlayerController;
import me.mykindos.betterpvp.game.framework.model.world.MappedWorld;
import me.mykindos.betterpvp.game.framework.state.GameState;
import me.mykindos.betterpvp.game.impl.ctf.CaptureTheFlag;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GameStartHandlerTest {

    private final MapManager mapManager = mock(MapManager.class);
    private ServerController controller;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        controller = TestServerControllers.create();
        new GameStartHandler(mock(GamePlugin.class), mock(ClientManager.class), controller, mapManager,
                mock(PlayerController.class));
        controller.setGame(mock(CaptureTheFlag.class));
        controller.transitionTo(GameState.STARTING);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aGameWithNoMapGoesBackToWaiting() {
        controller.transitionTo(GameState.IN_GAME);

        assertEquals(GameState.WAITING, controller.getCurrentState());
    }

    @Test
    void aMapThatWontLoadSendsTheGameBackToWaiting() {
        when(mapManager.getCurrentMap()).thenReturn(mock(MappedWorld.class));

        controller.transitionTo(GameState.IN_GAME);

        assertEquals(GameState.WAITING, controller.getCurrentState());
    }
}
