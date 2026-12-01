package me.mykindos.betterpvp.progression;

import com.google.common.base.Preconditions;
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
import me.mykindos.betterpvp.core.loot.serialization.LootEntryRegistry;
import me.mykindos.betterpvp.progression.profession.fishing.loot.FishLoot;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;

@CustomLog
public class Progression extends BPvPPlugin {

    private Core core;

    @Getter
    private ProgressionComponent component;

    private CommandLoader commandLoader;
    private FeatureRegistry featureRegistry;

    @Override
    public void onLoad() {
        // Register "fish" loot entry parser before Core's onEnable populates the registry.
        LootEntryRegistry.register("fish", (obj, strategy) -> {
            final Core core = (Core) Bukkit.getPluginManager().getPlugin("Core");
            if (core == null) throw new IllegalStateException("Core plugin not loaded");
            final String itemId = obj.get("itemId").getAsString();
            final NamespacedKey itemKey = NamespacedKey.fromString(itemId);
            Preconditions.checkNotNull(itemKey, "Invalid item ID: " + itemId);
            final String displayName = obj.get("displayName").getAsString();
            final int minWeight = obj.get("minWeight").getAsInt();
            final int maxWeight = obj.get("maxWeight").getAsInt();
            return new FishLoot(core.getServices().itemFactory(), itemKey, displayName, minWeight, maxWeight, strategy, ctx -> true);
        });
    }

    @Override
    public void onEnable() {
        saveDefaultConfig();

        core = (Core) Bukkit.getPluginManager().getPlugin("Core");
        if (core == null) {
            return;
        }

        final long start = System.nanoTime();
        TranslationService.registerBundle(this, "translations.progression");

        final CoreServices services = core.getServices();
        component = DaggerProgressionComponent.factory().create(this, services);
        services.database().getConnection().runDatabaseMigrations(getClass().getClassLoader(), "classpath:progression-migrations/postgres/", "progression");

        Bukkit.getPluginManager().callEvent(new ModuleLoadedEvent("Progression"));

        // Fish items have to exist before the fishing loot table loads, which happens as the fishing feature enables
        component.fishBootstrap().register();

        commandLoader = new CommandLoader(this, services.commandManager(), services.clientManager());
        featureRegistry = new FeatureRegistry(this, commandLoader, services);
        featureRegistry.enable(component.features());
        saveConfig();

        log.info("Progression enabled in {} ms", (System.nanoTime() - start) / 1_000_000).submit();
    }

    @Override
    public void onDisable() {
        if (featureRegistry != null) {
            featureRegistry.disable();
        }
        LootEntryRegistry.unregister("fish");
    }

    @Override
    public void reload() {
        if (getWebConfigLoader() != null) {
            getWebConfigLoader().resetWebConfigStatus();
        }
        reloadConfig();
    }

    public void reloadCommands() {
        commandLoader.reload(getClass().getPackageName());
    }

    /**
     * Core's injector, which fills command wrappers and item loading.
     */
    @Override
    public Injector getInjector() {
        return core.getInjector();
    }

}
