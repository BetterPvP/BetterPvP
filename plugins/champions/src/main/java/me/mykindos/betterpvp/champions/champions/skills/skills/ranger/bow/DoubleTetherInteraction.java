package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedFactory;
import dagger.assisted.AssistedInject;
import me.mykindos.betterpvp.champions.champions.skills.charges.SkillCharges;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrows;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileVolley;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.scheduler.TaskScheduler;
import org.bukkit.Sound;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.UnaryOperator;

/**
 * Double Tether (CLANS-301), the skill-specific override of Roped Arrow: the left click fires the roped arrow at once,
 * fully drawn, where the ranger looks, rather than readying their next bow shot. Roped Arrow holds {@code charges}
 * uses, one coming back each cooldown ({@link SkillCharges}).
 * <p>
 * The arrow is Roped Arrow's: it pulls the ranger to where it lands and spares them the fall, and Pierce and Chain
 * work on it. It is still one arrow, so Multishot never adds any ({@link #allowsExtraProjectiles}). The bow's own
 * shots are plain arrows, since nothing is readied. Being a rewrite, it pays its charge itself ({@link #payCosts})
 * rather than through {@code ChargeOverrides.extraCharges}, which leaves prepared arrows alone.
 * <p>
 * Only the player with the crystal in their held bow gets this; everyone else's Roped Arrow is Roped Arrow.
 */
public class DoubleTetherInteraction extends RopedArrowInteraction {

    private final SkillCharges charges;

    @AssistedInject
    public DoubleTetherInteraction(@Assisted @NotNull RopedArrowInteraction ropedArrow,
                                   @NotNull SkillLevelService levels, @NotNull SkillCosts costs,
                                   @NotNull PreparedArrows arrows, @NotNull TaskScheduler tasks,
                                   @NotNull EffectManager effects, @NotNull SkillCharges charges) {
        super(ropedArrow.getSkill(), levels, costs, arrows, tasks, effects);
        this.charges = charges;
    }

    /** Builds it from what it rewrites. */
    @AssistedFactory
    public interface Factory {
        @NotNull DoubleTetherInteraction create(@NotNull RopedArrowInteraction ropedArrow);
    }

    /**
     * Nothing is readied, so a click is always a shot.
     */
    @Override
    protected @Nullable InteractionResult beforeCosts(@NotNull Player player, int level,
                                                      @NotNull InteractionContext context) {
        return null;
    }

    /**
     * Each shot spends one of Roped Arrow's charges, refused when none is left.
     */
    @Override
    protected @NotNull SkillCosts.Outcome payCosts(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
        return charges.pay(player, skill, level);
    }

    /**
     * Fires the one roped arrow now, fully drawn, along {@code aim}.
     */
    @Override
    public @NotNull InteractionResult fire(@NotNull Player player, int level, @NotNull InteractionContext context,
                                           @NotNull Vector aim, @NotNull UnaryOperator<ProjectileModifiers> change) {
        final ProjectileModifiers modifiers = change.apply(modifiers(player, level)).withCount(1);
        final List<Arrow> launched = ProjectileVolley.fire(this, player, level, aim, modifiers);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ARROW_SHOOT, 1.0F, 1.2F);
        return fired(player, level, context, launched);
    }
}
