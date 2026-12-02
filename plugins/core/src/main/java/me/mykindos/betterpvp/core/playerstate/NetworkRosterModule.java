package me.mykindos.betterpvp.core.playerstate;

import dagger.Module;
import dagger.Provides;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.net.NatsConnection;
import me.mykindos.betterpvp.core.playerstate.session.LocalNetworkRoster;
import me.mykindos.betterpvp.core.playerstate.session.NatsNetworkRoster;
import me.mykindos.betterpvp.core.playerstate.session.NetworkRoster;
import me.mykindos.betterpvp.sessions.SessionCalls;

import java.time.Duration;

/**
 * The roster of every account on the network. Proxies report every account to the sessions service, so the roster
 * reads it even where players stay local.
 */
@Module
public final class NetworkRosterModule {

    private NetworkRosterModule() {
    }

    @Provides
    @Singleton
    static NetworkRoster roster(NatsConnection nats) {
        if (!nats.isUsable()) {
            return new LocalNetworkRoster();
        }
        return new NatsNetworkRoster(sessionCalls(nats), Duration.ofSeconds(3));
    }

    static SessionCalls sessionCalls(NatsConnection nats) {
        return new SessionCalls(nats.getConnection(), nats.prefix(), Core.getCurrentRealm().getServer().getName());
    }
}
