package me.mykindos.betterpvp.champions.item.augment.override;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedFactory;
import dagger.assisted.AssistedInject;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.WrappingSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileSkillInteraction;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

/**
 * Echo (CLANS-220), a generic override for cooldown skills: a moment after each use, the skill casts again on its own,
 * at reduced strength and for free (no energy, no cooldown, no gates). A projectile skill fires again in the direction
 * it was first fired, its projectiles' damage scaled by the strength. Any other skill casts again where the caster is,
 * with the damage, healing and duration it reads scaled by the strength ({@link Echoes}), for as long as the
 * recast runs: a skill that hits on later ticks runs that work inside the recast's {@code CastScope}.
 * <p>
 * The recast is skipped if the caster is gone, dead, or no longer has the skill by then.
 *
 * @param <S> the skill
 */
@Getter
public class EchoInteraction<S extends Skill> extends WrappingSkillInteraction<S> {

    private final double delay;
    private final double strength;
    private final Echoes echoes;

    /**
     * @param delay    seconds before the recast
     * @param strength what the recast's damage, healing and durations are multiplied by
     */
    @AssistedInject
    public EchoInteraction(@Assisted @NotNull SkillInteraction<S> base, @Assisted("delay") double delay,
                           @Assisted("strength") double strength, @NotNull Echoes echoes) {
        super(base);
        this.delay = delay;
        this.strength = strength;
        this.echoes = echoes;
    }

    /** Builds Echo around a skill's own behaviour, with an augment tier's values. */
    @AssistedFactory
    public interface Factory<S extends Skill> {
        @NotNull EchoInteraction<S> create(@NotNull SkillInteraction<S> base, @Assisted("delay") double delay,
                                           @Assisted("strength") double strength);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final Vector aim = getBase() instanceof ProjectileSkillInteraction<S, ?> projectile
                ? projectile.aim(player).clone() : null;
        final InteractionResult result = super.start(player, level, context);
        if (!result.isSuccess()) {
            return result;
        }
        final InteractionContext echo = context.copy();
        echoes.schedule(delay, () -> {
            if (!player.isOnline() || player.isDead() || levels.getEffectiveLevel(player, skill) <= 0) {
                return;
            }
            echoes.recast(player, skill, () -> recast(player, level, echo, aim));
        });
        return result;
    }

    private void recast(Player player, int level, InteractionContext context, Vector aim) {
        if (aim != null && getBase() instanceof ProjectileSkillInteraction<S, ?> projectile) {
            projectile.fire(player, level, context, aim,
                    modifiers -> modifiers.withDamageMultiplier(modifiers.damageMultiplier() * strength));
            return;
        }
        super.start(player, level, context);
    }

    /**
     * @return whether the recast's numbers are scaled through the stat lookup: everything but a projectile skill,
     * whose projectiles carry the strength themselves
     */
    boolean scalesStats() {
        return !(getBase() instanceof ProjectileSkillInteraction<?, ?>);
    }
}
