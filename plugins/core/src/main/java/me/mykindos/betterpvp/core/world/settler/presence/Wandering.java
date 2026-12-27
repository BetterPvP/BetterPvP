package me.mykindos.betterpvp.core.world.settler.presence;

import dev.brauw.golem.api.mob.Mob;
import dev.brauw.golem.api.mob.MobMove;
import lombok.RequiredArgsConstructor;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.LongSupplier;

/** Walks to places around home where it can stand, and rests after each trip. */
@RequiredArgsConstructor
final class Wandering implements MobMove {

    private static final double SPEED = 0.6;
    private static final double MIN_RADIUS = 2;
    private static final double MAX_RADIUS = 12;

    private final SettlerNPC settler;
    private final LongSupplier clock;
    private final Glance glance;
    /** Null while it doesn't walk. */
    @Nullable private Trip trip;
    private long restUntil;

    @Override
    public void start(Mob mob) {
        glance.forget();
        restUntil = 0;
    }

    @Override
    public void tick(Mob mob) {
        if (trip == null && clock.getAsLong() < restUntil) {
            glance.tick();
            return;
        }
        if (trip == null) {
            glance.forget();
            trip = findPlace(mob.getHome()).map(place -> new Trip(settler, place, SPEED)).orElse(null);
        }
        if (trip == null || trip.walk() != Trip.Progress.WALKING) {
            trip = null;
            restUntil = clock.getAsLong() + settler.randomRest();
            settler.stand();
        }
    }

    /** A solid block with two free ones above it, tried at a few random places. */
    private static Optional<Location> findPlace(@NotNull Location home) {
        final ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int attempt = 0; attempt < 8; attempt++) {
            final double angle = random.nextDouble(Math.PI * 2);
            final double distance = random.nextDouble(MIN_RADIUS, MAX_RADIUS);
            final int x = home.getBlockX() + (int) Math.round(Math.cos(angle) * distance);
            final int z = home.getBlockZ() + (int) Math.round(Math.sin(angle) * distance);
            final OptionalInt feet = Footing.standingHeight(home.getWorld(), x, home.getBlockY(), z, 6, 3);
            if (feet.isPresent()) {
                return Optional.of(new Location(home.getWorld(), x + 0.5, feet.getAsInt(), z + 0.5));
            }
        }
        return Optional.empty();
    }

    @Override
    public void stop(Mob mob) {
        trip = null;
        settler.stand();
    }
}
