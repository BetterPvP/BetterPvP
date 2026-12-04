package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow;

import com.destroystokyo.paper.ParticleBuilder;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrowSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrows;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.events.VelocityType;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.List;

import static org.bukkit.event.entity.EntityDamageEvent.DamageCause.PROJECTILE;

/**
 * Explosive Arrow, on left click with a bow: the next arrow explodes where it lands, damaging and throwing back every
 * enemy in the radius, and the ranger too if they are inside it.
 * <p>
 * The listener kept the arrow in a map and exploded it from a {@code ProjectileHitEvent} handler, a tick later. Here the
 * arrow is on the shared projectile path for prepared arrows, so Multishot, Pierce and Chain work on it (each arrow of
 * a shot explodes where it lands), and the explosion is {@link #landed}. Damage and radius go through the stat lookup,
 * so Potency, Expanse and Concentrated reach it.
 */
@Singleton
public class ExplosiveArrowInteraction extends PreparedArrowSkillInteraction<ExplosiveArrow> {

    protected final Champions champions;
    protected final DamageEventProcessor damage;

    @Inject
    public ExplosiveArrowInteraction(ExplosiveArrow skill, SkillLevelService levels, SkillCosts costs,
                                     PreparedArrows arrows, Champions champions, DamageEventProcessor damage) {
        super(skill, levels, costs, arrows);
        this.champions = champions;
        this.damage = damage;
    }

    /**
     * The arrow's hit does nothing more than the explosion where it lands.
     */
    @Override
    protected void hit(@NotNull Player caster, @NotNull LivingEntity target, int level) {
    }

    @Override
    protected boolean reactsToLanding() {
        return true;
    }

    @Override
    protected void landed(@NotNull Player caster, int level, @NotNull Arrow arrow, @NotNull ProjectileHitEvent event) {
        final Location location = arrow.getLocation();
        caster.getWorld().playSound(location, Sound.ENTITY_GENERIC_EXPLODE, 1.0F, 1.0F);
        // A tick later, or the knockback doesn't take
        UtilServer.runTaskLater(champions, () -> explode(caster, location, level), 1);
    }

    /**
     * The explosion at {@code location}: the skill's damage to every enemy in its radius, and its knockback.
     */
    protected void explode(@NotNull Player caster, @NotNull Location location, int level) {
        burst(caster, location, skill.stat(caster, SkillStat.RADIUS, skill.getRadius(level)),
                skill.stat(caster, SkillStat.DAMAGE, skill.getDamage(level)));
        Particle.EXPLOSION_EMITTER.builder()
                .location(location)
                .receivers(60)
                .spawn();
    }

    /**
     * Damages and throws back every enemy within {@code radius} of {@code location}, and throws the caster back if they
     * are inside it too.
     */
    protected void burst(@NotNull Player caster, @NotNull Location location, double radius, double amount) {
        final List<LivingEntity> enemies = UtilEntity.getNearbyEnemies(caster, location, radius);
        final Location center = location.clone().add(0, -2, 0);
        for (LivingEntity enemy : enemies) {
            knockBack(enemy, caster, center);
            damage.processDamageEvent(new DamageEvent(enemy,
                    caster,
                    null,
                    new SkillDamageCause(skill).withBukkitCause(PROJECTILE),
                    amount,
                    skill.getName()));
        }
        if (location.getWorld() == caster.getWorld() && location.distance(caster.getLocation()) <= radius) {
            knockBack(caster, caster, center);
        }
    }

    private void knockBack(@NotNull LivingEntity entity, @NotNull Player caster, @NotNull Location center) {
        final Vector direction = entity.getLocation().toVector().subtract(center.toVector()).normalize();
        final VelocityData velocity = new VelocityData(direction, skill.getVelocityMultiplier(), false, 0.0D,
                skill.getYAdd(), skill.getYMax(), skill.isGroundBoost());
        UtilVelocity.velocity(entity, caster, velocity, VelocityType.CUSTOM);
    }

    @Override
    protected void trail(@NotNull Location location) {
        new ParticleBuilder(Particle.POOF)
                .location(location)
                .count(1)
                .offset(0.1, 0.1, 0.1)
                .speed(0)
                .receivers(60)
                .spawn();
    }
}
