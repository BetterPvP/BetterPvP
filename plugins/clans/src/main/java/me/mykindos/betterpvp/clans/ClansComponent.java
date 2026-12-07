package me.mykindos.betterpvp.clans;

import dagger.BindsInstance;
import dagger.Component;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.ChampionsServices;
import me.mykindos.betterpvp.clans.clans.ClanClaimRules;
import me.mykindos.betterpvp.clans.clans.ClanDescriptions;
import me.mykindos.betterpvp.clans.clans.ClanDominance;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.alert.ClanAlerts;
import me.mykindos.betterpvp.clans.clans.commands.ClanCommandsModule;
import me.mykindos.betterpvp.clans.clans.core.storage.ClanInventories;
import me.mykindos.betterpvp.clans.clans.core.storage.ClanLocks;
import me.mykindos.betterpvp.clans.clans.core.vault.restriction.ClanVaultRestrictions;
import me.mykindos.betterpvp.clans.clans.listeners.ClanEnergyDrain;
import me.mykindos.betterpvp.clans.clans.map.MapHandler;
import me.mykindos.betterpvp.clans.clans.pillage.PillageHandler;
import me.mykindos.betterpvp.clans.clans.repository.ClanEventStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanHistoryStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanInsuranceStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanMemberStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanPillageStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanRelationStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanRepository;
import me.mykindos.betterpvp.clans.clans.repository.ClanTerritoryStore;
import me.mykindos.betterpvp.clans.clans.writer.ClanBank;
import me.mykindos.betterpvp.clans.clans.writer.ClanChangeFeed;
import me.mykindos.betterpvp.clans.clans.writer.ClanWriter;
import me.mykindos.betterpvp.clans.clans.writer.ClanWritingModule;
import me.mykindos.betterpvp.clans.world.camp.CampPermissions;
import me.mykindos.betterpvp.clans.world.camp.CampStore;
import me.mykindos.betterpvp.clans.world.resource.ResourceNodeSpeed;
import me.mykindos.betterpvp.clans.world.ship.ShipInteractions;
import me.mykindos.betterpvp.clans.world.ship.ShipService;
import me.mykindos.betterpvp.core.framework.feature.CoreServices;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.progression.ProgressionServices;
import me.mykindos.betterpvp.shops.ShopsServices;

import java.util.Map;
import java.util.Optional;

/**
 * Everything the Clans plugin builds with Dagger.
 */
@Singleton
@Component(dependencies = CoreServices.class,
        modules = {ClansModule.class, ClanWritingModule.class, ClanCommandsModule.class, LinkedPluginsModule.class})
public interface ClansComponent {

    Map<Class<?>, Provider<Feature>> features();

    CampPermissions campPermissions();

    CampStore campStore();

    ClanAlerts clanAlerts();

    ClanBank clanBank();

    ClanChangeFeed clanChangeFeed();

    ClanEnergyDrain clanEnergyDrain();

    ClanInventories clanInventories();

    ClanLocks clanLocks();

    ClanManager clanManager();

    ClanClaimRules clanClaimRules();

    ClanDescriptions clanDescriptions();

    ClanDominance clanDominance();

    ClanRepository clanRepository();

    ClanMemberStore clanMemberStore();

    ClanRelationStore clanRelationStore();

    ClanTerritoryStore clanTerritoryStore();

    ClanInsuranceStore clanInsuranceStore();

    ClanPillageStore clanPillageStore();

    ClanHistoryStore clanHistoryStore();

    ClanEventStore clanEventStore();

    ClanVaultRestrictions clanVaultRestrictions();

    ClanWriter clanWriter();

    MapHandler mapHandler();

    PillageHandler pillageHandler();

    ResourceNodeSpeed resourceNodeSpeed();

    ShipInteractions shipInteractions();

    ShipService shipService();

    @Component.Factory
    interface Factory {
        // Shops, Champions and Progression are optional, so each is passed in only when it is installed
        ClansComponent create(@BindsInstance Clans plugin, CoreServices core,
                              @BindsInstance Optional<ShopsServices> shops,
                              @BindsInstance Optional<ChampionsServices> champions,
                              @BindsInstance Optional<ProgressionServices> progression);
    }

}
