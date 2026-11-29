package me.mykindos.betterpvp.progression;

import dagger.Binds;
import dagger.Module;
import dagger.Provides;
import dagger.multibindings.ClassKey;
import dagger.multibindings.IntoMap;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.progression.booster.BoostersFeature;
import me.mykindos.betterpvp.progression.profession.fishing.FishingConfig;
import me.mykindos.betterpvp.progression.profession.fishing.FishingFeature;
import me.mykindos.betterpvp.progression.profession.mining.MiningFeature;
import me.mykindos.betterpvp.progression.profession.skill.ProfessionNodesModule;
import me.mykindos.betterpvp.progression.profession.skill.fishing.FishingSkillsFeature;
import me.mykindos.betterpvp.progression.profession.skill.mining.MiningSkillsFeature;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.WoodcuttingSkillsFeature;
import me.mykindos.betterpvp.progression.profession.woodcutting.WoodcuttingFeature;

/**
 * The features of the Progression plugin. Each one is built only on servers it runs on.
 */
@Module(includes = ProfessionNodesModule.class)
interface ProgressionModule {

    @Binds
    @IntoMap
    @ClassKey(ProgressionFeature.class)
    Feature progression(ProgressionFeature feature);

    @Binds
    @IntoMap
    @ClassKey(BoostersFeature.class)
    Feature boosters(BoostersFeature feature);

    @Binds
    @IntoMap
    @ClassKey(FishingFeature.class)
    Feature fishing(FishingFeature feature);

    @Binds
    @IntoMap
    @ClassKey(FishingSkillsFeature.class)
    Feature fishingSkills(FishingSkillsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(MiningFeature.class)
    Feature mining(MiningFeature feature);

    @Binds
    @IntoMap
    @ClassKey(MiningSkillsFeature.class)
    Feature miningSkills(MiningSkillsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(WoodcuttingFeature.class)
    Feature woodcutting(WoodcuttingFeature feature);

    @Binds
    @IntoMap
    @ClassKey(WoodcuttingSkillsFeature.class)
    Feature woodcuttingSkills(WoodcuttingSkillsFeature feature);

    @Provides
    @Singleton
    static TypedConfig<FishingConfig> fishingConfig(Progression plugin) {
        return TypedConfig.of(plugin, "config", FishingConfig::read);
    }

}
