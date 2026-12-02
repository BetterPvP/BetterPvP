package me.mykindos.betterpvp.clans.world.generic;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.event.Listener;

@Singleton
public class DayNightCycleListener implements Listener {

    private final TypedConfig<DayNightConfig> config;

    @Inject
    DayNightCycleListener(TypedConfig<DayNightConfig> config) {
        this.config = config;
    }

    @UpdateEvent(delay = 100)
    public void onTimeUpdate() {
        final DayNightConfig settings = config.get();
        if (settings.isFastNight()) {
            World world = Bukkit.getWorld(settings.getMainWorld());
            if (world != null) {
                if (world.getTime() > 13000) {
                    world.setTime(world.getTime() + 20);
                }
            }
        }
    }
}
