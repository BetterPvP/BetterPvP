package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedFactory;
import dagger.assisted.AssistedInject;
import lombok.Getter;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrows;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Cluster Bomb (CLANS-220), the skill-specific override of Explosive Arrow: the arrow explodes where it lands as
 * Explosive Arrow does, then scatters {@code bomblets} bomblets around the blast. Each goes off {@code delay} seconds
 * later in a smaller blast ({@code radius-multiplier} of the explosion's radius) dealing {@code damage} of the
 * explosion's damage to every enemy in it, with the same knockback. Each bomblet is thrown out of the blast on an arc
 * over the delay and goes off on the ground where it lands.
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
    /** How high above the straight line the bomblets fly, at the top of their arc. */
    static final double ARC_HEIGHT = 1.5;
    /** How far above the arrow the bomblets are thrown from, so they don't start inside the block it hit. */
    static final double LIFT = 0.5;
    /** How many blocks up and down a bomblet looks for ground to land on. */
    static final int CLIMB = 1;
    static final int DROP = 4;

    private final int bomblets;
    private final double delaySeconds;
    private final double damageShare;
    private final double radiusMultiplier;

    @AssistedInject
    public ClusterBombInteraction(@Assisted @NotNull ExplosiveArrowInteraction explosiveArrow,
                                  @NotNull SkillLevelService levels, @NotNull SkillCosts costs,
                                  @NotNull PreparedArrows arrows, @NotNull Champions champions,
                                  @NotNull DamageEventProcessor damage, @Assisted int bomblets,
                                  @Assisted("delaySeconds") double delaySeconds,
                                  @Assisted("damageShare") double damageShare,
                                  @Assisted("radiusMultiplier") double radiusMultiplier) {
        super(explosiveArrow.getSkill(), levels, costs, arrows, champions, damage);
        this.bomblets = bomblets;
        this.delaySeconds = delaySeconds;
        this.damageShare = damageShare;
        this.radiusMultiplier = radiusMultiplier;
    }

    /** Builds it from what it rewrites and the augment tier's values. */
    @AssistedFactory
    public interface Factory {
        @NotNull ClusterBombInteraction create(@NotNull ExplosiveArrowInteraction explosiveArrow, int bomblets,
                                               @Assisted("delaySeconds") double delaySeconds,
                                               @Assisted("damageShare") double damageShare,
                                               @Assisted("radiusMultiplier") double radiusMultiplier);
    }

    @Override
    protected void explode(@NotNull Player caster, @NotNull Location location, int level) {
        super.explode(caster, location, level);
        final double radius = skill.stat(caster, SkillStat.RADIUS, skill.getRadius(level));
        final double amount = skill.stat(caster, SkillStat.DAMAGE, skill.getDamage(level)) * damageShare;
        final double bombletRadius = radius * radiusMultiplier;
        final long flight = Math.max(1L, Math.round(delaySeconds * 20));
        final Location from = location.clone().add(0, LIFT, 0);
        final List<Location> landings = new ArrayList<>(bomblets);
        for (Location spot : scatter(location, radius * SCATTER, bomblets)) {
            landings.add(landing(spot));
        }

        // Each bomblet is thrown out of the blast on an arc and goes off where it lands, once the delay has passed
        new BukkitRunnable() {
            private long tick = 0;

            @Override
            public void run() {
                tick++;
                if (!caster.isOnline()) {
                    cancel();
                    return;
                }
                if (tick < flight) {
                    for (Location landing : landings) {
                        flying(arc(from, landing, (double) tick / flight, ARC_HEIGHT));
                    }
                    return;
                }
                cancel();
                for (Location landing : landings) {
                    bomblet(caster, landing, bombletRadius, amount);
                }
            }
        }.runTaskTimer(champions, 0L, 1L);
    }

    /**
     * A bomblet in the air at {@code at}.
     */
    private void flying(@NotNull Location at) {
        Particle.FLAME.builder().location(at).count(2).offset(0.05, 0.05, 0.05).speed(0).receivers(60).spawn();
        Particle.LARGE_SMOKE.builder().location(at).count(1).offset(0.05, 0.05, 0.05).speed(0).receivers(60).spawn();
    }

    /**
     * One bomblet going off at {@code spot}: a blast as wide as its radius, its sound, and its damage.
     */
    void bomblet(@NotNull Player caster, @NotNull Location spot, double radius, double amount) {
        spot.getWorld().playSound(spot, Sound.ENTITY_GENERIC_EXPLODE, 0.6F, 1.6F);
        final double spread = Math.max(0.2, radius * 0.3);
        Particle.EXPLOSION.builder()
                .location(spot.clone().add(0, 0.5, 0))
                .count(3)
                .offset(spread, 0.2, spread)
                .speed(0)
                .receivers(60)
                .spawn();
        Particle.LAVA.builder().location(spot).count(4).offset(0.2, 0.1, 0.2).receivers(60).spawn();
        burst(caster, spot, radius, amount);
    }

    /**
     * @return where on the ground a bomblet thrown at {@code spot} comes down: the first open block with something
     * solid under it, from {@link #CLIMB} blocks above the spot down to {@link #DROP} below it, so a bomblet doesn't go
     * off inside a block or in the air on uneven ground; the spot itself if there is no such block
     */
    static @NotNull Location landing(@NotNull Location spot) {
        final World world = spot.getWorld();
        final int x = spot.getBlockX();
        final int z = spot.getBlockZ();
        for (int y = spot.getBlockY() + CLIMB; y >= spot.getBlockY() - DROP; y--) {
            if (!world.getBlockAt(x, y, z).isSolid() && world.getBlockAt(x, y - 1, z).isSolid()) {
                return new Location(world, spot.getX(), y + 0.1, spot.getZ());
            }
        }
        return spot.clone();
    }

    /**
     * @return where a bomblet thrown from {@code from} to {@code to} is at {@code progress} (0 to 1) of its flight, on
     * an arc peaking {@code height} blocks above the straight line between them
     */
    static @NotNull Location arc(@NotNull Location from, @NotNull Location to, double progress, double height) {
        final double t = Math.clamp(progress, 0.0, 1.0);
        final Vector along = to.toVector().subtract(from.toVector()).multiply(t);
        return from.clone().add(along).add(0, 4 * height * t * (1 - t), 0);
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
