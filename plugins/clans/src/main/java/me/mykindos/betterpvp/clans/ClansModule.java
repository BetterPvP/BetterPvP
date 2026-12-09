package me.mykindos.betterpvp.clans;

import dagger.Binds;
import dagger.Module;
import dagger.Provides;
import dagger.multibindings.ClassKey;
import dagger.multibindings.IntoMap;
import dagger.multibindings.IntoSet;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.auctionhouse.ClanAuctionsFeature;
import me.mykindos.betterpvp.clans.clans.ClanRulesConfig;
import me.mykindos.betterpvp.clans.clans.commands.ClanCommandsFeature;
import me.mykindos.betterpvp.clans.clans.commands.ClanNameConfig;
import me.mykindos.betterpvp.clans.clans.core.mailbox.ClanMailboxFeature;
import me.mykindos.betterpvp.clans.clans.explosion.ExplosionFeature;
import me.mykindos.betterpvp.clans.clans.fatigue.BattleFatigueConfig;
import me.mykindos.betterpvp.clans.clans.fatigue.BattleFatigueFeature;
import me.mykindos.betterpvp.clans.clans.fatigue.factor.DeathFrequencyFactor;
import me.mykindos.betterpvp.clans.clans.fatigue.factor.DeathLocalityFactor;
import me.mykindos.betterpvp.clans.clans.fatigue.factor.DistanceFromSafetyFactor;
import me.mykindos.betterpvp.clans.clans.fatigue.factor.FatigueFactor;
import me.mykindos.betterpvp.clans.clans.fatigue.factor.PlayerDeathFactor;
import me.mykindos.betterpvp.clans.clans.fatigue.factor.RepeatKillerFactor;
import me.mykindos.betterpvp.clans.clans.fatigue.punishment.FatiguePunishment;
import me.mykindos.betterpvp.clans.clans.fatigue.punishment.SlownessPunishment;
import me.mykindos.betterpvp.clans.clans.insurance.ClanInsuranceFeature;
import me.mykindos.betterpvp.clans.clans.insurance.InsuranceConfig;
import me.mykindos.betterpvp.clans.clans.leaderboard.ClanLeaderboardFeature;
import me.mykindos.betterpvp.clans.clans.listeners.ClaimRulesConfig;
import me.mykindos.betterpvp.clans.clans.listeners.ClaimsFeature;
import me.mykindos.betterpvp.clans.clans.listeners.ClanBankFeature;
import me.mykindos.betterpvp.clans.clans.listeners.ClanCoreCrystalFeature;
import me.mykindos.betterpvp.clans.clans.listeners.ClanEnergyConfig;
import me.mykindos.betterpvp.clans.clans.listeners.ClanEnergyFeature;
import me.mykindos.betterpvp.clans.clans.listeners.ClanEventConfig;
import me.mykindos.betterpvp.clans.clans.listeners.ClanFarmingConfig;
import me.mykindos.betterpvp.clans.clans.listeners.ClanFarmingFeature;
import me.mykindos.betterpvp.clans.clans.listeners.ClanLifecycleFeature;
import me.mykindos.betterpvp.clans.clans.listeners.ClansChampionsFeature;
import me.mykindos.betterpvp.clans.clans.listeners.CoreCrystalConfig;
import me.mykindos.betterpvp.clans.clans.listeners.VoidWorldFeature;
import me.mykindos.betterpvp.clans.clans.map.MapConfig;
import me.mykindos.betterpvp.clans.clans.map.MapFeature;
import me.mykindos.betterpvp.clans.clans.map.MapIconsFeature;
import me.mykindos.betterpvp.clans.clans.pillage.PillageConfig;
import me.mykindos.betterpvp.clans.clans.pillage.PillageFeature;
import me.mykindos.betterpvp.clans.clans.protection.ClansProtectionConfig;
import me.mykindos.betterpvp.clans.clans.protection.ProtectionFeature;
import me.mykindos.betterpvp.clans.clans.transport.ClanTransportFeature;
import me.mykindos.betterpvp.clans.clans.writer.ClanWritingFeature;
import me.mykindos.betterpvp.clans.clans.zone.ClanZoneContentFeature;
import me.mykindos.betterpvp.clans.clans.zone.ClanZonesFeature;
import me.mykindos.betterpvp.clans.combat.ClansCombatFeature;
import me.mykindos.betterpvp.clans.commands.commands.ClansAdminFeature;
import me.mykindos.betterpvp.clans.display.ClanDisplayFeature;
import me.mykindos.betterpvp.clans.item.ClansItemsFeature;
import me.mykindos.betterpvp.clans.listener.ClansCannonFeature;
import me.mykindos.betterpvp.clans.progression.ProgressionFeature;
import me.mykindos.betterpvp.clans.quest.ClanQuestsFeature;
import me.mykindos.betterpvp.clans.scene.ClansSceneFeature;
import me.mykindos.betterpvp.clans.scene.ClansTextDisplayFeature;
import me.mykindos.betterpvp.clans.settings.ClansSettingsFeature;
import me.mykindos.betterpvp.clans.tips.ClanTipsFeature;
import me.mykindos.betterpvp.clans.tips.ClanTipsModule;
import me.mykindos.betterpvp.clans.world.TreeRespawnConfig;
import me.mykindos.betterpvp.clans.world.TreeRespawnFeature;
import me.mykindos.betterpvp.clans.world.aldenmark.AldenmarkFeature;
import me.mykindos.betterpvp.clans.world.camp.CampContentFeature;
import me.mykindos.betterpvp.clans.world.camp.CampServerConfig;
import me.mykindos.betterpvp.clans.world.camp.CampServerLimitFeature;
import me.mykindos.betterpvp.clans.world.camp.CampsFeature;
import me.mykindos.betterpvp.clans.world.camp.hall.CampHallFeature;
import me.mykindos.betterpvp.clans.world.camp.settler.CampSettlersFeature;
import me.mykindos.betterpvp.clans.world.camp.settler.FoodSource;
import me.mykindos.betterpvp.clans.world.camp.settler.MoraleBoost;
import me.mykindos.betterpvp.clans.world.camp.settler.prosperity.DatabaseProsperityStore;
import me.mykindos.betterpvp.clans.world.camp.settler.prosperity.ProsperityStore;
import me.mykindos.betterpvp.clans.world.camp.upgrade.CampUpgradesFeature;
import me.mykindos.betterpvp.clans.world.camp.upgrade.CasualtyStore;
import me.mykindos.betterpvp.clans.world.camp.upgrade.DatabaseCasualtyStore;
import me.mykindos.betterpvp.clans.world.camp.upgrade.FeastTable;
import me.mykindos.betterpvp.clans.world.camp.upgrade.GreatBell;
import me.mykindos.betterpvp.clans.world.generic.DayNightConfig;
import me.mykindos.betterpvp.clans.world.generic.WorldRulesFeature;
import me.mykindos.betterpvp.clans.world.mine.TrainingMineConfig;
import me.mykindos.betterpvp.clans.world.mine.TrainingMineFeature;
import me.mykindos.betterpvp.clans.world.props.PropsFeature;
import me.mykindos.betterpvp.clans.world.residents.ResidentsFeature;
import me.mykindos.betterpvp.clans.world.resource.PersonalOreViewFeature;
import me.mykindos.betterpvp.clans.world.resource.ResourceNodeContentFeature;
import me.mykindos.betterpvp.clans.world.resource.ResourceNodesFeature;
import me.mykindos.betterpvp.clans.world.sailing.SailingFeature;
import me.mykindos.betterpvp.clans.world.sailing.VoyageConfig;
import me.mykindos.betterpvp.clans.world.ship.ShipHelmsFeature;
import me.mykindos.betterpvp.clans.world.ship.ShipsFeature;
import me.mykindos.betterpvp.clans.world.spawn.SpawnFeature;
import me.mykindos.betterpvp.clans.world.terrain.TerrainFeature;
import me.mykindos.betterpvp.clans.world.terrain.TerrainZonesFeature;
import me.mykindos.betterpvp.clans.world.whatsnew.WhatsNewFeature;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.feature.Feature;

/**
 * The features of the Clans plugin and their settings. Each feature is built only on servers it runs on.
 */
@Module(includes = ClanTipsModule.class)
interface ClansModule {

    @Binds
    @IntoMap
    @ClassKey(AldenmarkFeature.class)
    Feature aldenmark(AldenmarkFeature feature);

    @Binds
    @IntoMap
    @ClassKey(BattleFatigueFeature.class)
    Feature battleFatigue(BattleFatigueFeature feature);

    @Binds
    @IntoMap
    @ClassKey(CampContentFeature.class)
    Feature campContent(CampContentFeature feature);

    @Binds
    @IntoMap
    @ClassKey(CampHallFeature.class)
    Feature campHall(CampHallFeature feature);

    @Binds
    @IntoMap
    @ClassKey(CampServerLimitFeature.class)
    Feature campServerLimit(CampServerLimitFeature feature);

    @Binds
    @IntoMap
    @ClassKey(CampSettlersFeature.class)
    Feature campSettlers(CampSettlersFeature feature);

    @Binds
    @IntoMap
    @ClassKey(CampUpgradesFeature.class)
    Feature campUpgrades(CampUpgradesFeature feature);

    @Binds
    @IntoMap
    @ClassKey(CampsFeature.class)
    Feature camps(CampsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ChampionsRewardFeature.class)
    Feature championsReward(ChampionsRewardFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClaimsFeature.class)
    Feature claims(ClaimsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClanAuctionsFeature.class)
    Feature clanAuctions(ClanAuctionsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClanBankFeature.class)
    Feature clanBank(ClanBankFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClanCommandsFeature.class)
    Feature clanCommands(ClanCommandsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClanCoreCrystalFeature.class)
    Feature clanCoreCrystal(ClanCoreCrystalFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClanDisplayFeature.class)
    Feature clanDisplay(ClanDisplayFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClanEnergyFeature.class)
    Feature clanEnergy(ClanEnergyFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClanFarmingFeature.class)
    Feature clanFarming(ClanFarmingFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClanInsuranceFeature.class)
    Feature clanInsurance(ClanInsuranceFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClanLeaderboardFeature.class)
    Feature clanLeaderboard(ClanLeaderboardFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClanLifecycleFeature.class)
    Feature clanLifecycle(ClanLifecycleFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClanMailboxFeature.class)
    Feature clanMailbox(ClanMailboxFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClanQuestsFeature.class)
    Feature clanQuests(ClanQuestsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClanTipsFeature.class)
    Feature clanTips(ClanTipsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClanTransportFeature.class)
    Feature clanTransport(ClanTransportFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClanWritingFeature.class)
    Feature clanWriting(ClanWritingFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClanZoneContentFeature.class)
    Feature clanZoneContent(ClanZoneContentFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClanZonesFeature.class)
    Feature clanZones(ClanZonesFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClansAdminFeature.class)
    Feature clansAdmin(ClansAdminFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClansCannonFeature.class)
    Feature clansCannon(ClansCannonFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClansChampionsFeature.class)
    Feature clansChampions(ClansChampionsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClansCombatFeature.class)
    Feature combat(ClansCombatFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClansItemsFeature.class)
    Feature items(ClansItemsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClansSceneFeature.class)
    Feature clansScene(ClansSceneFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClansSettingsFeature.class)
    Feature clansSettings(ClansSettingsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClansTextDisplayFeature.class)
    Feature clansTextDisplay(ClansTextDisplayFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ExplosionFeature.class)
    Feature explosion(ExplosionFeature feature);

    @Binds
    @IntoMap
    @ClassKey(MapFeature.class)
    Feature map(MapFeature feature);

    @Binds
    @IntoMap
    @ClassKey(MapIconsFeature.class)
    Feature mapIcons(MapIconsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(PersonalOreViewFeature.class)
    Feature personalOreView(PersonalOreViewFeature feature);

    @Binds
    @IntoMap
    @ClassKey(PillageFeature.class)
    Feature pillage(PillageFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ProgressionFeature.class)
    Feature progression(ProgressionFeature feature);

    @Binds
    @IntoMap
    @ClassKey(PropsFeature.class)
    Feature props(PropsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ProtectionFeature.class)
    Feature protection(ProtectionFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ResidentsFeature.class)
    Feature residents(ResidentsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ResourceNodeContentFeature.class)
    Feature resourceNodeContent(ResourceNodeContentFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ResourceNodesFeature.class)
    Feature resourceNodes(ResourceNodesFeature feature);

    @Binds
    @IntoMap
    @ClassKey(SailingFeature.class)
    Feature sailing(SailingFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ShipHelmsFeature.class)
    Feature shipHelms(ShipHelmsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ShipsFeature.class)
    Feature ships(ShipsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(SpawnFeature.class)
    Feature spawn(SpawnFeature feature);

    @Binds
    @IntoMap
    @ClassKey(TerrainFeature.class)
    Feature terrain(TerrainFeature feature);

    @Binds
    @IntoMap
    @ClassKey(TerrainZonesFeature.class)
    Feature terrainZones(TerrainZonesFeature feature);

    @Binds
    @IntoMap
    @ClassKey(TrainingMineFeature.class)
    Feature trainingMine(TrainingMineFeature feature);

    @Binds
    @IntoMap
    @ClassKey(TreeRespawnFeature.class)
    Feature treeRespawn(TreeRespawnFeature feature);

    @Binds
    @IntoMap
    @ClassKey(VoidWorldFeature.class)
    Feature voidWorld(VoidWorldFeature feature);

    @Binds
    @IntoMap
    @ClassKey(WhatsNewFeature.class)
    Feature whatsNew(WhatsNewFeature feature);

    @Binds
    @IntoMap
    @ClassKey(WorldRulesFeature.class)
    Feature worldRules(WorldRulesFeature feature);

    // What feeds a camp's settlers, and what else lifts them
    // Battle fatigue factors, in the order they always combined
    @Binds
    @IntoSet
    FatigueFactor repeatKiller(RepeatKillerFactor factor);

    @Binds
    @IntoSet
    FatigueFactor deathLocality(DeathLocalityFactor factor);

    @Binds
    @IntoSet
    FatigueFactor deathFrequency(DeathFrequencyFactor factor);

    @Binds
    @IntoSet
    FatigueFactor distanceFromSafety(DistanceFromSafetyFactor factor);

    @Binds
    @IntoSet
    FatigueFactor playerDeath(PlayerDeathFactor factor);

    @Binds
    @IntoSet
    FatiguePunishment slowness(SlownessPunishment punishment);

    @Binds
    @IntoSet
    FoodSource feastTable(FeastTable feastTable);

    @Binds
    @IntoSet
    MoraleBoost greatBell(GreatBell greatBell);

    @Binds
    ProsperityStore prosperityStore(DatabaseProsperityStore store);

    @Binds
    CasualtyStore casualtyStore(DatabaseCasualtyStore store);

    @Provides
    @Singleton
    static TypedConfig<ClaimRulesConfig> claimRulesConfig(Clans plugin) {
        return TypedConfig.of(plugin, "config", ClaimRulesConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<ClanEnergyConfig> clanEnergyConfig(Clans plugin) {
        return TypedConfig.of(plugin, "config", ClanEnergyConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<ClanEventConfig> clanEventConfig(Clans plugin) {
        return TypedConfig.of(plugin, "config", ClanEventConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<ClanFarmingConfig> clanFarmingConfig(Clans plugin) {
        return TypedConfig.of(plugin, "config", ClanFarmingConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<CoreCrystalConfig> coreCrystalConfig(Clans plugin) {
        return TypedConfig.of(plugin, "config", CoreCrystalConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<BattleFatigueConfig> battleFatigueConfig(Clans plugin) {
        return TypedConfig.of(plugin, "config", BattleFatigueConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<InsuranceConfig> insuranceConfig(Clans plugin) {
        return TypedConfig.of(plugin, "config", InsuranceConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<ClanNameConfig> clanNameConfig(Clans plugin) {
        return TypedConfig.of(plugin, "config", ClanNameConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<TreeRespawnConfig> treeRespawnConfig(Clans plugin) {
        return TypedConfig.of(plugin, "config", TreeRespawnConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<ClanRulesConfig> clanRulesConfig(Clans plugin) {
        return TypedConfig.of(plugin, "config", ClanRulesConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<CampServerConfig> campServerConfig(Clans plugin) {
        return TypedConfig.of(plugin, "config", CampServerConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<DayNightConfig> dayNightConfig(Clans plugin) {
        return TypedConfig.of(plugin, "config", DayNightConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<MapConfig> mapConfig(Clans plugin) {
        return TypedConfig.of(plugin, "config", MapConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<PillageConfig> pillageConfig(Clans plugin) {
        return TypedConfig.of(plugin, "config", PillageConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<ClansProtectionConfig> protectionConfig(Clans plugin) {
        return TypedConfig.of(plugin, "config", ClansProtectionConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<TrainingMineConfig> trainingMineConfig(Clans plugin) {
        return TypedConfig.of(plugin, "config", TrainingMineConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<VoyageConfig> voyageConfig(Clans plugin) {
        return TypedConfig.of(plugin, "config", VoyageConfig::read);
    }

}
