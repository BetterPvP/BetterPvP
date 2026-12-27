package me.mykindos.betterpvp.core.world.settler.presence;

import org.bukkit.Location;
import org.bukkit.entity.Mob;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A settler's walk to one point. It searches for a way again when it has none or the body stops moving, and is lost after
 * too many searches. Its times are counted in calls of {@link #walk}, which a move makes ten times a second.
 */
final class Trip {

    enum Progress { WALKING, ARRIVED, LOST }

    private static final double ARRIVAL_RADIUS = 1.5;
    private static final double ARRIVAL_HEIGHT = 2.5;
    private static final int SEARCH_PAUSE = 5;
    private static final int STUCK_AFTER = 50;
    private static final double STUCK_DISTANCE = 0.05;
    private static final int MAX_SEARCHES = 20;

    private final SettlerNPC settler;
    private final Mob body;
    private final Location destination;
    private final double speed;
    private int searches;
    private int pause;
    private int stuck;
    @Nullable private Location stuckAt;

    /** Sets off at once. */
    Trip(@NotNull SettlerNPC settler, @NotNull Location destination, double speed) {
        this.settler = settler;
        this.body = settler.getBody();
        this.destination = destination.clone();
        this.speed = speed;
        search();
    }

    @NotNull Progress walk() {
        if (hasArrived()) {
            return Progress.ARRIVED;
        }
        if (pause > 0) {
            pause--;
        } else if (body.getPathfinder().getCurrentPath() == null) {
            return search();
        }

        final Location at = body.getLocation();
        if (stuckAt == null || at.distanceSquared(stuckAt) > STUCK_DISTANCE * STUCK_DISTANCE) {
            stuckAt = at;
            stuck = 0;
        } else if (++stuck >= STUCK_AFTER) {
            return search();
        }
        return Progress.WALKING;
    }

    private boolean hasArrived() {
        final Location at = body.getLocation();
        final double dx = at.getX() - destination.getX();
        final double dz = at.getZ() - destination.getZ();
        return dx * dx + dz * dz <= ARRIVAL_RADIUS * ARRIVAL_RADIUS
                && Math.abs(at.getY() - destination.getY()) <= ARRIVAL_HEIGHT;
    }

    private Progress search() {
        if (searches++ >= MAX_SEARCHES) {
            return Progress.LOST;
        }
        pause = SEARCH_PAUSE;
        stuck = 0;
        stuckAt = body.getLocation();
        settler.playWalk();
        body.getPathfinder().moveTo(destination, speed);
        return Progress.WALKING;
    }
}
