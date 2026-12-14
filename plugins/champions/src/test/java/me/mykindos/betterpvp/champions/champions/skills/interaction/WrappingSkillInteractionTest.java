package me.mykindos.betterpvp.champions.champions.skills.interaction;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.actor.InteractionActor;
import me.mykindos.betterpvp.core.interaction.condition.ConditionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The base of generic behaviour overrides (CLANS-219): by default it does what the wrapped skill does, with the
 * skill's conditions and background; a subclass changes only what it overrides, and the skill's clean-up still runs
 * however the execution ends, a cancelled chain included.
 */
@DisplayName("Wrapping a skill's behaviour")
class WrappingSkillInteractionTest {

    private final SkillLevelService levels = mock(SkillLevelService.class);
    private final SkillCosts costs = mock(SkillCosts.class);
    private final Player player = mock(Player.class);
    private final InteractionActor actor = mock(InteractionActor.class);
    private final Skill skill = mock(Skill.class);
    private Base base;

    @BeforeEach
    void setUp() {
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(actor.getEntity()).thenReturn(player);
        when(skill.getName()).thenReturn("Base");
        when(skill.getType()).thenReturn(SkillType.PASSIVE_A);
        when(skill.getClassType()).thenReturn(Role.ASSASSIN);
        when(levels.getEffectiveLevel(eq(player), any(Skill.class))).thenReturn(2);
        base = new Base();
    }

    @Test
    @DisplayName("unchanged, it runs the skill's own behaviour and is the same skill, trigger and background")
    void delegatesByDefault() {
        final WrappingSkillInteraction<Skill> wrapper = new WrappingSkillInteraction<>(base) { };

        final InteractionContext context = firstRun();
        final InteractionResult result = wrapper.execute(actor, context, null, null);

        assertTrue(result.isSuccess());
        assertEquals(1, base.started);
        assertEquals(2, base.startedLevel);
        assertSame(skill, wrapper.getSkill());
        assertSame(base.getTrigger(), wrapper.getTrigger());
        assertSame(base.getBackground(), wrapper.getBackground());
        assertEquals(base.getStartConditions(), wrapper.getStartConditions(), "the skill's own, not a second copy");
    }

    @Test
    @DisplayName("the skill's own start conditions still refuse it")
    void keepsTheBasesConditions() {
        base.refuse = true;
        final WrappingSkillInteraction<Skill> wrapper = new WrappingSkillInteraction<>(base) { };

        assertFalse(wrapper.execute(actor, firstRun(), null, null).isSuccess());
        assertEquals(0, base.started);
    }

    @Test
    @DisplayName("a subclass replaces what it overrides, and adds conditions after the skill's")
    void subclassChangesOnlyWhatItOverrides() {
        final int[] own = new int[1];
        final WrappingSkillInteraction<Skill> wrapper = new WrappingSkillInteraction<>(base) {
            {
                addStartCondition((actor, context) -> ConditionResult.success());
            }

            @Override
            protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                       @NotNull InteractionContext context) {
                own[0]++;
                return InteractionResult.Success.ADVANCE;
            }
        };

        assertTrue(wrapper.execute(actor, firstRun(), null, null).isSuccess());
        assertEquals(1, own[0]);
        assertEquals(0, base.started, "the skill's own start never ran");
        assertEquals(base.getStartConditions().size() + 1, wrapper.getStartConditions().size());
    }

    @Test
    @DisplayName("a channel ticks through the skill, and its clean-up runs when the chain is cancelled mid-channel")
    void channelCleanUpOnCancel() {
        base.running = true;
        final WrappingSkillInteraction<Skill> wrapper = new WrappingSkillInteraction<>(base) { };
        final InteractionContext context = firstRun();

        assertInstanceOf(InteractionResult.Running.class, wrapper.execute(actor, context, null, null));
        context.remove(InputMeta.FIRST_RUN);
        wrapper.execute(actor, context, null, null);
        assertEquals(1, base.ticks);

        // What the tracker does when the player's chain is swapped out under a running execution
        wrapper.then(actor, context, new InteractionResult.Fail(InteractionResult.FailReason.INTERRUPTED), null, null);
        assertEquals(1, base.ended);
    }

    private static InteractionContext firstRun() {
        final InteractionContext context = new InteractionContext();
        context.startExecution();
        context.set(InputMeta.FIRST_RUN, true);
        return context;
    }

    private final class Base extends SkillInteraction<Skill> {

        private int started;
        private int startedLevel;
        private int ticks;
        private int ended;
        private boolean running;
        private boolean refuse;
        private final List<SkillInteraction<Skill>> background;

        private Base() {
            super(WrappingSkillInteractionTest.this.skill, InteractionInputs.DAMAGE_DEALT,
                    WrappingSkillInteractionTest.this.levels, WrappingSkillInteractionTest.this.costs);
            addStartCondition((actor, context) -> refuse ? ConditionResult.fail() : ConditionResult.success());
            background = List.of();
        }

        @Override
        public @NotNull List<SkillInteraction<Skill>> getBackground() {
            return background;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            started++;
            startedLevel = level;
            return running ? new InteractionResult.Running(10_000) : InteractionResult.Success.ADVANCE;
        }

        @Override
        protected @NotNull InteractionResult tick(@NotNull Player player, int level,
                                                  @NotNull InteractionContext context) {
            ticks++;
            return new InteractionResult.Running(10_000);
        }

        @Override
        protected void end(@NotNull Player player, int level, @NotNull InteractionContext context,
                           @NotNull InteractionResult result) {
            ended++;
        }
    }
}
