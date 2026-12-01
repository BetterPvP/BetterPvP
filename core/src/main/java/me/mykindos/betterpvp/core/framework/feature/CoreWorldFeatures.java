package me.mykindos.betterpvp.core.framework.feature;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.ClassKey;
import dagger.multibindings.IntoMap;
import me.mykindos.betterpvp.core.supplycrate.SupplyCratesFeature;

/**
 * The features of core's worlds, scenes, quests and their content: the packages {@code world}, {@code scene},
 * {@code quest}, {@code cutscene}, {@code loot}, {@code supplycrate}, {@code content}, {@code light} and {@code sound}.
 * Each lane of the move to Dagger adds its features to its own file, one {@code @Binds @IntoMap @ClassKey} block per
 * feature in class-name order, so lanes don't conflict.
 */
@Module
interface CoreWorldFeatures {
    @Binds
    @IntoMap
    @ClassKey(SupplyCratesFeature.class)
    Feature supplyCrates(SupplyCratesFeature feature);

}
