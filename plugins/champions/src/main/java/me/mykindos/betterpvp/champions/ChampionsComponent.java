package me.mykindos.betterpvp.champions;

import dagger.BindsInstance;
import dagger.Component;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.npc.KitSelectorListener;
import me.mykindos.betterpvp.champions.champions.skills.ChampionsSkillManager;
import me.mykindos.betterpvp.champions.item.augment.AugmentResolver;
import me.mykindos.betterpvp.champions.item.augment.SkillAugmentRegistry;
import me.mykindos.betterpvp.champions.item.augment.UnidentifiedAugments;
import me.mykindos.betterpvp.core.framework.feature.CoreServices;
import me.mykindos.betterpvp.core.framework.feature.Feature;

import java.util.Map;

/**
 * Everything the Champions plugin builds. The methods below, and those of {@link ChampionsServices}, are what other
 * plugins and objects Champions builds by hand may use from Champions.
 */
@Singleton
@Component(dependencies = CoreServices.class, modules = ChampionsModule.class)
public interface ChampionsComponent extends ChampionsServices {

    Map<Class<?>, Provider<Feature>> features();

    ChampionsSkillManager skillManager();

    KitSelectorListener kitSelectorListener();

    SkillAugmentRegistry skillAugmentRegistry();

    AugmentResolver augmentResolver();

    UnidentifiedAugments unidentifiedAugments();

    @Component.Factory
    interface Factory {
        ChampionsComponent create(@BindsInstance Champions plugin, CoreServices core);
    }

}
