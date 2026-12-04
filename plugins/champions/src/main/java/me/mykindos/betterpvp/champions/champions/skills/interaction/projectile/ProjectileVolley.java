package me.mykindos.betterpvp.champions.champions.skills.interaction.projectile;

import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

/**
 * The shared launch path of projectile skills: one use fires {@link ProjectileModifiers#count()} projectiles, spread
 * evenly over a cone of {@link ProjectileModifiers#spread()} degrees around where the caster aims, by calling the
 * skill's {@link ProjectileSkill#launch} once per direction.
 */
public final class ProjectileVolley {

    private static final Vector UP = new Vector(0, 1, 0);
    private static final Vector ACROSS = new Vector(1, 0, 0);

    private ProjectileVolley() {
    }

    /**
     * Fire one use of a projectile skill.
     *
     * @param skill     the skill, fired once per direction
     * @param player    the caster
     * @param level     the level the skill runs at
     * @param aim       where the caster aims
     * @param modifiers how many projectiles, their spread, and what each carries
     * @param <P>       what one launch produces
     * @return what was fired, centre first, leaving out launches that fired nothing
     */
    public static <P> @NotNull List<P> fire(@NotNull ProjectileSkill<P> skill, @NotNull Player player, int level,
                                            @NotNull Vector aim, @NotNull ProjectileModifiers modifiers) {
        final List<Vector> directions = directions(aim, modifiers.count(), modifiers.spread());
        final List<P> fired = new ArrayList<>(directions.size());
        for (Vector direction : directions) {
            final P launched = skill.launch(player, level, direction, modifiers);
            if (launched != null) {
                fired.add(launched);
            }
        }
        return fired;
    }

    /**
     * The directions of a volley: {@code count} unit vectors spread evenly, side to side as the caster sees it, over
     * {@code spread} degrees centred on {@code aim}. They come centre first and then outwards, so the first is where
     * the caster aims whenever the count is odd.
     *
     * @param aim    where the caster aims; it need not be a unit vector
     * @param count  how many directions, at least 1
     * @param spread the whole cone in degrees; unused for a single direction
     * @return the directions, each a new unit vector
     */
    public static @NotNull List<Vector> directions(@NotNull Vector aim, int count, double spread) {
        if (count < 1) {
            throw new IllegalArgumentException("count must be at least 1: " + count);
        }
        final Vector forward = aim.clone().normalize();
        if (count == 1 || spread == 0) {
            return IntStream.range(0, count).mapToObj(i -> forward.clone()).toList();
        }

        // Turn about the caster's own "up", so the cone fans out side to side even when they aim up or down. Aiming
        // straight up or down has no side to side, so any axis across the aim will do
        final Vector right = forward.clone().crossProduct(UP);
        final Vector axis = right.lengthSquared() < 1.0E-6 ? ACROSS.clone() : right.crossProduct(forward).normalize();
        final double step = spread / (count - 1);
        return IntStream.range(0, count)
                .mapToObj(i -> -spread / 2 + i * step)
                .sorted(Comparator.comparingDouble(Math::abs))
                .map(angle -> forward.clone().rotateAroundAxis(axis, Math.toRadians(angle)).normalize())
                .toList();
    }
}
