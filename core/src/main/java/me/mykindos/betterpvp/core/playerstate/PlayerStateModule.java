package me.mykindos.betterpvp.core.playerstate;

import com.google.inject.AbstractModule;
import com.google.inject.Provides;
import com.google.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.net.NatsConnection;
import me.mykindos.betterpvp.core.playerstate.session.LocalNetworkRoster;
import me.mykindos.betterpvp.core.playerstate.session.LocalPlayerLeases;
import me.mykindos.betterpvp.core.playerstate.session.NatsNetworkRoster;
import me.mykindos.betterpvp.core.playerstate.session.NatsPlayerLeases;
import me.mykindos.betterpvp.core.playerstate.session.NetworkRoster;
import me.mykindos.betterpvp.core.playerstate.session.PlayerDataFlush;
import me.mykindos.betterpvp.core.playerstate.session.PlayerDataFlushes;
import me.mykindos.betterpvp.core.playerstate.session.PlayerLeases;
import me.mykindos.betterpvp.sessions.SessionCalls;

import java.time.Duration;

/**
 * Wiring for player state. {@code core.network.sessions} names how players are shared, like the other
 * {@code core.network} seams: {@code nats} shares them through the sessions service, {@code local} keeps everyone on
 * this server, and {@code auto}, the default, takes NATS when it is configured.
 */
@CustomLog
public class PlayerStateModule extends AbstractModule {

    @Override
    protected void configure() {
        bind(PlayerStateStore.class).to(DatabasePlayerStateStore.class);
        bind(PlayerDataFlush.class).to(PlayerDataFlushes.class);
    }

    @Provides
    @Singleton
    PlayerLeases leases(Core core, NatsConnection nats) {
        if (!usesSessions(core, nats)) {
            return new LocalPlayerLeases();
        }
        return new NatsPlayerLeases(sessionCalls(nats), Duration.ofSeconds(5));
    }

    /** Proxies report every account to the sessions service, so the roster reads it even where players stay local. */
    @Provides
    @Singleton
    NetworkRoster roster(NatsConnection nats) {
        if (!nats.isUsable()) {
            return new LocalNetworkRoster();
        }
        return new NatsNetworkRoster(sessionCalls(nats), Duration.ofSeconds(3));
    }

    private static boolean usesSessions(Core core, NatsConnection nats) {
        final String named = core.getConfig().getOrSaveString("core.network.sessions", "auto");
        if ("local".equalsIgnoreCase(named)) {
            return false;
        }
        if (nats.isUsable()) {
            return true;
        }
        if ("nats".equalsIgnoreCase(named)) {
            log.warn("Sessions are set to NATS but NATS is not reachable, so players are not shared").submit();
        }
        return false;
    }

    private static SessionCalls sessionCalls(NatsConnection nats) {
        return new SessionCalls(nats.getConnection(), nats.prefix(), Core.getCurrentRealm().getServer().getName());
    }
}
