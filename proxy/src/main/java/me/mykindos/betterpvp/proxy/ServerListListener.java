package me.mykindos.betterpvp.proxy;

import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.proxy.ProxyPingEvent;
import com.velocitypowered.api.proxy.server.ServerPing;
import me.mykindos.betterpvp.proxy.maintenance.MaintenanceState;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;

/**
 * The MOTD in the server list, with a maintenance MOTD and version label while maintenance is on. The server list
 * shows no icon.
 */
public class ServerListListener {

    private final MaintenanceState maintenance;
    private final Component motd;
    private final Component maintenanceMotd;
    private final String maintenanceVersion;

    public ServerListListener(MaintenanceState maintenance, ProxyConfig config) {
        this.maintenance = maintenance;
        this.motd = MiniMessage.miniMessage().deserialize(config.motd());
        this.maintenanceMotd = MiniMessage.miniMessage().deserialize(config.maintenanceMotd());
        this.maintenanceVersion = config.maintenanceVersion();
    }

    @Subscribe
    public void onPing(ProxyPingEvent event) {
        final ServerPing.Builder ping = event.getPing().asBuilder().clearFavicon();
        if (maintenance.isEnabled()) {
            // A protocol no client speaks makes the client show the label in place of the player count.
            ping.description(maintenanceMotd).version(new ServerPing.Version(-1, maintenanceVersion));
        } else {
            ping.description(motd);
        }
        event.setPing(ping.build());
    }
}
