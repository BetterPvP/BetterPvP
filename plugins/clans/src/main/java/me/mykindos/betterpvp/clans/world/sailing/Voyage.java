package me.mykindos.betterpvp.clans.world.sailing;

import lombok.Getter;
import me.mykindos.betterpvp.core.world.site.TransitTiming;
import me.mykindos.betterpvp.core.world.site.crew.Crew;
import org.jetbrains.annotations.NotNull;

/**
 * One voyage in progress: the crew on it, the destination, the staging world and the start time.
 * <p>
 * The crew is fixed for the duration, so it is held here rather than looked up again. A captain who disconnects part
 * way through must not end the voyage for everyone else.
 */
@Getter
public class Voyage {

    private static final long BOARDING = -1L;

    private final Crew crew;
    private final Landfall destination;
    private final TransitTiming timing;

    /** The staging world the crew occupies, released when the voyage ends. */
    private final String ocean;

    /** When the crew was aboard and the crossing began, or {@link #BOARDING} until then. */
    private volatile long startedAt = BOARDING;

    public Voyage(@NotNull Crew crew, @NotNull Landfall destination, @NotNull TransitTiming timing,
                  @NotNull String ocean) {
        this.crew = crew;
        this.destination = destination;
        this.timing = timing;
        this.ocean = ocean;
    }

    /** Starts the clock. Until this is called no time has passed and no roll arrives. */
    public void castOff(long now) {
        this.startedAt = now;
    }

    public long elapsedSeconds(long now) {
        return startedAt == BOARDING ? 0 : Math.max(0, (now - startedAt) / 1000L);
    }

    /** Whether this roll arrives at the destination. */
    public boolean arrives(long now, double sample) {
        return startedAt != BOARDING && timing.arrives(elapsedSeconds(now), sample);
    }
}
