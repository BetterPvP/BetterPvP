package me.mykindos.betterpvp.core.framework.feature;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.ClassKey;
import dagger.multibindings.IntoMap;
import dagger.multibindings.Multibinds;
import me.mykindos.betterpvp.core.cooldowns.CooldownsFeature;
import me.mykindos.betterpvp.core.energy.EnergyFeature;
import me.mykindos.betterpvp.core.exceptions.ExceptionReportsFeature;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketablesFeature;
import me.mykindos.betterpvp.core.item.impl.ItemsFeature;
import me.mykindos.betterpvp.core.item.impl.buildersbox.BuildersBoxFeature;
import me.mykindos.betterpvp.core.item.impl.cannon.CannonballsFeature;
import me.mykindos.betterpvp.core.item.impl.cannon.CannonsFeature;
import me.mykindos.betterpvp.core.item.impl.cannon.loader.CannonWorldFeature;
import me.mykindos.betterpvp.core.scheduler.TaskSchedulerFeature;
import me.mykindos.betterpvp.core.settings.SettingsFeature;
import me.mykindos.betterpvp.core.tracking.ActivityTrackingFeature;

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
    @ClassKey(ActivityTrackingFeature.class)
    Feature activityTracking(ActivityTrackingFeature feature);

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
    @ClassKey(CooldownsFeature.class)
    Feature cooldowns(CooldownsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(EnergyFeature.class)
    Feature energy(EnergyFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ExceptionReportsFeature.class)
    Feature exceptionReports(ExceptionReportsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ItemsFeature.class)
    Feature items(ItemsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(SettingsFeature.class)
    Feature settings(SettingsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(SocketablesFeature.class)
    Feature socketables(SocketablesFeature feature);

    @Binds
    @IntoMap
    @ClassKey(TaskSchedulerFeature.class)
    Feature taskScheduler(TaskSchedulerFeature feature);

}
