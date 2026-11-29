package me.mykindos.betterpvp.clans;

import dagger.Binds;
import dagger.Module;
import dagger.Provides;
import dagger.multibindings.ClassKey;
import dagger.multibindings.IntoMap;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.auctionhouse.ClanAuctionsFeature;
import me.mykindos.betterpvp.clans.clans.explosion.ExplosionFeature;
import me.mykindos.betterpvp.clans.clans.map.MapConfig;
import me.mykindos.betterpvp.clans.clans.map.MapFeature;
import me.mykindos.betterpvp.clans.clans.map.MapIconsFeature;
import me.mykindos.betterpvp.clans.clans.pillage.PillageConfig;
import me.mykindos.betterpvp.clans.clans.protection.ProtectionConfig;
import me.mykindos.betterpvp.clans.clans.protection.ProtectionFeature;
import me.mykindos.betterpvp.clans.combat.ClansCombatFeature;
import me.mykindos.betterpvp.clans.display.ClanDisplayFeature;
import me.mykindos.betterpvp.clans.item.ClansItemsFeature;
import me.mykindos.betterpvp.clans.quest.ClanQuestsFeature;
import me.mykindos.betterpvp.clans.tips.ClanTipsFeature;
import me.mykindos.betterpvp.clans.world.aldenmark.AldenmarkFeature;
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
@Module
interface ClansModule {

    @Binds
    @IntoMap
    @ClassKey(AldenmarkFeature.class)
    Feature aldenmark(AldenmarkFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClanAuctionsFeature.class)
    Feature clanAuctions(ClanAuctionsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClanDisplayFeature.class)
    Feature clanDisplay(ClanDisplayFeature feature);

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
    @ClassKey(ClansCombatFeature.class)
    Feature combat(ClansCombatFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ClansItemsFeature.class)
    Feature items(ClansItemsFeature feature);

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
    @ClassKey(WhatsNewFeature.class)
    Feature whatsNew(WhatsNewFeature feature);

    @Binds
    @IntoMap
    @ClassKey(WorldRulesFeature.class)
    Feature worldRules(WorldRulesFeature feature);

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
    static TypedConfig<ProtectionConfig> protectionConfig(Clans plugin) {
        return TypedConfig.of(plugin, "config", ProtectionConfig::read);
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
