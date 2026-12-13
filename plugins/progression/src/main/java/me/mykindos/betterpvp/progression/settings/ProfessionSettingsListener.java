package me.mykindos.betterpvp.progression.settings;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.settings.menus.event.SettingsFetchEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

@Singleton
public class ProfessionSettingsListener implements Listener {

    @Inject
    ProfessionSettingsListener() {
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onMenuOpen(SettingsFetchEvent event) {
        event.supply(new ProfessionSettingsMenu(event.getClient(), event.getSettingsMenu()));
    }


}
