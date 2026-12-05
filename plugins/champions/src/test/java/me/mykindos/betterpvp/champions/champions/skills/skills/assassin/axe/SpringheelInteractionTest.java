package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe;

import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Springheel (CLANS-299): Leap, launching the assassin 50% faster. Wall kicks are Leap's own.
 */
@DisplayName("Springheel")
class SpringheelInteractionTest {

    private ServerMock server;
    private PlayerMock assassin;
    private LeapInteraction leap;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        assassin = server.addPlayer();
        final Leap skill = mock(Leap.class);
        when(skill.getName()).thenReturn("Leap");
        leap = spy(AssassinAxeInteractions.leap(skill, mock(SkillLevelService.class), mock(SkillCosts.class)));
        doNothing().when(leap).doLeap(any(), anyBoolean(), anyDouble());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("leaps with 1.5× Leap's strength, and keeps Leap's wall kick")
    void leapsFaster() {
        final SpringheelInteraction springheel = new SpringheelInteraction(leap, 0.5);
        assertEquals(1.5, springheel.getStrength(), 1.0E-9);
        assertSame(leap, springheel.getBase());

        assertTrue(springheel.start(assassin, 1, new InteractionContext()).isSuccess());
        verify(leap).doLeap(assassin, false, 1.5);
        verify(leap, never()).doLeap(assassin, false, 1.0);
    }
}
