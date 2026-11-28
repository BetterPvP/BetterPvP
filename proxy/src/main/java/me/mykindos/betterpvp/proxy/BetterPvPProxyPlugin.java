package me.mykindos.betterpvp.proxy;

import com.google.inject.Inject;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.messages.MinecraftChannelIdentifier;
import me.mykindos.betterpvp.orchestration.transport.QueuePluginChannels;
import me.mykindos.betterpvp.proxy.maintenance.MaintenanceState;
import me.mykindos.betterpvp.proxy.network.ProxyNetwork;
import me.mykindos.betterpvp.proxy.resourcepack.PackReleaseFeed;
import me.mykindos.betterpvp.proxy.resourcepack.ResourcePackSender;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;

@Plugin(
        id = "betterpvp-proxy",
        name = "BetterPvP Proxy",
        version = "1.0.0",
        description = "Velocity admission integration for BetterPvP"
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
            proxyServer.getChannelRegistrar().register(MinecraftChannelIdentifier.from(QueuePluginChannels.QUEUE_REQUEST));
            final QueueAdmissionListener queueAdmissionListener = new QueueAdmissionListener(proxyServer, logger, config);
            proxyServer.getEventManager().register(this, queueAdmissionListener);
            queueAdmissionListener.startPolling(this, proxyServer);
            logger.info("BetterPvP proxy admission listener initialized");
            final MaintenanceState maintenance = new MaintenanceState();
            proxyServer.getEventManager().register(this, new ServerListListener(maintenance, config, dataDirectory, logger));
            if (config.packsEnabled()) {
                startResourcePacks(config);
            }
            if (config.networkEnabled()) {
                ProxyNetwork.start(this, proxyServer, config, maintenance, logger);
            }
        } catch (IOException ex) {
            logger.error("Failed to start the BetterPvP proxy", ex);
        }
    }

    private void startResourcePacks(ProxyConfig config) throws IOException {
        final AtomicReference<ResourcePackSender> sender = new AtomicReference<>();
        final PackReleaseFeed feed = new PackReleaseFeed(config, logger,
                (previous, current) -> sender.get().onReleaseChanged(previous, current));
        sender.set(new ResourcePackSender(proxyServer, logger, feed));
        proxyServer.getEventManager().register(this, sender.get());
        feed.start();
        logger.info("Sending resource packs from channel {}", config.packChannel());
    }
}
