package me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedFactory;
import dagger.assisted.AssistedInject;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.interaction.WrappingSkillInteraction;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Shockwave (CLANS-300), the skill-specific override of Hilt Smash: the smash is Hilt Smash's, and when it lands a
 * shockwave goes out from the enemy hit. Every other enemy within {@code radius} blocks of them takes {@code damage}
 * of the smash's damage and is knocked away from them.
 * <p>
 * Only the player with the crystal in their held sword gets this; everyone else's Hilt Smash is Hilt Smash.
 */
public class ShockwaveInteraction extends WrappingSkillInteraction<HiltSmash> {

    /** How hard the wave knocks enemies back. */
    static final double KNOCKBACK = 1.2;

    private final HiltSmashInteraction hiltSmash;
    private final DamageEventProcessor damage;
    @Getter
    private final double radius;
    @Getter
    private final double damageShare;

    @AssistedInject
    public ShockwaveInteraction(@Assisted @NotNull HiltSmashInteraction hiltSmash, @NotNull DamageEventProcessor damage,
                                @Assisted("radius") double radius, @Assisted("damageShare") double damageShare) {
        super(hiltSmash);
        this.hiltSmash = hiltSmash;
        this.damage = damage;
        this.radius = radius;
        this.damageShare = damageShare;
    }

    /** Builds it from what it rewrites and the augment tier's values. */
    @AssistedFactory
    public interface Factory {
        @NotNull ShockwaveInteraction create(@NotNull HiltSmashInteraction hiltSmash, @Assisted("radius") double radius,
                                             @Assisted("damageShare") double damageShare);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final LivingEntity hit = hiltSmash.smash(player, level, context.getOrNull(InputMeta.TARGET));
        if (hit != null) {
            shockwave(player, level, hit);
        }
        return InteractionResult.Success.ADVANCE;
    }

    /**
     * The wave from {@code centre}, the enemy smashed: hits every other enemy around them.
     *
     * @return the enemies the wave hit
     */
    List<LivingEntity> shockwave(Player player, int level, LivingEntity centre) {
        return wave(player, level, centre, UtilEntity.getNearbyEnemies(player, centre.getLocation(), radius));
    }

    /**
     * The wave from {@code centre} reaching {@code enemies}, the enemies around them.
     *
     * @return the enemies the wave hit: all of them but the one smashed and the knight
     */
    List<LivingEntity> wave(Player player, int level, LivingEntity centre, List<LivingEntity> enemies) {
        final double waveDamage = skill.getDamage(level) * damageShare;
        final List<LivingEntity> hit = new ArrayList<>();
        for (LivingEntity target : enemies) {
            if (target.equals(centre) || target.equals(player)) {
                continue;
            }
            hit.add(target);
            Vector away = target.getLocation().toVector().subtract(centre.getLocation().toVector()).setY(0);
            if (away.lengthSquared() < 1e-6) {
                away = player.getLocation().getDirection().setY(0);
            }
            UtilVelocity.velocity(target, player, new VelocityData(away.normalize(), KNOCKBACK, true, 0, 0.4, 0.8, true));
            damage.processDamageEvent(new DamageEvent(target, player, null, new SkillDamageCause(skill), waveDamage,
                    "Shockwave"));
        }

        centre.getWorld().playSound(centre.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 0.6F, 1.4F);
        Particle.SWEEP_ATTACK.builder()
                .count(12)
                .offset(radius / 2, 0.1, radius / 2)
                .location(centre.getLocation().add(0, 0.3, 0))
                .receivers(60)
                .spawn();
        return hit;
    }
}
