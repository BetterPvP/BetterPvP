package me.mykindos.betterpvp.champions;

import dagger.BindsInstance;
import dagger.Component;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.builds.BuildManager;
import me.mykindos.betterpvp.champions.champions.builds.screen.SkillScreens;
import me.mykindos.betterpvp.champions.champions.npc.KitSelectorListener;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.champions.champions.skills.ChampionsSkillManager;
import me.mykindos.betterpvp.champions.combat.CombatConfig;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.feature.CoreServices;
import me.mykindos.betterpvp.core.framework.feature.Feature;

import java.util.Map;

/**
 * Everything the Champions plugin builds. The methods below are what other plugins, and objects Champions builds
 * by hand, may use from Champions.
 */
@Singleton
@Component(dependencies = CoreServices.class, modules = ChampionsModule.class)
public interface ChampionsComponent {

    Map<Class<?>, Provider<Feature>> features();

    ChampionsManager championsManager();

    ChampionsSkillManager skillManager();

    RoleManager roleManager();

    BuildManager buildManager();

    SkillScreens skillScreens();

    KitSelectorListener kitSelectorListener();

    TypedConfig<CombatConfig> combatConfig();

    @Component.Factory
    interface Factory {
        ChampionsComponent create(@BindsInstance Champions plugin, CoreServices core);
    }

}
