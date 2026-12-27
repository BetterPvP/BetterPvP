package me.mykindos.betterpvp.core.world.settler.presence;

import dev.brauw.golem.api.mob.Mob;
import dev.brauw.golem.api.mob.MobMove;
import lombok.RequiredArgsConstructor;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.LongSupplier;

/**
 * Walks to a random point 1 to 3 blocks from a spot, so settlers sent together spread out, and rests there. One that is
 * interrupted carries on afterwards.
 */
@RequiredArgsConstructor
final class Gathering implements MobMove {

    private static final double SPEED = 0.6;

    private final SettlerNPC settler;
    private final LongSupplier clock;
    private final Glance glance;
    @Nullable private Location destination;
    /** Null while it doesn't walk. */
    @Nullable private Trip trip;
    private boolean resting;
    private long restUntil;

    void gather(@NotNull Location spot) {
        final ThreadLocalRandom random = ThreadLocalRandom.current();
        final double angle = random.nextDouble(Math.PI * 2);
        final double distance = random.nextDouble(1, 3);
        destination = spot.clone().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance);
        trip = null;
        resting = false;
    }

    @Override
    public boolean fits(Mob mob) {
        return destination != null && !(resting && clock.getAsLong() >= restUntil);
    }

    @Override
    public void start(Mob mob) {
        glance.forget();
    }

    @Override
    public void tick(Mob mob) {
        if (resting) {
            glance.tick();
            return;
        }
        if (trip == null) {
            trip = new Trip(settler, destination, SPEED);
        }
        if (trip.walk() != Trip.Progress.WALKING) {
            trip = null;
            resting = true;
            restUntil = clock.getAsLong() + settler.randomRest();
            settler.stand();
        }
    }

    @Override
    public void stop(Mob mob) {
        trip = null;
        if (resting && clock.getAsLong() >= restUntil) {
            destination = null;
            resting = false;
        }
        settler.stand();
    }
}
