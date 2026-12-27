package me.mykindos.betterpvp.core.world.settler.presence;

import org.bukkit.Location;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Comparator;

/** Faces the nearest player close to a settler that stands, keeping to one player until they leave. */
final class Glance {

    private static final double RADIUS = 5;
    /** Calls of {@link #tick} from one search to the next. */
    private static final int SEARCH_PAUSE = 2;

    private final Mob body;
    @Nullable private Player player;
    private int pause;

    Glance(@NotNull Mob body) {
        this.body = body;
    }

    void tick() {
        if (pause-- <= 0) {
            pause = SEARCH_PAUSE;
            final Location at = body.getLocation();
            final Collection<Player> nearby = at.getWorld().getNearbyPlayers(at, RADIUS);
            if (player == null || !nearby.contains(player)) {
                player = nearby.stream()
                        .min(Comparator.comparingDouble(candidate -> candidate.getLocation().distanceSquared(at)))
                        .orElse(null);
            }
        }
        if (player != null) {
            body.lookAt(player.getEyeLocation());
        }
    }

    /** Looks for the nearest player anew the next time. */
    void forget() {
        player = null;
        pause = 0;
    }
}
