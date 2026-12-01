package me.mykindos.betterpvp.core.framework.feature;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.ClassKey;
import dagger.multibindings.IntoMap;
import me.mykindos.betterpvp.core.content.ContentFeature;
import me.mykindos.betterpvp.core.cutscene.CutscenesFeature;
import me.mykindos.betterpvp.core.loot.LootFeature;
import me.mykindos.betterpvp.core.loot.chest.LootChestsFeature;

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
    @ClassKey(ContentFeature.class)
    Feature content(ContentFeature feature);

    @Binds
    @IntoMap
    @ClassKey(CutscenesFeature.class)
    Feature cutscenes(CutscenesFeature feature);

    @Binds
    @IntoMap
    @ClassKey(LootChestsFeature.class)
    Feature lootChests(LootChestsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(LootFeature.class)
    Feature loot(LootFeature feature);

}
