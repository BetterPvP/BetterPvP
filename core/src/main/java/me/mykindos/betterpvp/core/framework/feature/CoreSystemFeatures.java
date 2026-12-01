package me.mykindos.betterpvp.core.framework.feature;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.ClassKey;
import dagger.multibindings.IntoMap;
import me.mykindos.betterpvp.core.chat.ChatFeature;
import me.mykindos.betterpvp.core.effects.EffectsFeature;
import me.mykindos.betterpvp.core.framework.release.ReleaseWatchFeature;
import me.mykindos.betterpvp.core.framework.server.ServerMessagesFeature;
import me.mykindos.betterpvp.core.tips.TipsFeature;

/**
 * The features of core's commands, the framework, combat, effects, chat and the smaller systems: the packages every
 * core package the item and world lists don't name. Each lane of the move to Dagger adds its features to its own file,
 * one {@code @Binds @IntoMap @ClassKey} block per feature in class-name order, so lanes don't conflict.
 */
@Module
interface CoreSystemFeatures {

    @Binds
    @IntoMap
    @ClassKey(ChatFeature.class)
    Feature chat(ChatFeature feature);

    @Binds
    @IntoMap
    @ClassKey(EffectsFeature.class)
    Feature effects(EffectsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ReleaseWatchFeature.class)
    Feature releaseWatch(ReleaseWatchFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ServerMessagesFeature.class)
    Feature serverMessages(ServerMessagesFeature feature);

    @Binds
    @IntoMap
    @ClassKey(TipsFeature.class)
    Feature tips(TipsFeature feature);

}
