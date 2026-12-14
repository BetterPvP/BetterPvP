package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe;

import me.mykindos.betterpvp.champions.champions.skills.interaction.WrappingSkillInteraction;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Martyr (CLANS-304), the skill-specific override of Blood Barrier: the barrier is Blood Barrier's (the same health
 * check, cost, reach, hits and reduction), and each shield of it keeps count of the damage it takes off. When a shield
 * breaks, on the last hit it reduces, everyone the barrier covers who is still alive, the warlock included, is healed by
 * what that shield absorbed. A shield that runs out of time instead fades without healing.
 * <p>
 * Blood Barrier has no single barrier that breaks: it hands a shield of a few hits to each player it reaches. The
 * "break" is one of those shields using up its hits, and "allies inside" are the players that cast covered.
 * <p>
 * Only the player with the crystal in their held axe gets this; everyone else's Blood Barrier is Blood Barrier.
 */
public class MartyrInteraction extends WrappingSkillInteraction<BloodBarrier> {

    private final BloodBarrierInteraction barrier;

    public MartyrInteraction(@NotNull BloodBarrierInteraction barrier) {
        super(barrier);
        this.barrier = barrier;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        barrier.raise(player, level, true);
        return InteractionResult.Success.ADVANCE;
    }
}
