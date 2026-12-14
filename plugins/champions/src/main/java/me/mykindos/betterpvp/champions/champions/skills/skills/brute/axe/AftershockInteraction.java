package me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedFactory;
import dagger.assisted.AssistedInject;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.charges.SkillCooldowns;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Aftershock (CLANS-300), the skill-specific override of Seismic Slam: the slam is Seismic Slam's, but the bonus
 * damage for each ten blocks fallen (and its cap) is multiplied by {@code fall-damage-multiplier}, and each enemy the
 * landing hits takes {@code cooldown-per-hit} of the full cooldown off Seismic Slam's cooldown.
 * <p>
 * The leap, dive and landing are Seismic Slam's own code on its own actor state; this changes only its two hooks.
 * Only the player with the crystal in their held axe gets this; everyone else's Seismic Slam is Seismic Slam.
 */
public class AftershockInteraction extends SeismicSlamInteraction {

    private final SkillCooldowns cooldowns;
    @Getter
    private final double cooldownPerHit;
    @Getter
    private final double fallDamageMultiplier;

    @AssistedInject
    public AftershockInteraction(@Assisted @NotNull SeismicSlam skill, @NotNull SkillLevelService levels,
                                 @NotNull SkillCosts costs, @NotNull EffectManager effects,
                                 @NotNull ActorStateStore state, @NotNull DamageEventProcessor damage,
                                 @NotNull SkillCooldowns cooldowns, @Assisted("cooldownPerHit") double cooldownPerHit,
                                 @Assisted("fallDamageMultiplier") double fallDamageMultiplier) {
        super(skill, levels, costs, effects, state, damage);
        this.cooldowns = cooldowns;
        this.cooldownPerHit = cooldownPerHit;
        this.fallDamageMultiplier = fallDamageMultiplier;
    }

    /** Builds it from what it rewrites and the augment tier's values. */
    @AssistedFactory
    public interface Factory {
        @NotNull AftershockInteraction create(@NotNull SeismicSlam skill,
                                              @Assisted("cooldownPerHit") double cooldownPerHit,
                                              @Assisted("fallDamageMultiplier") double fallDamageMultiplier);
    }

    @Override
    protected double fallBonusMultiplier() {
        return fallDamageMultiplier;
    }

    @Override
    protected void slammed(Player player, int level, int hits) {
        if (hits > 0) {
            cooldowns.reduceByFraction(player, skill, Math.min(1, cooldownPerHit * hits));
        }
    }
}
