package me.mykindos.betterpvp.core.framework.agones;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Tells Agones when this server is ready and how full it is, and empties the server before it stops on SIGTERM, on a
 * rollout of a newer version and on /stop.
 */
public final class AgonesFeature extends BaseFeature {

    @Inject
    AgonesFeature(AgonesLifecycle agonesLifecycle, ServerDrain serverDrain, StopCommandDrain stopCommandDrain) {
        listen(agonesLifecycle, serverDrain, stopCommandDrain);
    }
}
