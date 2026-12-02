package me.mykindos.betterpvp.core;

import lombok.CustomLog;
import lombok.Getter;
import lombok.Setter;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.framework.feature.FeatureRegistry;
import me.mykindos.betterpvp.core.framework.CurrentMode;
import me.mykindos.betterpvp.core.framework.events.ServerStartEvent;
import me.mykindos.betterpvp.core.framework.updater.UpdateEventExecutor;
import me.mykindos.betterpvp.core.framework.feature.CoreComponent;
import me.mykindos.betterpvp.core.framework.feature.CoreServices;
import me.mykindos.betterpvp.core.framework.feature.DaggerCoreComponent;
import me.mykindos.betterpvp.core.inventory.InvUI;
import me.mykindos.betterpvp.core.item.component.impl.stat.StatTypes;
import me.mykindos.betterpvp.core.locale.TranslationService;
import me.mykindos.betterpvp.core.logging.LoggerFactory;
import me.mykindos.betterpvp.core.logging.appenders.DatabaseAppender;
import me.mykindos.betterpvp.core.logging.appenders.LegacyAppender;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.model.OrientedVector;
import net.megavex.scoreboardlibrary.api.ScoreboardLibrary;
import net.megavex.scoreboardlibrary.api.exception.NoPacketAdapterAvailableException;
import net.megavex.scoreboardlibrary.api.noop.NoopScoreboardLibrary;
import org.bukkit.configuration.serialization.ConfigurationSerialization;

import java.time.LocalDate;

@CustomLog
public class Core extends BPvPPlugin {

    public static final String PACKAGE = Core.class.getPackageName();

    private Database database;

    private CoreComponent services;

    private ClientManager clientManager;

    private FeatureRegistry featureRegistry;

    @Getter
    private ScoreboardLibrary scoreboardLibrary;

    @Getter
    @Setter
    private CurrentMode currentMode;

    @Getter
    @Setter
    private static Realm currentRealm = new Realm(-1,new Server(-1, "Uninitialized"), new Season(-1, "Uninitialized", LocalDate.now()));

    /**
     * The core services a plugin may use. Core's own provisions stay with Core.
     */
    public CoreServices getServices() {
        return services;
    }

    @Override
    public void onEnable() {
        saveDefaultConfig();
        ConfigurationSerialization.registerClass(OrientedVector.class);
        TranslationService.registerGlobalTranslator();
        TranslationService.registerBundle(this, "translations.core");

        // Add this appender first to ensure we still capture all logs before database is initialized
        LoggerFactory.getInstance().addAppender(new LegacyAppender());

        services = DaggerCoreComponent.factory().create(this);

        this.database = services.database();
        database.getConnection().runDatabaseMigrations(getClass().getClassLoader(), "classpath:core-migrations/postgres/", "global");

        setupServerAndSeason();
        services.serverLabel().claim();
        services.localSiteRecordImport().run();

        featureRegistry = new FeatureRegistry(this, services.coreCommandLoader(), services);
        featureRegistry.enable(services.features());

        this.registerItems();

        LoggerFactory.getInstance().addAppender(new DatabaseAppender(database, this));

        services.guiScreens().load("core", Core.class);

        clientManager = services.clientManager();

        this.saveConfig();

        var ruleManager = services.ruleManager();
        ruleManager.load(this);

        final UpdateEventExecutor updateEventExecutor = services.updateEventExecutor();
        updateEventExecutor.loadPlugin(this);
        updateEventExecutor.initialize();

        InvUI.getInstance().setPlugin(this);

        var uuidManager = services.uuidManager();
        uuidManager.loadObjectsFromNamespace("core");

        try {
            scoreboardLibrary = ScoreboardLibrary.loadScoreboardLibrary(this);
        } catch (NoPacketAdapterAvailableException e) {
            // If no packet adapter was found, you can fallback to the no-op implementation:
            scoreboardLibrary = new NoopScoreboardLibrary();
            log.warn("No packet adapter found, falling back to no-op implementation").submit();
        }

        UtilServer.runTaskLater(this, () -> UtilServer.callEvent(new ServerStartEvent()), 1L);
    }

    private void registerItems() {
        StatTypes.registerAll(services.statTypeRegistry());

        // Built here so its loaders run at startup
        services.purityReforgeBiasRegistry();

        services.imbuementRecipeBootstrap().register();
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

        services.serverDrain().closeForShutdown();

        if (featureRegistry != null) {
            featureRegistry.disable();
        }

        services.smartBlockDataManager().saveWorlds().join();
        log.info("Saved all cust0om blocks").submit();

        clientManager.processPropertyUpdates(false);
        log.info("Processed all pending stat updates and shut down client manager").submit();

        services.globalCombatStatsRepository().shutdown();
        log.info("Global combat stats repository shut down").submit();

        scoreboardLibrary.close();
        log.info("Scoreboard library closed").submit();

        services.serverLabel().release();
        log.info("Server label released").submit();

        services.networkLayer().close();
        log.info("Network layer closed").submit();

        services.siteStorage().close();
        log.info("Site storage closed").submit();

        services.serverMetrics().close();

        services.agonesLifecycle().shutdown();

        log.info("Closing logger factory...").submit();
        LoggerFactory.getInstance().close();
    }

}