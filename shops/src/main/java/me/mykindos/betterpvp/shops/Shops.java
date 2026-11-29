package me.mykindos.betterpvp.shops;

import com.google.inject.Injector;
import lombok.CustomLog;
import lombok.Getter;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.command.loader.CommandLoader;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.framework.ModuleLoadedEvent;
import me.mykindos.betterpvp.core.framework.feature.CoreServices;
import me.mykindos.betterpvp.core.framework.feature.FeatureRegistry;
import me.mykindos.betterpvp.core.locale.TranslationService;
import org.bukkit.Bukkit;

@CustomLog
public class Shops extends BPvPPlugin {

    private Core core;

    @Getter
    private ShopsComponent component;

    private CommandLoader commandLoader;
    private FeatureRegistry featureRegistry;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        core = (Core) Bukkit.getPluginManager().getPlugin("Core");
        if (core == null) {
            return;
        }

        final long start = System.nanoTime();
        TranslationService.registerBundle(this, "translations.shops");

        final CoreServices services = core.getServices();
        component = DaggerShopsComponent.factory().create(this, services);
        services.database().getConnection().runDatabaseMigrations(getClass().getClassLoader(), "classpath:shops-migrations/postgres/", "shops");

        Bukkit.getPluginManager().callEvent(new ModuleLoadedEvent("Shops"));

        commandLoader = new CommandLoader(this, services.commandManager());
        featureRegistry = new FeatureRegistry(this, commandLoader, services.updateEventExecutor());
        featureRegistry.enable(component.features());
        saveConfig();

        log.info("Shops enabled in {} ms", (System.nanoTime() - start) / 1_000_000).submit();
    }

    @Override
    public void onDisable() {
        if (featureRegistry != null) {
            featureRegistry.disable();
        }
    }

    @Override
    public void reload() {
        reloadConfig();
    }

    public void reloadCommands() {
        commandLoader.reload(getClass().getPackageName());
    }

    /**
     * Core's injector, for the core loaders that still fill command wrappers through Guice.
     */
    @Override
    public Injector getInjector() {
        return core.getInjector();
    }

}
