package me.mykindos.betterpvp.champions;

import com.google.inject.Injector;
import lombok.CustomLog;
import lombok.Getter;
import lombok.SneakyThrows;
import me.mykindos.betterpvp.champions.effects.ChampionsEffectTypes;
import me.mykindos.betterpvp.champions.item.component.storage.ArmorStorageComponentSerializer;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.command.loader.CommandLoader;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.framework.ModuleLoadedEvent;
import me.mykindos.betterpvp.core.framework.feature.CoreServices;
import me.mykindos.betterpvp.core.framework.feature.FeatureRegistry;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDManager;
import me.mykindos.betterpvp.core.item.component.serialization.ComponentSerializationRegistry;
import me.mykindos.betterpvp.core.locale.TranslationService;
import me.mykindos.betterpvp.core.menu.dialog.screen.GuiScreens;
import org.bukkit.Bukkit;

@CustomLog
public class Champions extends BPvPPlugin {

    private Core core;

    @Getter
    private ChampionsComponent component;

    private CommandLoader commandLoader;
    private FeatureRegistry featureRegistry;

    @SneakyThrows
    @Override
    public void onEnable() {
        saveDefaultConfig();

        core = (Core) Bukkit.getPluginManager().getPlugin("Core");
        if (core == null) {
            return;
        }

        final long start = System.nanoTime();
        TranslationService.registerBundle(this, "translations.champions");

        final CoreServices services = core.getServices();
        component = DaggerChampionsComponent.factory().create(this, services);
        services.database().getConnection().runDatabaseMigrations(getClass().getClassLoader(),
                "classpath:champions-migrations/postgres/", "champions");

        Bukkit.getPluginManager().callEvent(new ModuleLoadedEvent("Champions"));

        core.getInjector().getInstance(ComponentSerializationRegistry.class)
                .register(new ArmorStorageComponentSerializer());

        // Skills come first, because achievements and build menus list them when they are built
        component.skillManager().loadSkills();
        commandLoader = new CommandLoader(this, services.commandManager(), services.clientManager());
        featureRegistry = new FeatureRegistry(this, commandLoader, services);
        featureRegistry.enable(component.features());

        core.getInjector().getInstance(GuiScreens.class).load("champions", Champions.class);
        core.getInjector().getInstance(UUIDManager.class).loadObjectsFromNamespace("champions");
        // Effect types register themselves when the class initialises
        Class.forName(ChampionsEffectTypes.class.getName());
        saveConfig();

        log.info("Champions enabled in {} ms", (System.nanoTime() - start) / 1_000_000).submit();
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
     * Core's injector, which fills command wrappers.
     */
    @Override
    public Injector getInjector() {
        return core.getInjector();
    }

}
