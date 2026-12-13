package me.mykindos.betterpvp.shops;

import lombok.CustomLog;
import lombok.Getter;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.framework.ModuleLoadedEvent;
import me.mykindos.betterpvp.core.framework.feature.CoreServices;
import me.mykindos.betterpvp.core.locale.TranslationService;
import org.bukkit.Bukkit;

@CustomLog
public class Shops extends BPvPPlugin {

    private Core core;

    @Getter
    private ShopsComponent component;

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

        enableFeatures(services, component.features());
        saveConfig();

        log.info("Shops enabled in {} ms", (System.nanoTime() - start) / 1_000_000).submit();
    }

    @Override
    public void onDisable() {
        disableFeatures();
    }

    @Override
    public void reload() {
        reloadConfig();
    }
}
