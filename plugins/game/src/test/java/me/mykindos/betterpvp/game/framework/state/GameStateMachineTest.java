package me.mykindos.betterpvp.game.framework.state;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameStateMachineTest {

    private GameStateMachine machine;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        machine = new GameStateMachine();
        machine.transitionTo(GameState.STARTING);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aRefusedStateIsNeverEnteredAndTheFallbackIs() {
        final List<GameState> entered = new ArrayList<>();
        machine.addEnterHandler(GameState.IN_GAME, old -> entered.add(GameState.IN_GAME));
        machine.addEnterHandler(GameState.WAITING, old -> entered.add(GameState.WAITING));
        machine.addEnterGuard(GameState.IN_GAME, () -> false, GameState.WAITING);

        assertFalse(machine.transitionTo(GameState.IN_GAME));

        assertEquals(GameState.WAITING, machine.getCurrentState());
        assertEquals(List.of(GameState.WAITING), entered);
    }

    @Test
    void anAllowedStateIsEntered() {
        machine.addEnterGuard(GameState.IN_GAME, () -> true, GameState.WAITING);

        assertTrue(machine.transitionTo(GameState.IN_GAME));
        assertEquals(GameState.IN_GAME, machine.getCurrentState());
    }
}
