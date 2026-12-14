package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.events.VelocityType;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.scheduler.BPVPTask;
import me.mykindos.betterpvp.core.scheduler.TaskScheduler;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Random;

/**
 * Wind Burst, on right click with an axe: the ranger is thrown along their look, takes no fall damage until they
 * land, and every enemy in the radius is thrown away from them and hurt. Radius and damage go through the stat lookup,
 * so Potency, Expanse and Concentrated reach it.
 */
@Singleton
public class WindBurstInteraction extends SkillInteraction<WindBurst> {

    private final Champions champions;
    private final TaskScheduler tasks;
    private final EffectManager effects;
    private final DamageEventProcessor damage;
    private final Random random = new Random();

    @Inject
    WindBurstInteraction(WindBurst skill, SkillLevelService levels, SkillCosts costs, Champions champions,
                         TaskScheduler tasks, EffectManager effects, DamageEventProcessor damage) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.champions = champions;
        this.tasks = tasks;
        this.effects = effects;
        this.damage = damage;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final Location location = player.getLocation().add(0, 1, 0);
        final double radius = skill.stat(player, SkillStat.RADIUS, skill.getRadius(level));
        final List<LivingEntity> enemies = UtilEntity.getNearbyEnemies(player, location, radius);

        final VelocityData self = new VelocityData(player.getEyeLocation().getDirection(), skill.getSelfVelocity(),
                false, skill.getYSetSelf(), skill.getYAddSelf(), skill.getYMaxSelf(), false);
        UtilVelocity.velocity(player, player, self, VelocityType.CUSTOM);
        tasks.addTask(new BPVPTask(player.getUniqueId(), uuid -> !Footing.isGrounded(uuid), uuid -> {
            if (Bukkit.getPlayer(uuid) != null) {
                effects.addEffect(player, player, EffectTypes.NO_FALL, skill.getName(), (int) skill.getFallDamageLimit(),
                        50L, true, true, Footing::isGrounded);
            }
        }, 1000));

        final double amount = skill.stat(player, SkillStat.DAMAGE, skill.getDamage(level));
        for (LivingEntity enemy : enemies) {
            final double yTranslate = location.add(0, -1, 0).getY();
            final Location enemyLocation = enemy.getLocation();
            enemyLocation.setY(yTranslate);
            final Vector direction = enemyLocation.toVector().subtract(location.toVector()).normalize();
            final VelocityData push = new VelocityData(direction, skill.getVelocity(), false, skill.getYSet(),
                    skill.getYAdd(), skill.getYMax(), true);
            UtilVelocity.velocity(enemy, player, push, VelocityType.CUSTOM);
            damage.processDamageEvent(new DamageEvent(enemy, player, null, new SkillDamageCause(skill), amount,
                    "Wind Burst"));
        }

        final int burstDuration = skill.getBurstDuration();
        new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                if (ticks > burstDuration) {
                    this.cancel();
                    return;
                }
                particles(location, (radius / burstDuration) * ticks);
                ticks++;
            }
        }.runTaskTimer(champions, 0, 1);

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BREEZE_WIND_BURST, 1.0f, 1.0f);
        return InteractionResult.Success.ADVANCE;
    }

    private void particles(@NotNull Location center, double radius) {
        for (int i = 0; i < 10; i++) {
            final double theta = Math.random() * 2 * Math.PI;
            final double phi = Math.acos(2 * Math.random() - 1);
            final double x = center.getX() + (radius * Math.sin(phi) * Math.cos(theta));
            final double y = center.getY() + (radius * Math.sin(phi) * Math.sin(theta));
            final double z = center.getZ() + (radius * Math.cos(phi));
            final Particle particle = (random.nextInt(3) < 2) ? Particle.CLOUD : Particle.GUST;
            center.getWorld().spawnParticle(particle, new Location(center.getWorld(), x, y, z), 0, 0, 0, 0,
                    skill.getParticleSpeed());
        }
    }
}
