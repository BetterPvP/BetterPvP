package me.mykindos.betterpvp.clans;

import lombok.CustomLog;
import lombok.Getter;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.ChampionsServices;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.core.EnergyItem;
import me.mykindos.betterpvp.clans.clans.loot.ClanEnergyLoot;
import me.mykindos.betterpvp.clans.clans.writer.ClanWritingModule;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.command.loader.CommandLoader;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
import me.mykindos.betterpvp.core.framework.CurrentMode;
import me.mykindos.betterpvp.core.framework.ModuleLoadedEvent;
import me.mykindos.betterpvp.core.framework.feature.CoreServices;
import me.mykindos.betterpvp.core.framework.feature.FeatureRegistry;
import me.mykindos.betterpvp.core.locale.TranslationService;
import me.mykindos.betterpvp.core.loot.serialization.LootEntryRegistry;
import me.mykindos.betterpvp.core.utilities.UtilWorld;
import me.mykindos.betterpvp.core.world.model.BPvPWorld;
import me.mykindos.betterpvp.progression.Progression;
import me.mykindos.betterpvp.progression.ProgressionServices;
import me.mykindos.betterpvp.shops.Shops;
import me.mykindos.betterpvp.shops.ShopsServices;
import org.bukkit.Bukkit;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Optional;
import java.util.concurrent.TimeUnit;

@CustomLog
public class Clans extends BPvPPlugin {

    private Core core;

    private ClanManager clanManager;

    @Getter
    private ClansComponent component;

    private FeatureRegistry featureRegistry;

    @Getter
    private CommandLoader commandLoader;

    @Override
    public void onLoad() {
        LootEntryRegistry.register("given_clan_energy", (obj, strategy) -> {
            EnergyItem energyType = EnergyItem.valueOf(obj.get("energyType").getAsString());
            int minAmount = obj.get("minAmount").getAsInt();
            int maxAmount = obj.get("maxAmount").getAsInt();
            boolean autoDeposit = obj.has("autoDeposit") && obj.get("autoDeposit").getAsBoolean();
            return ClanEnergyLoot.given(() -> component.clanManager(), energyType, strategy, minAmount, maxAmount, autoDeposit);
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

        core = (Core) Bukkit.getPluginManager().getPlugin("Core");
        if (core != null) {
            TranslationService.registerBundle(this, "translations.clans");

            core.setCurrentMode(CurrentMode.CLANS);

            setupVoidWorld();

            // Before anything is built, since ClanManager reads its tables as it is constructed
            core.getServices().database().getConnection().runDatabaseMigrations(getClass().getClassLoader(), "classpath:clans-migrations/postgres/", "clans");

            final CoreServices services = core.getServices();
            component = DaggerClansComponent.factory().create(this, services, shops(), champions(), progression());
            if (ClanWritingModule.networked(services.roleGate().getRole())) {
                // Built before the clans load, so they follow clan changes and clan balances from the first moment
                component.clanWriter();
                component.clanBank();
            }

            Bukkit.getPluginManager().callEvent(new ModuleLoadedEvent("Clans"));

            commandLoader = new CommandLoader(this, services.commandManager(), services.clientManager());
            featureRegistry = new FeatureRegistry(this, commandLoader, services);
            featureRegistry.enable(component.features());

            clanManager = component.clanManager();
            // Counted from before the read, so a change made while the clans load shows as missed
            component.clanChangeFeed().startFrom(clanManager.getRepository().getChangeSequence());
            clanManager.loadFromList(clanManager.getRepository().getAll());
            // A pillage keeps running across a restart of this server
            component.clanChangeFeed().adoptPillages(component.clanPillageStore().getActivePillages());
            component.clanBank().sync(clanManager.getObjects().values());

            services.updateEventExecutor().loadPlugin(this);
            services.uuidManager().loadObjectsFromNamespace("clans");
            // Writes the defaults the features and commands added
            saveConfig();
        }
    }

    // Each optional plugin is looked up by name first, so its classes are only loaded when it is installed
    private static Optional<ShopsServices> shops() {
        return Bukkit.getPluginManager().isPluginEnabled("Shops")
                ? Optional.ofNullable(JavaPlugin.getPlugin(Shops.class).getComponent()) : Optional.empty();
    }

    private static Optional<ChampionsServices> champions() {
        return Bukkit.getPluginManager().isPluginEnabled("Champions")
                ? Optional.ofNullable(JavaPlugin.getPlugin(Champions.class).getComponent()) : Optional.empty();
    }

    private static Optional<ProgressionServices> progression() {
        return Bukkit.getPluginManager().isPluginEnabled("Progression")
                ? Optional.ofNullable(JavaPlugin.getPlugin(Progression.class).getComponent()) : Optional.empty();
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

    @Override
    public void onDisable() {
        if (featureRegistry != null) {
            featureRegistry.disable();
        }
        if (component != null) {
            // Un-paste every ship before the worlds save. The hulls are drawn fresh each boot from their structures, so
            // letting them reach disk would bake a copy into the map that no longer tracks the structure it came from.
            if (component != null) {
                component.clanWriter().flushProperties(false);
                component.shipService().restoreAll();
            }

            // Unload world content so each archetype's onDeactivate fires on a graceful shutdown. In-flight respawn
            // points are already persisted synchronously as they are mined, so no final flush is needed here.
            core.getServices().worldContentService().release(this);

            // Waited on, since the server stops right after and a camp's last changes would be lost with an async write.
            try {
                component.campStore().flush().get(10, TimeUnit.SECONDS);
            } catch (Exception exception) {
                log.error("Could not write camp records on shutdown", exception).submit();
            }

            // Persist the minimap cache synchronously so a restart keeps the generated map instead of re-caching it.
            if (component != null) {
                component.mapHandler().saveMapDataNow();
            }
        }
    }
}
