package me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword;

import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.interaction.WrappingSkillInteraction;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Phalanx (CLANS-305), the skill-specific override of Defensive Stance: the stance is Defensive Stance's, and while the
 * knight holds it every ally standing behind them, within {@code range} blocks and in the half-space opposite the way
 * they face, takes {@code reduction} less damage. Allies are whoever the game counts as friendly to the knight, as for
 * every friendly skill.
 * <p>
 * The guard goes up when the channel starts and comes down when it ends, however it ends; the hits on allies are heard
 * by {@link DefensiveStanceInteraction#onAllyDamaged}.
 * <p>
 * Only the player with the crystal in their held sword gets this; everyone else's Defensive Stance is Defensive Stance.
 */
public class PhalanxInteraction extends WrappingSkillInteraction<DefensiveStance> {

    private final DefensiveStanceInteraction stance;
    @Getter
    private final double reduction;
    @Getter
    private final double range;

    public PhalanxInteraction(@NotNull DefensiveStanceInteraction stance, double reduction, double range) {
        super(stance);
        this.stance = stance;
        this.reduction = reduction;
        this.range = range;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final InteractionResult result = super.start(player, level, context);
        if (result instanceof InteractionResult.Running) {
            stance.guard(player, reduction, range);
        }
        return result;
    }

    @Override
    protected void end(@NotNull Player player, int level, @NotNull InteractionContext context,
                       @NotNull InteractionResult result) {
        stance.unguard(player);
        super.end(player, level, context, result);
    }
}
