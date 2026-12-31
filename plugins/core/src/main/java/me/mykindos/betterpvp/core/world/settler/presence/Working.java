package me.mykindos.betterpvp.core.world.settler.presence;

import dev.brauw.golem.api.mob.Mob;
import dev.brauw.golem.api.mob.MobMove;
import lombok.RequiredArgsConstructor;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.function.LongSupplier;

/**
 * Walks to the settler's post and works there, facing the way the post faces. The way is a list of points to pass, and the
 * last one is the post. It is asked for only when the settler decides where to go: at first, after a rest, after
 * {@link #replan} and after something interrupted it. A settler that gets lost rests before it asks again, and so does one
 * without a post, which leaves the moves below this one free meanwhile. One with several tools switches between them.
 */
@RequiredArgsConstructor
final class Working implements MobMove {

    private enum Phase { UNDECIDED, NO_POST, TRAVELLING, WORKING, RESTING }

    private static final double SPEED = 0.8;
    /** In milliseconds, how long it stands between two tools. The first is back in the pocket by then. */
    private static final long EMPTY_HANDED = 2_500;

    private final SettlerBody body;
    private final Function<Location, List<Location>> wayToWork;
    private final LongSupplier clock;
    private Phase phase = Phase.UNDECIDED;
    private List<Location> points = List.of();
    private int next;
    /** Null while it doesn't walk. */
    @Nullable private Trip trip;
    private long restUntil;
    private boolean emptyHanded;
    private long switchAt;

    /** Decides anew where to go. */
    void replan() {
        phase = Phase.UNDECIDED;
    }

    @Override
    public boolean fits(Mob mob) {
        if ((phase == Phase.RESTING || phase == Phase.NO_POST) && clock.getAsLong() >= restUntil) {
            phase = Phase.UNDECIDED;
        }
        if (phase == Phase.UNDECIDED) {
            points = wayToWork.apply(mob.getEntity().getLocation());
            next = 0;
            phase = points.isEmpty() ? Phase.NO_POST : Phase.TRAVELLING;
            restUntil = clock.getAsLong() + SettlerBody.randomRest();
        }
        return phase != Phase.NO_POST;
    }

    @Override
    public boolean goesOn(Mob mob) {
        return phase != Phase.UNDECIDED && (phase != Phase.RESTING || clock.getAsLong() < restUntil);
    }

    @Override
    public void tick(Mob mob) {
        switch (phase) {
            case TRAVELLING -> travel();
            case WORKING -> {
                face(mob.getEntity(), points.getLast());
                if (body.canSwitchTools() && clock.getAsLong() >= switchAt) {
                    if (emptyHanded) {
                        work();
                    } else {
                        emptyHanded = true;
                        switchAt = clock.getAsLong() + EMPTY_HANDED;
                        body.stand();
                    }
                }
            }
            default -> { }
        }
    }

    private void travel() {
        if (trip == null) {
            trip = new Trip(body, points.get(next), SPEED);
        }
        switch (trip.walk()) {
            case ARRIVED -> {
                trip = null;
                if (++next == points.size()) {
                    phase = Phase.WORKING;
                    body.stopWalking();
                    work();
                }
            }
            case LOST -> {
                trip = null;
                phase = Phase.RESTING;
                restUntil = clock.getAsLong() + SettlerBody.randomRest();
                body.stand();
            }
            case WALKING -> { }
        }
    }

    private void work() {
        emptyHanded = false;
        switchAt = clock.getAsLong() + ThreadLocalRandom.current().nextLong(20_000, 40_001);
        body.playWork();
    }

    private static void face(@NotNull org.bukkit.entity.Mob mob, @NotNull Location post) {
        mob.lookAt(mob.getEyeLocation().add(post.getDirection()));
    }

    @Override
    public void stop(Mob mob) {
        trip = null;
        if (phase != Phase.RESTING) {
            phase = Phase.UNDECIDED;
        }
        body.stand();
    }
}
