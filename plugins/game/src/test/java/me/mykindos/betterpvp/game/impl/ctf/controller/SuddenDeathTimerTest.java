package me.mykindos.betterpvp.game.impl.ctf.controller;

import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.game.GamePlugin;
import me.mykindos.betterpvp.game.framework.model.attribute.bound.GameDurationAttribute;
import me.mykindos.betterpvp.game.impl.ctf.CaptureTheFlag;
import me.mykindos.betterpvp.game.impl.ctf.model.CTFConfiguration;
import me.mykindos.betterpvp.game.impl.ctf.model.attribute.SuddenDeathDurationAttribute;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

import java.lang.reflect.Constructor;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The timer that calls time on a Capture the Flag game: it asks for sudden death once the game's duration less the
 * sudden death window has passed, and stops asking once sudden death has begun.
 */
@DisplayName("The sudden death timer")
class SuddenDeathTimerTest {

    private final GameController controller = mock(GameController.class);
    private ServerMock server;
    private SuddenDeathTimer timer;

    @BeforeEach
    void setUp() throws Exception {
        server = MockBukkit.mock();
        final GamePlugin plugin = mock(GamePlugin.class);
        when(plugin.isEnabled()).thenReturn(true);
        // Three seconds of game with a one-second sudden death window: the call comes after two seconds, 40 ticks
        final GameDurationAttribute duration = create(GameDurationAttribute.class);
        duration.setValue(Duration.ofSeconds(3));
        final SuddenDeathDurationAttribute window = create(SuddenDeathDurationAttribute.class);
        window.setValue(Duration.ofSeconds(1));
        final CaptureTheFlag game = mock(CaptureTheFlag.class);
        final CTFConfiguration configuration = mock(CTFConfiguration.class);
        when(game.getConfiguration()).thenReturn(configuration);
        when(configuration.getGameDurationAttribute()).thenReturn(duration);
        when(configuration.getSuddenDeathDurationAttribute()).thenReturn(window);
        timer = new SuddenDeathTimer(plugin, mock(ClientManager.class), controller, game);
    }

    @AfterEach
    void tearDown() {
        timer.cancel();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("waits out the game's duration less the sudden death window")
    void waitsForTheWindow() {
        timer.run();

        server.getScheduler().performTicks(39);
        verify(controller, never()).triggerSuddenDeath();

        server.getScheduler().performTicks(1);
        verify(controller).triggerSuddenDeath();
    }

    @Test
    @DisplayName("stops once sudden death has begun")
    void stopsOnceSuddenDeathBegins() {
        when(controller.triggerSuddenDeath()).thenReturn(true);
        timer.run();

        server.getScheduler().performTicks(100);

        verify(controller, times(1)).triggerSuddenDeath();
    }

    @Test
    @DisplayName("cancelled, it never calls time")
    void cancelledItNeverCalls() {
        timer.run();
        timer.cancel();

        server.getScheduler().performTicks(100);

        verify(controller, never()).triggerSuddenDeath();
    }

    @Test
    @DisplayName("refuses to start twice")
    void refusesToStartTwice() {
        timer.run();

        assertThrows(IllegalStateException.class, timer::run);
    }

    private static <T> T create(Class<T> type) throws Exception {
        final Constructor<T> constructor = type.getDeclaredConstructor();
        constructor.setAccessible(true);
        return constructor.newInstance();
    }
}
