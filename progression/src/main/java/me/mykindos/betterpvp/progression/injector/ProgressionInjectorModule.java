package me.mykindos.betterpvp.progression.injector;

import com.google.inject.AbstractModule;
import com.google.inject.Provides;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.progression.Progression;
import me.mykindos.betterpvp.progression.profession.fishing.FishingConfig;

public class ProgressionInjectorModule extends AbstractModule {

    private final Progression plugin;

    public ProgressionInjectorModule(Progression plugin) {
        this.plugin = plugin;
    }

    @Override
    protected void configure() {
        bind(Progression.class).toInstance(plugin);
    }

    @Provides
    @Singleton
    TypedConfig<FishingConfig> fishingConfig(Progression plugin) {
        return TypedConfig.of(plugin, "config", FishingConfig::read);
    }

}
