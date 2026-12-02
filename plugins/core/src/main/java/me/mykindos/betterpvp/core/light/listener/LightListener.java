package me.mykindos.betterpvp.core.light.listener;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.light.LightManager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

@Singleton
public class LightListener implements Listener {

    private final Core core;
    private final LightManager lightManager;


    @Inject
    LightListener(Core core, LightManager lightManager) {
        this.core = core;
        this.lightManager = lightManager;
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        if (!event.hasChangedBlock()) return;
        lightManager.updateLight(event.getPlayer().getUniqueId(), event.getTo(), event.getFrom());
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        lightManager.removeAllLights(event.getPlayer().getUniqueId());
    }

}
