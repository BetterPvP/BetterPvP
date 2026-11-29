package me.mykindos.betterpvp.clans;

import com.google.inject.Inject;
import com.google.inject.Injector;
import com.google.inject.Singleton;
import lombok.CustomLog;
import lombok.Getter;
import lombok.Setter;
import me.mykindos.betterpvp.clans.achievements.loader.ClansAchievementLoader;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.writer.ClanBank;
import me.mykindos.betterpvp.clans.clans.writer.ClanWriter;
import me.mykindos.betterpvp.clans.clans.map.MapHandler;
import me.mykindos.betterpvp.clans.clans.core.EnergyItem;
import me.mykindos.betterpvp.clans.clans.explosion.ExplosiveResistanceBootstrap;
import me.mykindos.betterpvp.clans.clans.loot.ClanEnergyLoot;
import me.mykindos.betterpvp.clans.commands.ClansCommandLoader;
import me.mykindos.betterpvp.clans.display.ClanHudInfo;
import me.mykindos.betterpvp.clans.display.ClansSidebarListener;
import me.mykindos.betterpvp.clans.injector.ClansInjectorModule;
import me.mykindos.betterpvp.clans.leaderboards.ClansLeaderboardLoader;
import me.mykindos.betterpvp.clans.listener.ClansListenerLoader;
import me.mykindos.betterpvp.clans.tips.ClansTipLoader;
import me.mykindos.betterpvp.clans.world.camp.CampStore;
import me.mykindos.betterpvp.clans.world.ship.ShipService;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.config.Config;
import me.mykindos.betterpvp.core.config.ConfigInjectorModule;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.framework.CurrentMode;
import me.mykindos.betterpvp.core.framework.ModuleLoadedEvent;
import me.mykindos.betterpvp.core.framework.adapter.Adapters;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapters;
import me.mykindos.betterpvp.core.framework.feature.CoreServices;
import me.mykindos.betterpvp.core.framework.feature.FeatureRegistry;
import me.mykindos.betterpvp.core.framework.sidebar.Sidebar;
import me.mykindos.betterpvp.core.framework.sidebar.SidebarController;
import me.mykindos.betterpvp.core.framework.sidebar.SidebarType;
import me.mykindos.betterpvp.core.framework.updater.UpdateEventExecutor;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemLoader;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDManager;
import me.mykindos.betterpvp.core.locale.TranslationService;
import me.mykindos.betterpvp.core.loot.serialization.LootEntryRegistry;
import me.mykindos.betterpvp.core.utilities.UtilWorld;
import me.mykindos.betterpvp.core.world.WorldHandler;
import me.mykindos.betterpvp.core.world.content.WorldContentService;
import me.mykindos.betterpvp.core.world.model.BPvPWorld;
import org.bukkit.Bukkit;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.entity.Player;
import org.reflections.Reflections;
import org.reflections.scanners.Scanners;

import java.lang.reflect.Field;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Singleton
@CustomLog
public class Clans extends BPvPPlugin {

    private final String PACKAGE = getClass().getPackageName();

    @Getter
    @Setter
    private Injector injector;

    @Inject
    private UpdateEventExecutor updateEventExecutor;

    private ClanManager clanManager;

    @Getter
    private ClansComponent component;

    private FeatureRegistry featureRegistry;

    @Override
    public void onLoad() {
        LootEntryRegistry.register("given_clan_energy", (obj, strategy) -> {
            EnergyItem energyType = EnergyItem.valueOf(obj.get("energyType").getAsString());
            int minAmount = obj.get("minAmount").getAsInt();
            int maxAmount = obj.get("maxAmount").getAsInt();
            boolean autoDeposit = obj.has("autoDeposit") && obj.get("autoDeposit").getAsBoolean();
            return ClanEnergyLoot.given(energyType, strategy, minAmount, maxAmount, autoDeposit);
        });

        LootEntryRegistry.register("dropped_clan_energy", (obj, strategy) -> {
            EnergyItem energyType = EnergyItem.valueOf(obj.get("energyType").getAsString());
            int minAmount = obj.get("minAmount").getAsInt();
            int maxAmount = obj.get("maxAmount").getAsInt();
            boolean autoDeposit = obj.has("autoDeposit") && obj.get("autoDeposit").getAsBoolean();
            return ClanEnergyLoot.dropped(energyType, strategy, minAmount, maxAmount, autoDeposit);
        });
    }

    @Override
    public void onEnable() {
        saveDefaultConfig();

        var core = (Core) Bukkit.getPluginManager().getPlugin("Core");
        if (core != null) {
            TranslationService.registerBundle(this, "translations.clans");

            core.setCurrentMode(CurrentMode.CLANS);

            setupVoidWorld();

            // Before anything is built, since ClanManager reads its tables as it is constructed
            core.getServices().database().getConnection().runDatabaseMigrations(getClass().getClassLoader(), "classpath:clans-migrations/postgres/", "clans");

            Reflections reflections = new Reflections(PACKAGE, Scanners.FieldsAnnotated);
            Set<Field> fields = reflections.getFieldsAnnotatedWith(Config.class);

            injector = core.getInjector().createChildInjector(new ClansInjectorModule(this),
                    new ConfigInjectorModule(this, fields));
            injector.injectMembers(this);

            Bukkit.getPluginManager().callEvent(new ModuleLoadedEvent("Clans"));

            var listenerLoader = injector.getInstance(ClansListenerLoader.class);
            listenerLoader.registerListeners(PACKAGE);

            var clansCommandLoader = injector.getInstance(ClansCommandLoader.class);
            clansCommandLoader.loadCommands(PACKAGE);

            final CoreServices services = core.getServices();
            component = DaggerClansComponent.factory().create(this, services, new InjectorClansGuiceServices(injector));
            featureRegistry = new FeatureRegistry(this, clansCommandLoader, services);
            featureRegistry.enable(component.features());

            var clanTipManager = injector.getInstance(ClansTipLoader.class);
            clanTipManager.loadTips(PACKAGE);

            clanManager = injector.getInstance(ClanManager.class);
            clanManager.loadFromList(clanManager.getRepository().getAll());
            injector.getInstance(ClanBank.class).sync(clanManager.getObjects().values());

            var clansSidebar = injector.getInstance(ClansSidebarListener.class);
            var sidebarController = injector.getInstance(SidebarController.class);
            if (clansSidebar.isEnabled()) {
                sidebarController.setDefaultProvider(gamer -> new Sidebar(gamer, getConfig().getString("server.sidebar.title"), SidebarType.GENERAL));
                sidebarController.setHudProvider(injector.getInstance(ClanHudInfo.class)::render);
            }

            var leaderboardLoader = injector.getInstance(ClansLeaderboardLoader.class);
            leaderboardLoader.registerLeaderboards(PACKAGE);

            var clansAchievementLoader = injector.getInstance(ClansAchievementLoader.class);
            clansAchievementLoader.loadAll(PACKAGE);

            updateEventExecutor.loadPlugin(this);

            var uuidManager = injector.getInstance(UUIDManager.class);
            uuidManager.loadObjectsFromNamespace("clans");

            final Adapters adapters = new Adapters(this);
            final Reflections reflectionAdapters = new Reflections(PACKAGE);
            adapters.loadAdapters(builtByGuice(reflectionAdapters.getTypesAnnotatedWith(PluginAdapter.class)));
            adapters.loadAdapters(builtByGuice(reflectionAdapters.getTypesAnnotatedWith(PluginAdapters.class)));

            final ItemLoader itemLoader = new ItemLoader(this);
            itemLoader.load(adapters, builtByGuice(reflectionAdapters.getTypesAnnotatedWith(ItemKey.class)));
            this.registerItems();
        }
    }

    private static Set<Class<?>> builtByGuice(Set<Class<?>> scanned) {
        return scanned.stream().filter(type -> !ClansDaggerPackages.owns(type)).collect(Collectors.toSet());
    }

    private static void setupVoidWorld() {
        World voidWorld = UtilWorld.createWorld(new WorldCreator(BPvPWorld.VOID_WORLD_NAME));
        if (voidWorld != null) {
            voidWorld.setViewDistance(3);
            voidWorld.setSimulationDistance(3);
            voidWorld.setAutoSave(false);
            voidWorld.setGameRule(GameRules.SPAWN_MOBS, false);
            Location spawnPoint = new Location(voidWorld, 0.5, 1, 0.5);
            spawnPoint.getChunk().setForceLoaded(true);
            voidWorld.setSpawnLocation(spawnPoint);
            voidWorld.setGameRule(GameRules.SHOW_ADVANCEMENT_MESSAGES, false);
            voidWorld.setGameRule(GameRules.ADVANCE_TIME, false);
            voidWorld.setGameRule(GameRules.KEEP_INVENTORY, true);
        }
    }

    private void registerItems() {
        this.injector.getInstance(ExplosiveResistanceBootstrap.class).register();
    }


    @Override
    public void onDisable() {
        if (featureRegistry != null) {
            featureRegistry.disable();
        }
        if (injector != null) {
            injector.getInstance(ClanWriter.class).flushProperties(false);
            // Un-paste every ship before the worlds save. The hulls are drawn fresh each boot from their structures, so
            // letting them reach disk would bake a copy into the map that no longer tracks the structure it came from.
            injector.getInstance(ShipService.class).restoreAll();

            // Unload world content so each archetype's onDeactivate fires on a graceful shutdown. In-flight respawn
            // points are already persisted synchronously as they are mined, so no final flush is needed here.
            injector.getInstance(WorldContentService.class).release(this);

            // Waited on, since the server stops right after and a camp's last changes would be lost with an async write.
            try {
                injector.getInstance(CampStore.class).flush().get(10, TimeUnit.SECONDS);
            } catch (Exception exception) {
                log.error("Could not write camp records on shutdown", exception).submit();
            }

            // Persist the minimap cache synchronously so a restart keeps the generated map instead of re-caching it.
            injector.getInstance(MapHandler.class).saveMapDataNow();
        }
    }
}
