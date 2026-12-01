package me.mykindos.betterpvp.clans.world.discovery;

import dagger.Binds;
import dagger.Module;
import dagger.Provides;
import dagger.multibindings.ClassKey;
import dagger.multibindings.IntoMap;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.world.discovery.hazard.HazardConfig;
import me.mykindos.betterpvp.clans.world.discovery.sighting.SightingConfig;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.feature.Feature;

/**
 * Open-sea expeditions for Clans' component: the two features and the three typed configs they read. Restoring
 * discovery adds this module to {@code ClansComponent}'s modules.
 */
@Module
public interface DiscoveryModule {

    @Binds
    @IntoMap
    @ClassKey(DiscoveryFeature.class)
    Feature discovery(DiscoveryFeature feature);

    @Binds
    @IntoMap
    @ClassKey(SteeringFeature.class)
    Feature steering(SteeringFeature feature);

    @Provides
    @Singleton
    static TypedConfig<DiscoveryConfig> discoveryConfig(Clans plugin) {
        return TypedConfig.of(plugin, "config", DiscoveryConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<HazardConfig> hazardConfig(Clans plugin) {
        return TypedConfig.of(plugin, "config", HazardConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<SightingConfig> sightingConfig(Clans plugin) {
        return TypedConfig.of(plugin, "config", SightingConfig::read);
    }

}
