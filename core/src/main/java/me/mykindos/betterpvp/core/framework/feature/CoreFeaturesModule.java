package me.mykindos.betterpvp.core.framework.feature;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.ClassKey;
import dagger.multibindings.IntoMap;
import dagger.multibindings.Multibinds;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketablesFeature;
import me.mykindos.betterpvp.core.item.impl.ItemsFeature;

import java.util.Map;

/**
 * Core's features, each put into the map with {@code @Binds @IntoMap @ClassKey}, as in the plugins. Core's classpath
 * scans skip whatever these features register, so an area of core moves here without registering anything twice.
 */
@Module
interface CoreFeaturesModule {

    @Multibinds
    Map<Class<?>, Feature> features();

    @Binds
    @IntoMap
    @ClassKey(ItemsFeature.class)
    Feature items(ItemsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(SocketablesFeature.class)
    Feature socketables(SocketablesFeature feature);

}
