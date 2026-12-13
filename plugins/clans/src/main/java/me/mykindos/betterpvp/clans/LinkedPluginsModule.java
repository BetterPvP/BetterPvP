package me.mykindos.betterpvp.clans;

import dagger.Module;
import dagger.Provides;
import me.mykindos.betterpvp.champions.ChampionsServices;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.progression.ProgressionServices;
import me.mykindos.betterpvp.progression.profession.fishing.FishingHandler;
import me.mykindos.betterpvp.progression.profession.mining.MiningHandler;
import me.mykindos.betterpvp.progression.profession.skill.ProfessionNodeManager;
import me.mykindos.betterpvp.progression.profession.skill.woodcutting.forestflourisher.ForestFlourisher;
import me.mykindos.betterpvp.progression.profession.woodcutting.WoodcuttingHandler;
import me.mykindos.betterpvp.progression.profile.ProfessionProfileManager;
import me.mykindos.betterpvp.shops.ShopsServices;
import me.mykindos.betterpvp.shops.auctionhouse.AuctionManager;

import java.util.Optional;

/**
 * The services Clans uses from Shops, Champions and Progression, which may not be installed. Only the features that
 * {@code @PluginAdapter} gates on that plugin ask for them, so {@code orElseThrow} never fires.
 */
@Module
interface LinkedPluginsModule {

    @Provides
    static AuctionManager auctionManager(Optional<ShopsServices> shops) {
        return shops.orElseThrow().auctionManager();
    }

    @Provides
    static RoleManager roleManager(Optional<ChampionsServices> champions) {
        return champions.orElseThrow().roleManager();
    }

    @Provides
    static ProfessionProfileManager professionProfileManager(Optional<ProgressionServices> progression) {
        return progression.orElseThrow().professionProfileManager();
    }

    @Provides
    static ProfessionNodeManager professionNodeManager(Optional<ProgressionServices> progression) {
        return progression.orElseThrow().professionNodeManager();
    }

    @Provides
    static FishingHandler fishingHandler(Optional<ProgressionServices> progression) {
        return progression.orElseThrow().fishingHandler();
    }

    @Provides
    static MiningHandler miningHandler(Optional<ProgressionServices> progression) {
        return progression.orElseThrow().miningHandler();
    }

    @Provides
    static WoodcuttingHandler woodcuttingHandler(Optional<ProgressionServices> progression) {
        return progression.orElseThrow().woodcuttingHandler();
    }

    @Provides
    static ForestFlourisher forestFlourisher(Optional<ProgressionServices> progression) {
        return progression.orElseThrow().forestFlourisher();
    }

}
