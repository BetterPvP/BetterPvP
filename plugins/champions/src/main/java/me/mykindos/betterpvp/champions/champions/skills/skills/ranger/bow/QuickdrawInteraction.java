package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedFactory;
import dagger.assisted.AssistedInject;
import me.mykindos.betterpvp.champions.champions.skills.charges.SkillCooldowns;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Quickdraw (CLANS-301), the skill-specific override of Tri-Shot: each trident hit takes {@code cooldown-per-hit}
 * seconds off Tri-Shot's cooldown.
 * <p>
 * The cooldown only starts once the last trident is thrown, so a hit that lands while the volley is still readied is
 * kept and taken off as soon as the cooldown starts. Everything else is Tri-Shot's.
 * <p>
 * Only the player with the crystal in their held bow gets this; everyone else's Tri-Shot is Tri-Shot.
 */
public class QuickdrawInteraction extends TriShotInteraction {

    /** Seconds earned by hits while the volley was still readied, taken off when its cooldown starts. */
    static final ActorKey<Double> BANKED = ActorKey.of("quickdraw:banked");

    private final ActorStateStore state;
    private final SkillCooldowns cooldowns;
    private final double secondsPerHit;

    @AssistedInject
    public QuickdrawInteraction(@Assisted @NotNull TriShotInteraction triShot, @NotNull SkillLevelService levels,
                                @NotNull SkillCosts costs, @NotNull ActorStateStore state,
                                @NotNull SkillProjectiles projectiles, @NotNull DamageEventProcessor damage,
                                @NotNull SkillCooldowns cooldowns, @Assisted double secondsPerHit) {
        super(triShot.getSkill(), levels, costs, state, projectiles, damage);
        this.state = state;
        this.cooldowns = cooldowns;
        this.secondsPerHit = secondsPerHit;
    }

    /** Builds it from what it rewrites and the augment tier's values. */
    @AssistedFactory
    public interface Factory {
        @NotNull QuickdrawInteraction create(@NotNull TriShotInteraction triShot, double secondsPerHit);
    }

    /** @return seconds each hit takes off the cooldown */
    public double getSecondsPerHit() {
        return secondsPerHit;
    }

    @Override
    protected void tridentLanded(@NotNull Player player, int level, @NotNull Thrown thrown) {
        if (secondsPerHit <= 0) {
            return;
        }
        if (state.get(player.getUniqueId(), TriShot.VOLLEY).isPresent()) {
            // No cooldown yet: keep it for when the volley is thrown
            state.set(player.getUniqueId(), BANKED,
                    state.get(player.getUniqueId(), BANKED).orElse(0.0) + secondsPerHit);
            return;
        }
        cooldowns.reduce(player, skill, secondsPerHit);
    }

    @Override
    protected void volleyThrown(@NotNull Player player, int level) {
        state.remove(player.getUniqueId(), BANKED).ifPresent(seconds -> cooldowns.reduce(player, skill, seconds));
    }
}
