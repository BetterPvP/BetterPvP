package me.mykindos.betterpvp.core.world;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.weather.WeatherChangeEvent;

@BPvPListener
@Singleton
public class WeatherListener implements Listener {

    private final TypedConfig<WorldConfig> worldConfig;


    @Inject
    WeatherListener(TypedConfig<WorldConfig> worldConfig) {
        this.worldConfig = worldConfig;
    }
    @EventHandler
    public void onWeatherChangeEvent(WeatherChangeEvent event) {
        if((!worldConfig.get().isWeatherEnabled()) && event.toWeatherState()) {
            event.setCancelled(true);
        }
    }
}
