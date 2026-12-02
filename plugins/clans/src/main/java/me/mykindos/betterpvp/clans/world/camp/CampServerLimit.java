package me.mykindos.betterpvp.clans.world.camp;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.agones.AgonesLifecycle;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.ServerLoadEvent;
import org.jetbrains.annotations.NotNull;

/**
 * Sets a camp server's player limit to room for a full clan and its visitors in every camp it holds. Every other role
 * keeps the limit its server is configured with.
 */
@Singleton
public class CampServerLimit implements Listener {

    private final AgonesLifecycle agones;
    private final RoleGate roleGate;

    private final TypedConfig<CampServerConfig> config;

    @Inject
    CampServerLimit(@NotNull AgonesLifecycle agones, @NotNull RoleGate roleGate,
                    @NotNull TypedConfig<CampServerConfig> config) {
        this.agones = agones;
        this.roleGate = roleGate;
        this.config = config;
    }

    @EventHandler
    public void onServerLoad(@NotNull ServerLoadEvent event) {
        if (roleGate.getRole() == ServerRole.CAMP) {
            Bukkit.setMaxPlayers(limit());
        }
    }

    /** Camp slots times the players one camp has room for. */
    public int limit() {
        final CampServerConfig settings = config.get();
        return agones.getCampSlots() * (settings.getClanSize() + settings.getVisitors());
    }
}
