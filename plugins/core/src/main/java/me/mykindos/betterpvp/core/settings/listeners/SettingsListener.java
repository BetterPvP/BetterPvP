package me.mykindos.betterpvp.core.settings.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.settings.menus.GeneralSettingsMenu;
import me.mykindos.betterpvp.core.settings.menus.event.SettingsFetchEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

@Singleton
public class SettingsListener implements Listener {

    @Inject
    SettingsListener() {
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onMenuOpen(SettingsFetchEvent event) {
        event.supply(new GeneralSettingsMenu(event.getPlayer(), event.getClient(), event.getSettingsMenu()));
    }

}
