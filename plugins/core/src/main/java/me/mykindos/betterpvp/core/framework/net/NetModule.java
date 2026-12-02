package me.mykindos.betterpvp.core.framework.net;

import dagger.Module;
import dagger.Provides;
import jakarta.inject.Singleton;

/**
 * Wiring for the network layer. Every seam comes from {@link NetworkLayer}, which is the one thing that decides what
 * carries messages, holds shared state and moves players.
 */
@Module
public final class NetModule {

    private NetModule() {
    }

    @Provides
    @Singleton
    static MessageBus bus(NetworkLayer layer) {
        return layer.bus();
    }

    @Provides
    @Singleton
    static SiteDirectory directory(NetworkLayer layer) {
        return layer.directory();
    }

    @Provides
    @Singleton
    static PlayerTransfer transfer(NetworkLayer layer) {
        return layer.transfer();
    }

    @Provides
    @Singleton
    static SiteHosts hosts(NetworkLayer layer) {
        return layer.hosts();
    }
}
