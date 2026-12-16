package me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilVelocity;
import me.mykindos.betterpvp.core.utilities.math.VelocityData;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;

/**
 * Whirlwind Sword, on right click with a sword: every enemy in sight within the radius is thrown away from the brute
 * and damaged, and a whirlwind of particles closes in on where they stood. The listener skill's {@code activate},
 * unchanged; the radius and damage go through the stat lookup.
 */
@Singleton
public class WhirlwindSwordInteraction extends SkillInteraction<WhirlwindSword> {

    private final Champions champions;
    private final DamageEventProcessor damageEventProcessor;

    @Inject
    WhirlwindSwordInteraction(WhirlwindSword skill, SkillLevelService levels, SkillCosts costs, Champions champions,
                              DamageEventProcessor damageEventProcessor) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.champions = champions;
        this.damageEventProcessor = damageEventProcessor;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        whirl(player, level, 1.0);
        createWhirlwind(player, skill.stat(player, SkillStat.RADIUS, skill.getDistance(level)));
        return InteractionResult.Success.ADVANCE;
    }

    /**
     * Throws every enemy in sight within the radius away and damages them.
     *
     * @param damageShare what share of the skill's damage each one takes
     */
    void whirl(Player player, int level, double damageShare) {
        final double radius = skill.stat(player, SkillStat.RADIUS, skill.getDistance(level));
        final double damage = skill.stat(player, SkillStat.DAMAGE, skill.getDamage(level)) * damageShare;
        for (LivingEntity target : UtilEntity.getNearbyEnemies(player, player.getLocation(), radius)) {
            if (target.getName().equalsIgnoreCase(player.getName()) || !player.hasLineOfSight(target)) {
                continue;
            }

            VelocityData velocityData = new VelocityData(UtilVelocity.getTrajectory(target, player), 1.0D, true, 0.0D, 0.25D, 4.0D, true);
            UtilVelocity.velocity(target, player, velocityData);
            damageEventProcessor.processDamageEvent(new DamageEvent(target, player, null,
                    new SkillDamageCause(skill), damage, skill.getName()));
            UtilMessage.message(target, skill.getName(), "champions.skill.brute.whirlwind-sword.hit-by",
                    Component.text(player.getName(), NamedTextColor.GREEN), skill.getDisplayName().color(NamedTextColor.GREEN));
        }
    }

    /**
     * Three spirals of particles closing in on where the brute stood, over half a second.
     */
    void createWhirlwind(Player player, double initialRadius) {
        Location center = player.getLocation();
        int numSpirals = 3;
        int points = 100;
        double spiralDurationTicks = 10;
        double increment = points / spiralDurationTicks;
        int particlesPerTick = 10;

        new BukkitRunnable() {
            double i = 0;

            @Override
            public void run() {
                if (i >= points) {
                    this.cancel();
                    return;
                }

                for (int p = 0; p < particlesPerTick; p++) {
                    double progress = (i + p * increment / particlesPerTick) % points;
                    for (int spiral = 0; spiral < numSpirals; spiral++) {
                        double startAngle = spiral * Math.PI * 2 / numSpirals;
                        double angle = 2 * Math.PI * progress / points + startAngle;

                        double radius = initialRadius * (1 - progress / points);
                        double x = Math.sin(angle) * radius;
                        double z = Math.cos(angle) * radius;

                        Location particleLocation = center.clone().add(x, 1, z);
                        center.getWorld().spawnParticle(Particle.FIREWORK, particleLocation, 1, 0, 0, 0, 0);
                    }
                }

                center.getWorld().playSound(center, Sound.BLOCK_WOOL_STEP, 2f, 1f);
                i += increment;
            }
        }.runTaskTimer(champions, 0, 1);
    }
}
