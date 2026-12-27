package me.mykindos.betterpvp.core.mob;

import dev.brauw.golem.api.mob.Mob;
import lombok.experimental.UtilityClass;
import org.bukkit.Location;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.util.Vector;

/** Arrows that mobs shoot. */
@UtilityClass
public class MobArrows {

    /** How much faster an arrow falls with each tick, in blocks a tick. */
    private static final double GRAVITY = 0.05;

    /**
     * Shoots an arrow from a mob's eyes at the middle of somebody. It points where it flies from the start, and is aimed
     * higher the further it has to go, so that it doesn't land before them.
     *
     * @param speed  in blocks a tick, 1.6 for the game's own skeletons and 3 for a bow that is drawn all the way
     * @param damage what it does at that speed. Where Champions runs, every arrow does the damage of its bows instead.
     */
    public static Arrow shoot(Mob mob, LivingEntity target, double speed, double damage) {
        final Location from = mob.getEntity().getEyeLocation();
        final Vector way = target.getLocation().add(0, target.getHeight() / 2, 0).subtract(from).toVector();
        final double ticks = way.length() / speed;
        way.setY(way.getY() + GRAVITY * ticks * ticks / 2);
        final Arrow arrow = from.getWorld().spawnArrow(from, way, (float) speed, 0);
        arrow.setShooter(mob.getEntity());
        arrow.setDamage(damage / speed);
        arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
        return arrow;
    }
}
