package me.mykindos.betterpvp.champions;

import com.google.inject.Injector;
import com.google.inject.TypeLiteral;
import lombok.CustomLog;
import lombok.Getter;
import lombok.SneakyThrows;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.combat.CombatConfig;
import me.mykindos.betterpvp.champions.effects.ChampionsEffectTypes;
import me.mykindos.betterpvp.champions.item.component.storage.ArmorStorageComponentSerializer;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.command.loader.CommandLoader;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.framework.ModuleLoadedEvent;
import me.mykindos.betterpvp.core.framework.feature.CoreServices;
import me.mykindos.betterpvp.core.framework.feature.FeatureRegistry;
import me.mykindos.betterpvp.core.framework.updater.UpdateEventExecutor;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDManager;
import me.mykindos.betterpvp.core.item.component.serialization.ComponentSerializationRegistry;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import me.mykindos.betterpvp.core.listener.loader.ListenerLoader;
import me.mykindos.betterpvp.core.locale.TranslationService;
import me.mykindos.betterpvp.core.menu.dialog.screen.GuiScreens;
import org.bukkit.Bukkit;
import org.bukkit.event.Listener;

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
        loadSkills(services.updateEventExecutor());
        commandLoader = new CommandLoader(this, services.commandManager());
        featureRegistry = new FeatureRegistry(this, commandLoader, services);
        featureRegistry.enable(component.features());

        core.getInjector().getInstance(GuiScreens.class).load("champions", Champions.class);
        core.getInjector().getInstance(UUIDManager.class).loadObjectsFromNamespace("champions");
        // Effect types register themselves when the class initialises
        Class.forName(ChampionsEffectTypes.class.getName());
        saveConfig();

        log.info("Champions enabled in {} ms", (System.nanoTime() - start) / 1_000_000).submit();
    }

    /**
     * Builds skills through Guice, from an injector that hands them the component's objects.
     */
    private void loadSkills(UpdateEventExecutor updateEventExecutor) {
        final Injector skillInjector = core.getInjector().createChildInjector(binder -> {
            binder.bind(Champions.class).toInstance(this);
            binder.bind(ChampionsManager.class).toInstance(component.championsManager());
            binder.bind(RoleManager.class).toInstance(component.roleManager());
            binder.bind(new TypeLiteral<TypedConfig<CombatConfig>>() {}).toInstance(component.combatConfig());
        });

        for (Skill skill : component.skillManager().loadSkills(skillInjector)) {
            if (skill instanceof Listener listener && skill.getClass().isAnnotationPresent(BPvPListener.class)) {
                ListenerLoader.register(this, listener);
                updateEventExecutor.register(skill);
            }
        }
        updateEventExecutor.sort();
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
