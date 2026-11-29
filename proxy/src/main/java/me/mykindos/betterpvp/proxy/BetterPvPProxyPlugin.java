package me.mykindos.betterpvp.proxy;

import com.google.inject.Inject;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.ProxyServer;
import me.mykindos.betterpvp.proxy.maintenance.MaintenanceState;
import me.mykindos.betterpvp.proxy.network.ProxyNetwork;
import me.mykindos.betterpvp.proxy.resourcepack.PackReleaseFeed;
import me.mykindos.betterpvp.proxy.resourcepack.PackServerReleaseStore;
import me.mykindos.betterpvp.proxy.resourcepack.ResourcePackSender;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;

@Plugin(
        id = "betterpvp-proxy",
        name = "BetterPvP Proxy",
        version = "1.0.0",
        description = "Velocity proxy for BetterPvP"
)
public class BetterPvPProxyPlugin {

    private final ProxyServer proxyServer;
    private final Logger logger;
    private final Path dataDirectory;

    @Inject
    public BetterPvPProxyPlugin(ProxyServer proxyServer, Logger logger, @DataDirectory Path dataDirectory) {
        this.proxyServer = proxyServer;
        this.logger = logger;
        this.dataDirectory = dataDirectory;
    }

    @Subscribe
    public void onProxyInitialize(ProxyInitializeEvent event) {
        try {
            final ProxyConfig config = ProxyConfig.load(dataDirectory);
            logger.info("Loaded BetterPvP proxy config from {}", dataDirectory.resolve("config.toml"));
            ProxyTranslations.register();
            final MaintenanceState maintenance = new MaintenanceState();
            proxyServer.getEventManager().register(this, new ServerListListener(maintenance, config));
            final ProxyNetwork network = config.networkEnabled()
                    ? ProxyNetwork.start(this, proxyServer, config, maintenance, logger)
                    : null;
            if (config.packsEnabled()) {
                startResourcePacks(config, network);
            }
        } catch (IOException ex) {
            logger.error("Failed to start the BetterPvP proxy", ex);
        }
    }

    /** Without the network the release is read once, at start. */
    private void startResourcePacks(ProxyConfig config, ProxyNetwork network) throws IOException {
        final AtomicReference<ResourcePackSender> sender = new AtomicReference<>();
        final PackReleaseFeed feed = new PackReleaseFeed(config, logger, new PackServerReleaseStore(config.packServer()),
                (previous, current) -> sender.get().onReleaseChanged(previous, current));
        sender.set(new ResourcePackSender(proxyServer, logger, feed));
        proxyServer.getEventManager().register(this, sender.get());
        if (network != null) {
            feed.listen(network.bus());
        }
        feed.start();
        logger.info("Sending resource packs from channel {}", config.packChannel());
    }
}
