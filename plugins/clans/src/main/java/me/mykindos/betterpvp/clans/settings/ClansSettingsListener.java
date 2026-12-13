package me.mykindos.betterpvp.clans.settings;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.settings.menus.ClansSettingsMenu;
import me.mykindos.betterpvp.core.settings.menus.event.SettingsFetchEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

@Singleton
public class ClansSettingsListener implements Listener {

    @Inject
    ClansSettingsListener() {
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onMenuOpen(SettingsFetchEvent event) {
        event.supply(new ClansSettingsMenu(event.getClient(), event.getSettingsMenu()));
    }


}
