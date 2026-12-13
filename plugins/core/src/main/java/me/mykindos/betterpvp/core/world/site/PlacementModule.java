package me.mykindos.betterpvp.core.world.site;

import dagger.Module;
import dagger.Provides;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.framework.net.SiteDirectory;
import org.jetbrains.annotations.NotNull;

/**
 * Chooses between placing on one server and placing across a network, and is the only place that choice is made.
 * <p>
 * Networked placement needs a directory several servers can agree on, so it is used only when the directory says it
 * is shared. Without that every server would believe it was the whole network and hand out instances the others knew
 * nothing about.
 */
@CustomLog
@Module
public final class PlacementModule {

    private PlacementModule() {
    }

    // Asked for on first use, once the directory knows whether it is shared
    @Provides
    @Singleton
    static @NotNull Placement placement(SiteDirectory directory, Provider<LocalPlacement> local,
                                        Provider<NetworkPlacement> network) {
        final boolean networked = directory.isShared();
        log.info("Placing parties {}", networked ? "across the network" : "on this server only").submit();
        return networked ? network.get() : local.get();
    }
}
