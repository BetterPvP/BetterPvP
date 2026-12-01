package me.mykindos.betterpvp.game;

import com.google.inject.Injector;
import lombok.CustomLog;
import lombok.Getter;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.command.loader.CommandLoader;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.framework.CurrentMode;
import me.mykindos.betterpvp.core.framework.ModuleLoadedEvent;
import me.mykindos.betterpvp.core.framework.feature.CoreServices;
import me.mykindos.betterpvp.core.framework.feature.FeatureRegistry;
import me.mykindos.betterpvp.core.locale.TranslationService;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

@CustomLog
public final class GamePlugin extends BPvPPlugin {

    private Core core;

    @Getter
    private GameComponent component;

    private FeatureRegistry featureRegistry;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        core = (Core) Bukkit.getPluginManager().getPlugin("Core");
        if (core == null) {
            log.error("Core plugin not found!").submit();
            return;
        }

        core.setCurrentMode(CurrentMode.CHAMPIONS);

        final CoreServices services = core.getServices();
        component = DaggerGameComponent.factory().create(this, services,
                JavaPlugin.getPlugin(Champions.class).getComponent());
        services.database().getConnection().runDatabaseMigrations(getClass().getClassLoader(),
                "classpath:game-migrations/postgres", "game");
        Bukkit.getPluginManager().callEvent(new ModuleLoadedEvent("Game"));

        TranslationService.registerBundle(this, "translations.game");

        featureRegistry = new FeatureRegistry(this,
                new CommandLoader(this, services.commandManager(), services.clientManager()), services);
        featureRegistry.enable(component.features());
        // Commands write their missing defaults into config.yml
        saveConfig();

        component.gameMapHandler().selectRandomGameAndMap();
        component.transitionHandler().checkStateRequirements();

        component.serverController().setAcceptingPlayers(true);
        log.info("Game is now accepting players").submit();
    }

    @Override
    public void onDisable() {
        if (component == null) {
            return;
        }
        component.mapManager().unload();
        featureRegistry.disable();
    }

    @Override
    public void reload() {
        reloadConfig();
    }

    /**
     * Core's injector, which fills command wrappers.
     */
    @Override
    public Injector getInjector() {
        return core.getInjector();
    }

}
