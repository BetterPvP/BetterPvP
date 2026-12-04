package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow;

import com.destroystokyo.paper.ParticleBuilder;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrowSkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrows;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.scheduler.BPVPTask;
import me.mykindos.betterpvp.core.scheduler.TaskScheduler;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

/**
 * Roped Arrow, on left click with a bow: the next arrow pulls the ranger towards where it lands, and spares them the
 * fall damage of the landing.
 * <p>
 * The listener pulled from a {@code ProjectileHitEvent} handler; here that is {@link #landed}, and the arrow is on the
 * shared projectile path for prepared arrows, so Pierce and Chain work on it. It fires only its one arrow: Multishot
 * doesn't apply ({@link #allowsExtraProjectiles}), since with several arrows pulling in turn the ranger couldn't tell
 * which one would take them.
 */
@Singleton
public class RopedArrowInteraction extends PreparedArrowSkillInteraction<RopedArrow> {

    private final TaskScheduler tasks;
    private final EffectManager effects;

    @Inject
    RopedArrowInteraction(RopedArrow skill, SkillLevelService levels, SkillCosts costs, PreparedArrows arrows,
                          TaskScheduler tasks, EffectManager effects) {
        super(skill, levels, costs, arrows);
        this.tasks = tasks;
        this.effects = effects;
    }

    /**
     * The arrow's hit does nothing more; the pull is where it lands.
     */
    @Override
    protected void hit(@NotNull Player caster, @NotNull LivingEntity target, int level) {
    }

    /**
     * One arrow, one pull: several would each pull the ranger in turn, to wherever the last one landed.
     */
    @Override
    public boolean allowsExtraProjectiles() {
        return false;
    }

    @Override
    protected boolean reactsToLanding() {
        return true;
    }

    @Override
    protected void landed(@NotNull Player caster, int level, @NotNull Arrow arrow, @NotNull ProjectileHitEvent event) {
        final Vector trajectory = UtilVelocity.getTrajectory(caster, arrow);
        final VelocityData velocity = new VelocityData(trajectory, skill.getVelocityStrength(), false, 0.0D, 0.5D, 1.2D,
                true);
        UtilVelocity.velocity(caster, null, velocity);
        arrow.getWorld().playSound(arrow.getLocation(), Sound.ENTITY_BLAZE_AMBIENT, 2.5F, 2.0F);
        tasks.addTask(new BPVPTask(caster.getUniqueId(), uuid -> !Footing.isGrounded(uuid), uuid -> {
            if (Bukkit.getPlayer(uuid) != null) {
                effects.addEffect(caster, caster, EffectTypes.NO_FALL, skill.getName(), (int) skill.getFallDamageLimit(),
                        50L, true, true, Footing::isGrounded);
            }
        }, 1000));
    }

    @Override
    protected void trail(@NotNull Location location) {
        new ParticleBuilder(Particle.DUST)
                .location(location)
                .count(1)
                .offset(0.1, 0.1, 0.1)
                .speed(0)
                .receivers(60)
                .data(new Particle.DustOptions(Color.fromRGB(255, 255, 255), 1))
                .spawn();
    }
}
