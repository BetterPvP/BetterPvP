package me.mykindos.betterpvp.core.framework.release;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Passing on the releases the admin console and pack server record in Postgres, from whichever server holds that
 * duty, to the rest of the network.
 */
public final class ReleaseWatchFeature extends BaseFeature {

    @Inject
    ReleaseWatchFeature(ReleaseWatch releaseWatch) {
        tick(releaseWatch);
    }
}
