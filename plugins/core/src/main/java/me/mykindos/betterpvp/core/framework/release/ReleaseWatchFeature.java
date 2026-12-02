package me.mykindos.betterpvp.core.framework.release;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;

import java.util.Collection;
import java.util.List;

/**
 * Passing on the releases the admin console and pack server record in Postgres, from whichever server holds that
 * duty, to the rest of the network.
 */
public final class ReleaseWatchFeature implements Feature {

    private final ReleaseWatch releaseWatch;

    @Inject
    ReleaseWatchFeature(ReleaseWatch releaseWatch) {
        this.releaseWatch = releaseWatch;
    }

    @Override
    public Collection<Object> tickers() {
        return List.of(releaseWatch);
    }
}
