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
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.state.ActorKey;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.scheduler.TaskScheduler;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Rampage (CLANS-300), the skill-specific override of Takedown: the lunge goes {@code velocity-increase} further, and
 * doesn't stop at the first enemy. It takes down each enemy it runs into, once, until the brute lands. The first
 * enemy it hits takes {@code cooldown-on-hit} of the full cooldown off Takedown's cooldown.
 * <p>
 * The lunge is Takedown's own code on its own actor state; this changes its hooks, and keeps the enemies the lunge
 * has hit in the actor scope under {@link #HIT}. Only the player with the crystal in their held axe gets this;
 * everyone else's Takedown is Takedown.
 */
public class RampageInteraction extends TakedownInteraction {

    /** The enemies the lunge in progress has hit. */
    static final ActorKey<Set<UUID>> HIT = ActorKey.of("rampage:hit");

    private final ActorStateStore state;
    private final SkillCooldowns cooldowns;
    @Getter
    private final double velocityIncrease;
    @Getter
    private final double cooldownOnHit;

    @AssistedInject
    public RampageInteraction(@Assisted @NotNull Takedown skill, @NotNull SkillLevelService levels,
                              @NotNull SkillCosts costs, @NotNull TaskScheduler scheduler,
                              @NotNull EffectManager effects, @NotNull ActorStateStore state,
                              @NotNull DamageEventProcessor damage, @NotNull SkillCooldowns cooldowns,
                              @Assisted("velocityIncrease") double velocityIncrease,
                              @Assisted("cooldownOnHit") double cooldownOnHit) {
        super(skill, levels, costs, scheduler, effects, state, damage);
        this.state = state;
        this.cooldowns = cooldowns;
        this.velocityIncrease = velocityIncrease;
        this.cooldownOnHit = cooldownOnHit;
    }

    /** Builds it from what it rewrites and the augment tier's values. */
    @AssistedFactory
    public interface Factory {
        @NotNull RampageInteraction create(@NotNull Takedown skill,
                                           @Assisted("velocityIncrease") double velocityIncrease,
                                           @Assisted("cooldownOnHit") double cooldownOnHit);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        state.set(player.getUniqueId(), HIT, new HashSet<>());
        return super.start(player, level, context);
    }

    @Override
    protected double velocityStrength() {
        return super.velocityStrength() * (1 + velocityIncrease);
    }

    @Override
    protected boolean canHit(@NotNull Player player, @NotNull LivingEntity target) {
        return !hits(player).contains(target.getUniqueId());
    }

    /**
     * Takes {@code target} down and keeps going. The first hit of the lunge cuts the cooldown.
     *
     * @return false: the lunge only ends on landing
     */
    @Override
    protected boolean collide(@NotNull Player player, int level, @NotNull LivingEntity target) {
        final Set<UUID> hits = hits(player);
        if (!hits.add(target.getUniqueId())) {
            return false;
        }
        doTakedown(player, level, target);
        if (hits.size() == 1) {
            cooldowns.reduceByFraction(player, skill, cooldownOnHit);
        }
        return false;
    }

    private Set<UUID> hits(Player player) {
        return state.get(player.getUniqueId(), HIT).orElseGet(() -> {
            final Set<UUID> hits = new HashSet<>();
            state.set(player.getUniqueId(), HIT, hits);
            return hits;
        });
    }
}
