package me.mykindos.betterpvp.core.framework.feature;

import dagger.Module;
import dagger.multibindings.Multibinds;

import java.util.Map;

/**
 * Core's features, each put into the map with {@code @Binds @IntoMap @ClassKey}, as in the plugins.
 * <p>
 * The bindings live in one file per area of core: {@link CoreItemFeatures}, {@link CoreWorldFeatures} and
 * {@link CoreSystemFeatures}.
 */
@Module(includes = {CoreItemFeatures.class, CoreSystemFeatures.class, CoreWorldFeatures.class})
interface CoreFeaturesModule {

    @Multibinds
    Map<Class<?>, Feature> features();

}
