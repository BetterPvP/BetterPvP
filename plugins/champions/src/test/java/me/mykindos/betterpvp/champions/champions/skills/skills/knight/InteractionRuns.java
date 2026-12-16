package me.mykindos.betterpvp.champions.champions.skills.skills.knight;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.actor.InteractionActor;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.lang.reflect.Constructor;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Runs a skill interaction the way core's executor starts one, for tests of the knight skills.
 */
public final class InteractionRuns {

    private InteractionRuns() {
    }

    /**
     * @return a level service that gives every player {@code level} in every skill
     */
    public static @NotNull SkillLevelService levels(int level) {
        final SkillLevelService levels = mock(SkillLevelService.class);
        when(levels.getEffectiveLevel(any(), any(Skill.class))).thenReturn(level);
        return levels;
    }

    /**
     * @return an empty actor state store, as core builds one
     */
    public static @NotNull ActorStateStore state() {
        try {
            final Constructor<ActorStateStore> constructor = ActorStateStore.class.getDeclaredConstructor();
            constructor.setAccessible(true);
            return constructor.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Starts an execution of the interaction for the player, as its first run.
     */
    public static @NotNull InteractionResult start(@NotNull SkillInteraction<?> interaction, @NotNull Player player,
                                                   @NotNull InteractionContext context) {
        final InteractionActor actor = mock(InteractionActor.class);
        when(actor.getEntity()).thenReturn(player);
        context.startExecution();
        context.set(InputMeta.FIRST_RUN, true);
        return interaction.execute(actor, context, null, null);
    }
}
