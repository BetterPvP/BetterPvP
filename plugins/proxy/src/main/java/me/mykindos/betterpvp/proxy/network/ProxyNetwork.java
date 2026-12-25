package me.mykindos.betterpvp.proxy.network;

import com.velocitypowered.api.command.CommandMeta;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.proxy.ProxyShutdownEvent;
import com.velocitypowered.api.proxy.ProxyServer;
import io.nats.client.Connection;
import io.nats.client.Nats;
import io.nats.client.Options;
import me.mykindos.betterpvp.network.protocol.PlayerRoster;
import me.mykindos.betterpvp.network.protocol.PresenceMessages;
import me.mykindos.betterpvp.proxy.ProxyConfig;
import me.mykindos.betterpvp.proxy.buildserver.BuildAccess;
import me.mykindos.betterpvp.proxy.buildserver.BuildListener;
import me.mykindos.betterpvp.proxy.buildserver.BuildModListener;
import me.mykindos.betterpvp.proxy.buildserver.BuildServer;
import me.mykindos.betterpvp.proxy.buildserver.BuildTrips;
import me.mykindos.betterpvp.proxy.maintenance.MaintenanceCommand;
import me.mykindos.betterpvp.proxy.maintenance.MaintenanceListener;
import me.mykindos.betterpvp.proxy.maintenance.MaintenanceState;
import me.mykindos.betterpvp.proxy.maintenance.MaintenanceStore;
import me.mykindos.betterpvp.proxy.maintenance.NatsMaintenanceStore;
import me.mykindos.betterpvp.sessions.ProxySessions;
import me.mykindos.betterpvp.sessions.SessionCalls;
import org.slf4j.Logger;

import java.io.IOException;
import java.time.Duration;

/** Connects this proxy to the network and keeps it announced until the proxy stops. */
public final class ProxyNetwork {

    private final Connection connection;
    private final ProxyBus bus;
    private final NetworkLogins logins;
    private final MaintenanceStore maintenance;

    private ProxyNetwork(Connection connection, ProxyBus bus, NetworkLogins logins, MaintenanceStore maintenance) {
        this.connection = connection;
        this.bus = bus;
        this.logins = logins;
        this.maintenance = maintenance;
    }

    public static ProxyNetwork start(Object plugin, ProxyServer proxy, ProxyConfig config, MaintenanceState maintenance,
                                     Logger logger) throws IOException {
        final Options.Builder options = Options.builder()
                .server(config.natsUrl())
                .connectionName(config.proxyName())
                .maxReconnects(-1);
        if (!config.natsToken().isBlank()) {
            options.token(config.natsToken().toCharArray());
        }

        final Connection connection;
        try {
            connection = Nats.connect(options.build());
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted connecting to NATS", interrupted);
        }

        final ProxyBus bus = new ProxyBus(connection, config.networkPrefix(), config.proxyName(), logger);
        // Three missed rosters and a proxy is taken to be gone.
        final PlayerPresence presence = new PlayerPresence(bus, new PlayerRoster(
                Duration.ofSeconds(PresenceMessages.ROSTER_INTERVAL_SECONDS * 3L), System::currentTimeMillis));
        presence.start();

        final NetworkLogins logins = new NetworkLogins(new ServiceSessions(new ProxySessions(
                new SessionCalls(connection, config.networkPrefix(), config.proxyName()))), presence, logger);
        final MaintenanceStore maintenanceStore = NatsMaintenanceStore.open(connection, config.networkPrefix(),
                config.natsReplicas(), maintenance, logger);
        proxy.getEventManager().register(plugin, new MaintenanceListener(proxy, maintenance));
        // Velocity's own /server skips Placement, so staff use the game servers' /server, which reaches them once this
        // one is gone.
        proxy.getCommandManager().unregister("server");
        final CommandMeta maintenanceCommand = proxy.getCommandManager().metaBuilder("maintenance").plugin(plugin).build();
        proxy.getCommandManager().register(maintenanceCommand,
                new MaintenanceCommand(plugin, proxy, maintenanceStore, maintenance, logger));

        new TransferRequests(proxy, logger).listen(bus);
        final ProxyDrain drain = new ProxyDrain(plugin, proxy, config.proxyName(), config.drainCountdownSeconds(),
                config.publicAddress(), ServiceExit.lockFile(ServiceExit.SHULKER_DRAIN_LOCK, logger), 35, logger);
        proxy.getEventManager().register(plugin, drain);
        proxy.getEventManager().register(plugin, new TransferArrivals());
        drain.listen(bus);

        final ProxyNetwork network = new ProxyNetwork(connection, bus, logins, maintenanceStore);
        final FirstServers firstServers = new FirstServers(bus, logger);
        proxy.getEventManager().register(plugin, new NetworkListener(proxy, logins, firstServers, logger));

        final BuildAccess buildAccess = new BuildAccess();
        final BuildTrips buildTrips = new BuildTrips(proxy, bus, presence,
                new BuildServer(plugin, proxy, bus, logger), buildAccess, firstServers);
        buildTrips.listen();
        proxy.getEventManager().register(plugin, new BuildListener(proxy, buildAccess, buildTrips));
        proxy.getChannelRegistrar().register(BuildModListener.CHANNEL);
        proxy.getEventManager().register(plugin, new BuildModListener(buildTrips));

        proxy.getEventManager().register(plugin, network);
        proxy.getScheduler().buildTask(plugin, logins::heartbeat)
                .repeat(Duration.ofSeconds(PresenceMessages.ROSTER_INTERVAL_SECONDS))
                .schedule();

        logger.info("Proxy {} joined the network at {}", config.proxyName(), config.natsUrl());
        return network;
    }

    public ProxyBus bus() {
        return bus;
    }

    /** Lets every player go before NATS closes, so they can reconnect through another proxy straight away. */
    @Subscribe
    public void onShutdown(ProxyShutdownEvent event) {
        logins.shutdown();
        maintenance.close();
        bus.flush(Duration.ofSeconds(2));
        bus.close();
        try {
            connection.close();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }
}
