package me.mykindos.betterpvp.champions.champions.skills.skills.ranger;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInput;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * One of a ranger skill's handlers that runs on an input of its own, beside the skill's main interaction: what a
 * damage, tick or projectile handler of the listener skill did. It never fires the use event (passives and background
 * handlers never did) and always finishes at once.
 *
 * @param <S> the skill
 */
public final class RangerHandler<S extends Skill> extends SkillInteraction<S> {

    /**
     * What the handler does.
     */
    @FunctionalInterface
    public interface Handler {

        /**
         * @param player  the player with the skill
         * @param level   the level they have it at
         * @param context the input's context, with its {@code InputMeta}
         */
        void handle(@NotNull Player player, int level, @NotNull InteractionContext context);
    }

    private final Handler handler;

    public RangerHandler(@NotNull S skill, @NotNull InteractionInput input, @NotNull SkillLevelService levels,
                         @NotNull SkillCosts costs, @NotNull Handler handler) {
        super(skill, input, levels, costs);
        this.handler = handler;
    }

    @Override
    protected boolean firesUseEvent() {
        return false;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        handler.handle(player, level, context);
        return InteractionResult.Success.ADVANCE;
    }
}
