package me.mykindos.betterpvp.clans;

import dagger.Binds;
import dagger.Module;
import dagger.Provides;
import dagger.multibindings.ClassKey;
import dagger.multibindings.IntoMap;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.quest.ClanQuestsFeature;
import me.mykindos.betterpvp.clans.world.generic.DayNightConfig;
import me.mykindos.betterpvp.clans.world.generic.WorldRulesFeature;
import me.mykindos.betterpvp.clans.world.mine.TrainingMineConfig;
import me.mykindos.betterpvp.clans.world.mine.TrainingMineFeature;
import me.mykindos.betterpvp.clans.world.props.PropsFeature;
import me.mykindos.betterpvp.clans.world.residents.ResidentsFeature;
import me.mykindos.betterpvp.clans.world.whatsnew.WhatsNewFeature;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.feature.Feature;

/**
 * The features of the Clans plugin and their settings. Each feature is built only on servers it runs on.
 */
@Module
interface ClansModule {

    @Binds
    @IntoMap
    @ClassKey(ClanQuestsFeature.class)
    Feature clanQuests(ClanQuestsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(PropsFeature.class)
    Feature props(PropsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ResidentsFeature.class)
    Feature residents(ResidentsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(TrainingMineFeature.class)
    Feature trainingMine(TrainingMineFeature feature);

    @Binds
    @IntoMap
    @ClassKey(WhatsNewFeature.class)
    Feature whatsNew(WhatsNewFeature feature);

    @Binds
    @IntoMap
    @ClassKey(WorldRulesFeature.class)
    Feature worldRules(WorldRulesFeature feature);

    @Provides
    @Singleton
    static TypedConfig<DayNightConfig> dayNightConfig(Clans plugin) {
        return TypedConfig.of(plugin, "config", DayNightConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<TrainingMineConfig> trainingMineConfig(Clans plugin) {
        return TypedConfig.of(plugin, "config", TrainingMineConfig::read);
    }

}
