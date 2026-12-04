package me.mykindos.betterpvp.champions.champions.skills.interaction.projectile;

import me.mykindos.betterpvp.core.utilities.UtilEntity;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Comparator;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;

/**
 * The Chain augment's jumps (CLANS-220), shared by every projectile skill: after a projectile hits, its effect jumps
 * on to the nearest enemy within {@link ProjectileModifiers#chainRange()} that it hasn't hit yet, up to
 * {@link ProjectileModifiers#chains()} times, each jump at {@link ProjectileModifiers#chainStrength()} of the one
 * before. The skill says what a jump does to the target (usually its hit with less damage).
 */
public final class ProjectileChain {

    private ProjectileChain() {
    }

    /**
     * Jump on from a target the projectile just hit.
     *
     * @param caster    who fired it
     * @param from      the target it hit
     * @param damage    what the hit on {@code from} dealt
     * @param modifiers the use's modifiers, for the jumps, range and strength
     * @param hits      the targets already hit, which are skipped; each jump's target is added
     * @param strike    what a jump does: the target and the damage it deals
     */
    public static void jump(@NotNull Player caster, @NotNull LivingEntity from, double damage,
                            @NotNull ProjectileModifiers modifiers, @NotNull Set<UUID> hits,
                            @NotNull BiConsumer<@NotNull LivingEntity, @NotNull Double> strike) {
        LivingEntity current = from;
        double strength = damage;
        for (int jump = 0; jump < modifiers.chains(); jump++) {
            final LivingEntity next = nearest(current.getLocation(),
                    UtilEntity.getNearbyEnemies(caster, current.getLocation(), modifiers.chainRange()), hits);
            if (next == null) {
                return;
            }
            hits.add(next.getUniqueId());
            strength *= modifiers.chainStrength();
            drawJump(current.getEyeLocation(), next.getEyeLocation());
            strike.accept(next, strength);
            current = next;
        }
    }

    /**
     * @return the candidate nearest to {@code location} that is not in {@code hits} and still alive, or null
     */
    public static @Nullable LivingEntity nearest(@NotNull Location location,
                                                 @NotNull Collection<? extends LivingEntity> candidates,
                                                 @NotNull Set<UUID> hits) {
        return candidates.stream()
                .filter(candidate -> !candidate.isDead() && !hits.contains(candidate.getUniqueId()))
                .min(Comparator.comparingDouble(candidate -> candidate.getLocation().distanceSquared(location)))
                .orElse(null);
    }

    private static void drawJump(Location from, Location to) {
        final Vector step = to.toVector().subtract(from.toVector());
        final double distance = step.length();
        if (distance <= 0) {
            return;
        }
        step.normalize().multiply(0.3);
        final Location point = from.clone();
        for (double travelled = 0; travelled < distance; travelled += 0.3) {
            Particle.ELECTRIC_SPARK.builder().location(point).count(1).receivers(60).spawn();
            point.add(step);
        }
    }
}
