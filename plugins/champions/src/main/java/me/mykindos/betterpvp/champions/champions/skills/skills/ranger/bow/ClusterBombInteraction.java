package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow;

import lombok.Getter;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrows;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Cluster Bomb (CLANS-220), the skill-specific override of Explosive Arrow: the arrow explodes where it lands as
 * Explosive Arrow does, then scatters {@code bomblets} bomblets around the blast. Each goes off {@code delay} seconds
 * later in a smaller blast ({@code radius-multiplier} of the explosion's radius) dealing {@code damage} of the
 * explosion's damage to every enemy in it, with the same knockback.
 * <p>
 * It is a whole Explosive Arrow behaviour of its own, so the shot, the trail and the projectile augments are
 * Explosive Arrow's: a Multishot shot drops a cluster where each arrow lands. The bomblets read the explosion's damage
 * and radius through the stat lookup, so Potency and Expanse grow them with it.
 * <p>
 * Only the player with the crystal in their held bow gets this; everyone else's Explosive Arrow is Explosive Arrow.
 */
@Getter
public class ClusterBombInteraction extends ExplosiveArrowInteraction {

    /** How far from the blast the bomblets land, as a share of its radius. */
    static final double SCATTER = 0.6;

    private final int bomblets;
    private final double delaySeconds;
    private final double damageShare;
    private final double radiusMultiplier;

    public ClusterBombInteraction(@NotNull ExplosiveArrowInteraction explosiveArrow, @NotNull SkillLevelService levels,
                                  @NotNull SkillCosts costs, @NotNull PreparedArrows arrows,
                                  @NotNull Champions champions, @NotNull DamageEventProcessor damage, int bomblets,
                                  double delaySeconds, double damageShare, double radiusMultiplier) {
        super(explosiveArrow.getSkill(), levels, costs, arrows, champions, damage);
        this.bomblets = bomblets;
        this.delaySeconds = delaySeconds;
        this.damageShare = damageShare;
        this.radiusMultiplier = radiusMultiplier;
    }

    @Override
    protected void explode(@NotNull Player caster, @NotNull Location location, int level) {
        super.explode(caster, location, level);
        final double radius = skill.stat(caster, SkillStat.RADIUS, skill.getRadius(level));
        final double amount = skill.stat(caster, SkillStat.DAMAGE, skill.getDamage(level)) * damageShare;
        final List<Location> spots = scatter(location, radius * SCATTER, bomblets);
        for (Location spot : spots) {
            Particle.LARGE_SMOKE.builder().location(spot).count(4).offset(0.2, 0.2, 0.2).speed(0).receivers(60).spawn();
        }
        UtilServer.runTaskLater(champions, () -> {
            if (!caster.isOnline()) {
                return;
            }
            for (Location spot : spots) {
                bomblet(caster, spot, radius * radiusMultiplier, amount);
            }
        }, Math.max(1L, Math.round(delaySeconds * 20)));
    }

    /**
     * One bomblet going off at {@code spot}.
     */
    void bomblet(@NotNull Player caster, @NotNull Location spot, double radius, double amount) {
        spot.getWorld().playSound(spot, Sound.ENTITY_GENERIC_EXPLODE, 0.6F, 1.6F);
        Particle.EXPLOSION.builder().location(spot).receivers(60).spawn();
        burst(caster, spot, radius, amount);
    }

    /**
     * @return {@code count} spots evenly around {@code center}, {@code distance} blocks out on the level
     */
    static @NotNull List<Location> scatter(@NotNull Location center, double distance, int count) {
        final List<Location> spots = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            final double angle = 2 * Math.PI * i / count;
            spots.add(center.clone().add(new Vector(Math.cos(angle) * distance, 0, Math.sin(angle) * distance)));
        }
        return spots;
    }
}
