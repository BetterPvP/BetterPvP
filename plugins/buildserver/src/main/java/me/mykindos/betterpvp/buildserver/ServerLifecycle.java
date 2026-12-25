package me.mykindos.betterpvp.buildserver;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.List;
import me.mykindos.betterpvp.network.protocol.ServerKicks;
import net.kyori.adventure.text.Component;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.server.ServerLoadEvent;

/** Opens the server to Placement once it has started, and hands everyone back to the network when it stops. */
@Singleton
class ServerLifecycle implements Listener {

    private final BuildServerPlugin plugin;
    private final AgonesSidecar agones;

    @Inject
    ServerLifecycle(BuildServerPlugin plugin, AgonesSidecar agones) {
        this.plugin = plugin;
        this.agones = agones;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onServerLoad(ServerLoadEvent event) {
        if (event.getType() == ServerLoadEvent.LoadType.STARTUP) {
            agones.ready();
        }
    }

    /**
     * Runs while the plugin is disabled, which is before Paper kicks everyone itself. The proxy moves a player on when
     * the kick is marked as closing, and disconnects them on Paper's own shutdown kick. Agones may end the server as
     * soon as it hears it is done, so the worlds are saved before that.
     */
    void close() {
        for (Player player : List.copyOf(plugin.getServer().getOnlinePlayers())) {
            player.kick(Component.translatable(ServerKicks.CLOSING), PlayerKickEvent.Cause.PLUGIN);
        }
        plugin.getServer().getWorlds().forEach(World::save);
        agones.shutdown().join();
    }
}
