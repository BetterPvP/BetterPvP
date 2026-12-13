package me.mykindos.betterpvp.game.framework.listener.state;

import me.mykindos.betterpvp.game.framework.GameRegistry;
import me.mykindos.betterpvp.game.framework.ServerController;
import me.mykindos.betterpvp.game.framework.TestServerControllers;
import me.mykindos.betterpvp.game.framework.manager.MapManager;
import me.mykindos.betterpvp.game.framework.model.attribute.global.CurrentMapAttribute;
import me.mykindos.betterpvp.game.framework.model.world.MappedWorld;
import me.mykindos.betterpvp.game.impl.ctf.CaptureTheFlag;
import me.mykindos.betterpvp.game.impl.domination.Domination;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GameMapHandlerTest {

    private final GameRegistry registry = mock(GameRegistry.class);
    private final MapManager mapManager = mock(MapManager.class);
    private final CaptureTheFlag ctf = mock(CaptureTheFlag.class);
    private final Domination domination = mock(Domination.class);
    private ServerController controller;
    private GameMapHandler handler;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        controller = TestServerControllers.create();
        final MappedWorld lobby = mock(MappedWorld.class);
        when(lobby.isLoaded()).thenReturn(true);
        when(registry.getRegisteredGames()).thenReturn(Set.of(ctf, domination));
        handler = new GameMapHandler(registry, controller, mapManager, lobby, mock(CurrentMapAttribute.class));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aGameWithNoMapIsNeverSelected() {
        when(mapManager.hasMapFor(domination)).thenReturn(true);
        when(mapManager.selectRandomMap(domination)).thenReturn(Optional.of(mock(MappedWorld.class)));

        for (int i = 0; i < 20; i++) {
            handler.selectRandomGameAndMap();
            assertSame(domination, controller.getCurrentGame());
        }
    }

    @Test
    void noGameIsSelectedWhenNoneHasAMap() {
        handler.selectRandomGameAndMap();

        assertNull(controller.getCurrentGame());
    }
}
