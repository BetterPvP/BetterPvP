package me.mykindos.betterpvp.proxy;

import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.proxy.ProxyPingEvent;
import com.velocitypowered.api.proxy.server.ServerPing;
import com.velocitypowered.api.util.Favicon;
import me.mykindos.betterpvp.proxy.maintenance.MaintenanceState;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/** The MOTD and icon in the server list, with a maintenance MOTD and version label while maintenance is on. */
public class ServerListListener {

    private final MaintenanceState maintenance;
    private final Component motd;
    private final Component maintenanceMotd;
    private final String maintenanceVersion;
    private final @Nullable Favicon icon;

    public ServerListListener(MaintenanceState maintenance, ProxyConfig config, Path dataDirectory, Logger logger) {
        this.maintenance = maintenance;
        this.motd = MiniMessage.miniMessage().deserialize(config.motd());
        this.maintenanceMotd = MiniMessage.miniMessage().deserialize(config.maintenanceMotd());
        this.maintenanceVersion = config.maintenanceVersion();
        this.icon = loadIcon(dataDirectory.resolve(config.icon()), logger);
    }

    /** Reads the icon, writing the bundled one there first when the file is missing. */
    private static @Nullable Favicon loadIcon(Path path, Logger logger) {
        try {
            if (Files.notExists(path)) {
                try (InputStream bundled = ServerListListener.class.getResourceAsStream("/server-icon.png")) {
                    if (bundled == null) {
                        throw new IOException("Missing bundled server-icon.png");
                    }
                    Files.copy(bundled, path);
                }
            }
            return Favicon.create(path);
        } catch (IOException | IllegalArgumentException exception) {
            logger.warn("Could not load the server icon at {}, it must be a 64x64 PNG", path, exception);
            return null;
        }
    }

    @Subscribe
    public void onPing(ProxyPingEvent event) {
        final ServerPing.Builder ping = event.getPing().asBuilder();
        if (icon != null) {
            ping.favicon(icon);
        }
        if (maintenance.isEnabled()) {
            // A protocol no client speaks makes the client show the label in place of the player count.
            ping.description(maintenanceMotd).version(new ServerPing.Version(-1, maintenanceVersion));
        } else {
            ping.description(motd);
        }
        event.setPing(ping.build());
    }
}
