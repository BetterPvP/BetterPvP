package me.mykindos.betterpvp.core.world;

import com.google.inject.Inject;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

@BPvPListener
public class HungerListener implements Listener {


    private final Core core;
    private final TypedConfig<WorldConfig> worldConfig;

    @Inject
    public HungerListener(Core core, TypedConfig<WorldConfig> worldConfig) {
        this.worldConfig = worldConfig;
        this.core = core;
    }

    @EventHandler
    public void onFoodLevelChange(FoodLevelChangeEvent event) {
        if(!worldConfig.get().isHungerEnabled()) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if(!worldConfig.get().isHungerEnabled()) {
            event.getPlayer().setFoodLevel(20);
            event.getPlayer().setSaturation(0);
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        if (!worldConfig.get().isHungerEnabled()) {
            UtilServer.runTaskLater(core, () -> {
                event.getPlayer().setSaturation(0);
                event.getPlayer().setFoodLevel(20);
            }, 1L);
        }
    }

}
