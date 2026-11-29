package me.mykindos.betterpvp.champions.injector;

import com.google.inject.AbstractModule;
import com.google.inject.Provides;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.commands.KitConfig;
import me.mykindos.betterpvp.champions.champions.skills.SkillDisplayConfig;
import me.mykindos.betterpvp.champions.combat.CombatConfig;
import me.mykindos.betterpvp.core.config.TypedConfig;

public class ChampionsInjectorModule extends AbstractModule {

    private final Champions plugin;

    public ChampionsInjectorModule(Champions plugin) {
        this.plugin = plugin;

    }

    @Override
    protected void configure() {
        bind(Champions.class).toInstance(plugin);
    }

    @Provides
    @Singleton
    TypedConfig<CombatConfig> combatConfig(Champions plugin) {
        return TypedConfig.of(plugin, "config", CombatConfig::read);
    }

    @Provides
    @Singleton
    TypedConfig<KitConfig> kitConfig(Champions plugin) {
        return TypedConfig.of(plugin, "config", KitConfig::read);
    }

    @Provides
    @Singleton
    TypedConfig<SkillDisplayConfig> skillDisplayConfig(Champions plugin) {
        return TypedConfig.of(plugin, "config", SkillDisplayConfig::read);
    }

}
