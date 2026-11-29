package me.mykindos.betterpvp.champions.settings;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import me.mykindos.betterpvp.core.settings.menus.event.SettingsFetchEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

@Singleton
@BPvPListener
public class ChampionsSettingsListener implements Listener {

    @Inject
    ChampionsSettingsListener() {
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onMenuOpen(SettingsFetchEvent event) {
        event.supply(new ChampionsSettingsMenu(event.getClient(), event.getSettingsMenu()));
    }


}
