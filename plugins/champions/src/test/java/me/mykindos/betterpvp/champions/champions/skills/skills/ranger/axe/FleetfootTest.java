package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe;

import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.InteractionRuns;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Fleetfoot (CLANS-301): Agility's Speed is level 4 with the crystal, and the skill's own without it.
 */
@DisplayName("Fleetfoot")
class FleetfootTest {

    private final SkillLevelService levels = InteractionRuns.levels(1);
    private final SkillCosts costs = mock(SkillCosts.class);
    private final ActorStateStore state = InteractionRuns.state();
    private final EffectManager effects = mock(EffectManager.class);
    private final Agility skill = mock(Agility.class);
    private PlayerMock alice;

    @BeforeEach
    void setUp() {
        alice = MockBukkit.mock().addPlayer("Alice");
        when(skill.getName()).thenReturn("Agility");
        when(skill.getSpeedStrength()).thenReturn(3);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("with Fleetfoot, Agility gives Speed IV")
    void speedFour() {
        final AgilityInteraction agility = new AgilityInteraction(skill, levels, costs, effects, state);
        final FleetfootInteraction fleetfoot = new FleetfootInteraction(agility, levels, costs, effects, state, 4);

        fleetfoot.start(alice, 1, new InteractionContext());

        verify(effects).addEffect(eq(alice), eq(EffectTypes.SPEED), eq("Agility"), eq(4), anyLong());
    }

    @Test
    @DisplayName("without it, Agility gives its own Speed III")
    void speedThree() {
        final AgilityInteraction agility = new AgilityInteraction(skill, levels, costs, effects, state);

        agility.start(alice, 1, new InteractionContext());

        verify(effects).addEffect(eq(alice), eq(EffectTypes.SPEED), any(), eq(3), anyLong());
    }
}
