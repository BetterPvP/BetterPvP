package me.mykindos.betterpvp.progression;

import dagger.BindsInstance;
import dagger.Component;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.framework.feature.CoreServices;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.progression.item.ProgressionFishBootstrap;
import me.mykindos.betterpvp.progression.profession.fishing.FishingHandler;
import me.mykindos.betterpvp.progression.profession.mining.MiningHandler;
import me.mykindos.betterpvp.progression.profession.skill.ProfessionNodeManager;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.forestflourisher.ForestFlourisher;
import me.mykindos.betterpvp.progression.profession.woodcutting.WoodcuttingHandler;
import me.mykindos.betterpvp.progression.profile.ProfessionProfileManager;

import java.util.Map;

/**
 * Everything the Progression plugin builds. The methods below are what other plugins may use from Progression.
 */
@Singleton
@Component(dependencies = CoreServices.class, modules = ProgressionModule.class)
public interface ProgressionComponent {

    Map<Class<?>, Provider<Feature>> features();

    ProgressionFishBootstrap fishBootstrap();

    ProfessionProfileManager professionProfileManager();

    ProfessionNodeManager professionNodeManager();

    FishingHandler fishingHandler();

    MiningHandler miningHandler();

    WoodcuttingHandler woodcuttingHandler();

    ForestFlourisher forestFlourisher();

    @Component.Factory
    interface Factory {
        ProgressionComponent create(@BindsInstance Progression plugin, CoreServices core);
    }

}
