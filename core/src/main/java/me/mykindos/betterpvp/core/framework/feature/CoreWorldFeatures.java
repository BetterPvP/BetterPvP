package me.mykindos.betterpvp.core.framework.feature;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.ClassKey;
import dagger.multibindings.IntoMap;
import me.mykindos.betterpvp.core.cutscene.CutscenesFeature;
import me.mykindos.betterpvp.core.scene.SceneFeature;
import me.mykindos.betterpvp.core.scene.behavior.SceneScriptsFeature;
import me.mykindos.betterpvp.core.scene.mob.SceneMobsFeature;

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
    @ClassKey(CutscenesFeature.class)
    Feature cutscenes(CutscenesFeature feature);

    @Binds
    @IntoMap
    @ClassKey(SceneFeature.class)
    Feature scene(SceneFeature feature);

    @Binds
    @IntoMap
    @ClassKey(SceneMobsFeature.class)
    Feature sceneMobs(SceneMobsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(SceneScriptsFeature.class)
    Feature sceneScripts(SceneScriptsFeature feature);

}
