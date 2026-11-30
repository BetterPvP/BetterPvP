package me.mykindos.betterpvp.core;

import com.google.inject.Guice;
import com.google.inject.Inject;
import com.google.inject.Injector;
import lombok.CustomLog;
import lombok.Getter;
import lombok.Setter;
import me.mykindos.betterpvp.core.block.SmartBlockModule;
import me.mykindos.betterpvp.core.block.data.manager.SmartBlockDataManager;
import me.mykindos.betterpvp.core.block.impl.CoreBlockBootstrap;
import me.mykindos.betterpvp.core.client.achievements.loader.CoreAchievementLoader;
import me.mykindos.betterpvp.core.client.punishments.rules.RuleManager;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.stats.impl.GlobalCombatStatsRepository;
import me.mykindos.betterpvp.core.command.loader.CoreCommandLoader;
import me.mykindos.betterpvp.core.config.Config;
import me.mykindos.betterpvp.core.config.ConfigInjectorModule;
import me.mykindos.betterpvp.core.coretips.CoreTipLoader;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.framework.feature.FeatureRegistry;
import me.mykindos.betterpvp.core.framework.net.NetworkLayer;
import me.mykindos.betterpvp.core.framework.net.ServerLabel;
import me.mykindos.betterpvp.core.world.site.storage.LocalSiteRecordImport;
import me.mykindos.betterpvp.core.world.site.storage.SiteStorage;
import me.mykindos.betterpvp.core.framework.CurrentMode;
import me.mykindos.betterpvp.core.framework.adapter.Adapters;
import me.mykindos.betterpvp.core.framework.agones.AgonesLifecycle;
import me.mykindos.betterpvp.core.framework.agones.ServerDrain;
import me.mykindos.betterpvp.core.framework.metrics.ServerMetrics;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapters;
import me.mykindos.betterpvp.core.framework.events.ServerStartEvent;
import me.mykindos.betterpvp.core.framework.updater.UpdateEventExecutor;
import me.mykindos.betterpvp.core.imbuement.ImbuementRecipeBootstrap;
import me.mykindos.betterpvp.core.framework.feature.CoreBridgeModule;
import me.mykindos.betterpvp.core.framework.feature.CoreComponent;
import me.mykindos.betterpvp.core.framework.feature.DaggerCoreComponent;
import me.mykindos.betterpvp.core.framework.feature.GuiceCoreServices;
import me.mykindos.betterpvp.core.injector.CoreInjectorModule;
import me.mykindos.betterpvp.core.menu.dialog.screen.GuiScreens;
import me.mykindos.betterpvp.core.inventory.InvUI;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemLoader;
import me.mykindos.betterpvp.core.item.component.impl.stat.StatTypeRegistry;
import me.mykindos.betterpvp.core.item.component.impl.stat.StatTypes;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDManager;
import me.mykindos.betterpvp.core.leaderboards.CoreLeaderboardLoader;
import me.mykindos.betterpvp.core.listener.loader.CoreListenerLoader;
import me.mykindos.betterpvp.core.locale.TranslationService;
import me.mykindos.betterpvp.core.logging.LoggerFactory;
import me.mykindos.betterpvp.core.logging.appenders.DatabaseAppender;
import me.mykindos.betterpvp.core.logging.appenders.LegacyAppender;
import me.mykindos.betterpvp.core.metal.MetalRecipeBootstrap;
import me.mykindos.betterpvp.core.metal.casting.CastingMoldBootstrap;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import me.mykindos.betterpvp.core.sound.SoundManager;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.model.OrientedVector;
import net.megavex.scoreboardlibrary.api.ScoreboardLibrary;
import net.megavex.scoreboardlibrary.api.exception.NoPacketAdapterAvailableException;
import net.megavex.scoreboardlibrary.api.noop.NoopScoreboardLibrary;
import org.bukkit.configuration.serialization.ConfigurationSerialization;
import org.reflections.Reflections;
import org.reflections.scanners.Scanners;

import java.lang.reflect.Field;
import java.time.LocalDate;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

@CustomLog
public class Core extends BPvPPlugin {

    public static final String PACKAGE = Core.class.getPackageName();

    @Getter
    @Setter
    private Injector injector;

    private Database database;

    @Getter
    private CoreComponent services;

    private ClientManager clientManager;

    private FeatureRegistry featureRegistry;

    @Inject
    private UpdateEventExecutor updateEventExecutor;

    @Getter
    private ScoreboardLibrary scoreboardLibrary;

    @Getter
    @Setter
    private CurrentMode currentMode;

    @Getter
    @Setter
    private static Realm currentRealm = new Realm(-1,new Server(-1, "Uninitialized"), new Season(-1, "Uninitialized", LocalDate.now()));

    @Override
    public void onEnable() {
        saveDefaultConfig();
        ConfigurationSerialization.registerClass(OrientedVector.class);
        TranslationService.registerGlobalTranslator();
        TranslationService.registerBundle(this, "translations.core");


        // Add this appender first to ensure we still capture all logs before database is initialized
        LoggerFactory.getInstance().addAppender(new LegacyAppender());

        final Adapters adapters = new Adapters(this);
        Reflections fieldReflections = new Reflections(PACKAGE, Scanners.FieldsAnnotated);
        Reflections reflections = new Reflections(PACKAGE);
        Set<Field> fields = fieldReflections.getFieldsAnnotatedWith(Config.class);

        // Dagger and Guice each ask the other for the services the other builds, so each service exists once whichever
        // side is asked.
        final AtomicReference<Injector> guice = new AtomicReference<>();
        services = DaggerCoreComponent.factory().create(this, new GuiceCoreServices(guice::get));
        injector = Guice.createInjector(new CoreInjectorModule(this),
                new ConfigInjectorModule(this, fields),
                new SmartBlockModule(),
                new CoreBridgeModule(services));
        guice.set(injector);

        this.database = injector.getInstance(Database.class);
        database.getConnection().runDatabaseMigrations(getClass().getClassLoader(), "classpath:core-migrations/postgres/", "global");

        setupServerAndSeason();
        injector.getInstance(ServerLabel.class).claim();
        injector.getInstance(LocalSiteRecordImport.class).run();
        injector.injectMembers(this);

        // Core's own features first, so the classpath scans below skip whatever they registered
        featureRegistry = new FeatureRegistry(this, injector.getInstance(CoreCommandLoader.class), services);
        featureRegistry.enable(services.features());
        setFeatureTypes(featureRegistry.registeredTypes());

        final ItemLoader itemLoader = new ItemLoader(this);
        itemLoader.load(adapters, notRegisteredByFeature(reflections.getTypesAnnotatedWith(ItemKey.class)));
        this.registerItems();

        LoggerFactory.getInstance().addAppender(new DatabaseAppender(database, this));

        var coreListenerLoader = injector.getInstance(CoreListenerLoader.class);
        coreListenerLoader.registerListeners(PACKAGE);

        injector.getInstance(GuiScreens.class).load("core", Core.class);

        var coreCommandLoader = injector.getInstance(CoreCommandLoader.class);
        coreCommandLoader.loadCommands(PACKAGE);

        clientManager = injector.getInstance(ClientManager.class);

        this.saveConfig();

        var leaderboardLoader = injector.getInstance(CoreLeaderboardLoader.class);
        leaderboardLoader.registerLeaderboards(PACKAGE);

        var coreTipLoader = injector.getInstance(CoreTipLoader.class);
        coreTipLoader.loadTips(PACKAGE);

        var ruleManager = injector.getInstance(RuleManager.class);
        ruleManager.load(this);

        var coreAchievementLoader = injector.getInstance(CoreAchievementLoader.class);
        coreAchievementLoader.loadAll(PACKAGE);

        // Register AchievementManager as reloadable so achievements re-read their config on /reload
        getReloadables().add(injector.getInstance(me.mykindos.betterpvp.core.client.achievements.repository.AchievementManager.class));

        updateEventExecutor.loadPlugin(this);
        updateEventExecutor.initialize();

        InvUI.getInstance().setPlugin(this);

        var uuidManager = injector.getInstance(UUIDManager.class);
        uuidManager.loadObjectsFromNamespace("core");

        try {
            scoreboardLibrary = ScoreboardLibrary.loadScoreboardLibrary(this);
        } catch (NoPacketAdapterAvailableException e) {
            // If no packet adapter was found, you can fallback to the no-op implementation:
            scoreboardLibrary = new NoopScoreboardLibrary();
            log.warn("No packet adapter found, falling back to no-op implementation").submit();
        }

        adapters.loadAdapters(notRegisteredByFeature(reflections.getTypesAnnotatedWith(PluginAdapter.class)));
        adapters.loadAdapters(notRegisteredByFeature(reflections.getTypesAnnotatedWith(PluginAdapters.class)));

        UtilServer.runTaskLater(this, () -> UtilServer.callEvent(new ServerStartEvent()), 1L);
    }

    private void registerItems() {
        StatTypes.registerAll(this.injector.getInstance(StatTypeRegistry.class));

        // Initialize purity reforge bias registry
        this.injector.getInstance(me.mykindos.betterpvp.core.item.purity.bias.PurityReforgeBiasRegistry.class);

        this.injector.getInstance(CoreBlockBootstrap.class).register();
        this.injector.getInstance(MetalRecipeBootstrap.class).register();
        this.injector.getInstance(CastingMoldBootstrap.class).register();
        this.injector.getInstance(ImbuementRecipeBootstrap.class).register();
    }

    private void setupServerAndSeason() {
        String serverName = getConfig().getOrSaveString("core.info.server", "unknown");
        int id = database.getServerId(serverName);
        Server server = new Server(id, serverName);

        final int currentSeason = getConfig().getOrSaveInt("core.info.season", 1);
        final String seasonName = getConfig().getOrSaveString("core.info.seasonName", "Season 1");
        final Season season = database.getOrCreateSeason(currentSeason, seasonName);
        final String realmName = getConfig().getOrSaveString("core.info.realm", serverName);
        int realmId = database.getRealmId(database.getServerId(realmName), currentSeason);
        setCurrentRealm(new Realm(realmId, server, season));
        me.mykindos.betterpvp.core.utilities.SnowflakeIdGenerator.ID_GENERATOR.updateIds();
    }

    @Override
    public void onDisable() {
        log.info("Shutting down...").submit();

        injector.getInstance(ServerDrain.class).closeForShutdown();

        if (featureRegistry != null) {
            featureRegistry.disable();
        }

        injector.getInstance(SoundManager.class).shutdown();
        log.info("Sound manager shut down").submit();

        injector.getInstance(SmartBlockDataManager.class).saveWorlds().join();
        log.info("Saved all cust0om blocks").submit();

        clientManager.processPropertyUpdates(false);
        log.info("Processed all pending stat updates and shut down client manager").submit();

        injector.getInstance(GlobalCombatStatsRepository.class).shutdown();
        log.info("Global combat stats repository shut down").submit();

        scoreboardLibrary.close();
        log.info("Scoreboard library closed").submit();

        injector.getInstance(ServerLabel.class).release();
        log.info("Server label released").submit();

        injector.getInstance(NetworkLayer.class).close();
        log.info("Network layer closed").submit();

        injector.getInstance(SiteStorage.class).close();
        log.info("Site storage closed").submit();

        injector.getInstance(ServerMetrics.class).close();

        injector.getInstance(AgonesLifecycle.class).shutdown();

        log.info("Closing logger factory...").submit();
        LoggerFactory.getInstance().close();
    }

}