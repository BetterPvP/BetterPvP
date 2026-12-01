package me.mykindos.betterpvp.core.framework.feature;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.ClassKey;
import dagger.multibindings.IntoMap;
import dagger.multibindings.Multibinds;
import me.mykindos.betterpvp.core.effects.EffectsFeature;
import me.mykindos.betterpvp.core.framework.release.ReleaseWatchFeature;
import me.mykindos.betterpvp.core.framework.server.ServerMessagesFeature;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketablesFeature;
import me.mykindos.betterpvp.core.item.impl.ItemsFeature;
import me.mykindos.betterpvp.core.item.impl.buildersbox.BuildersBoxFeature;
import me.mykindos.betterpvp.core.item.impl.cannon.CannonballsFeature;
import me.mykindos.betterpvp.core.item.impl.cannon.CannonsFeature;
import me.mykindos.betterpvp.core.item.impl.cannon.loader.CannonWorldFeature;
import me.mykindos.betterpvp.core.tips.TipsFeature;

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
    @ClassKey(BuildersBoxFeature.class)
    Feature buildersBox(BuildersBoxFeature feature);

    @Binds
    @IntoMap
    @ClassKey(CannonballsFeature.class)
    Feature cannonballs(CannonballsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(CannonsFeature.class)
    Feature cannons(CannonsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(CannonWorldFeature.class)
    Feature cannonWorld(CannonWorldFeature feature);

    @Binds
    @IntoMap
    @ClassKey(EffectsFeature.class)
    Feature effects(EffectsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ItemsFeature.class)
    Feature items(ItemsFeature feature);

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
    @ClassKey(SocketablesFeature.class)
    Feature socketables(SocketablesFeature feature);

    @Binds
    @IntoMap
    @ClassKey(TipsFeature.class)
    Feature tips(TipsFeature feature);

}
