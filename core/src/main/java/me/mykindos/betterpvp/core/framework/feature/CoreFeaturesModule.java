package me.mykindos.betterpvp.core.framework.feature;

import dagger.Module;
import dagger.multibindings.Multibinds;

import java.util.Map;

/**
 * Core's features, each put into the map with {@code @Binds @IntoMap @ClassKey}, as in the plugins. Core's classpath
 * scans skip whatever these features register, so an area of core moves here without registering anything twice.
 */
@Module
interface CoreFeaturesModule {

    @Multibinds
    Map<Class<?>, Feature> features();

}
