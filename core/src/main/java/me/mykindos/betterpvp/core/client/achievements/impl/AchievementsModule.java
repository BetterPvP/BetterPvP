package me.mykindos.betterpvp.core.client.achievements.impl;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.ElementsIntoSet;
import me.mykindos.betterpvp.core.client.achievements.impl.clans.CoreBreakerAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.clans.DemolisherAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.clans.DominatorAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.clans.UpkeeperAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.dungeons.BraewoodCavernsAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.dungeons.braewood_citadel.BraewoodCitadelAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.dungeons.duskmire.DuskmireAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.dungeons.oakmist.OakmistAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.events.bosses.deepcreature.DeepCreatureAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.events.bosses.dreadbeard.DreadbeardAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.events.bosses.skeletonking.SkeletonKingAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.events.bosses.zanzul.ZanzulAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.events.undeadchests.UndeadChestsAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.game.dom.capture.PointsCapturedAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.game.wins.ChampionsWinAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.general.damagedealt.DamageDealtAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.general.deaths.DeathAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.general.healingdealt.HealingDealtAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.general.playerkills.PlayerKillsAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.progression.fishing.FishCaughtAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.progression.mining.OreMinedAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.progression.woodcutting.LogChoppedAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.types.loaded.IConfigAchievementLoader;

import java.util.Set;

/**
 * Core's achievement loaders, which build achievements from {@code achievements.yml}. A new one in this package is
 * added here, and {@code AchievementsModuleTest} fails until it is.
 */
@Module
public interface AchievementsModule {

    @Provides
    @ElementsIntoSet
    @CoreAchievements
    static Set<IConfigAchievementLoader<?>> loaders(CoreBreakerAchievementLoader coreBreakerAchievementLoader,
                                                    DemolisherAchievementLoader demolisherAchievementLoader,
                                                    DominatorAchievementLoader dominatorAchievementLoader,
                                                    UpkeeperAchievementLoader upkeeperAchievementLoader,
                                                    BraewoodCitadelAchievementLoader braewoodCitadelAchievementLoader,
                                                    BraewoodCavernsAchievementLoader braewoodCavernsAchievementLoader,
                                                    DuskmireAchievementLoader duskmireAchievementLoader,
                                                    OakmistAchievementLoader oakmistAchievementLoader,
                                                    DeepCreatureAchievementLoader deepCreatureAchievementLoader,
                                                    DreadbeardAchievementLoader dreadbeardAchievementLoader,
                                                    SkeletonKingAchievementLoader skeletonKingAchievementLoader,
                                                    ZanzulAchievementLoader zanzulAchievementLoader,
                                                    UndeadChestsAchievementLoader undeadChestsAchievementLoader,
                                                    PointsCapturedAchievementLoader pointsCapturedAchievementLoader,
                                                    ChampionsWinAchievementLoader championsWinAchievementLoader,
                                                    DamageDealtAchievementLoader damageDealtAchievementLoader,
                                                    DeathAchievementLoader deathAchievementLoader,
                                                    HealingDealtAchievementLoader healingDealtAchievementLoader,
                                                    PlayerKillsAchievementLoader playerKillsAchievementLoader,
                                                    FishCaughtAchievementLoader fishCaughtAchievementLoader,
                                                    OreMinedAchievementLoader oreMinedAchievementLoader,
                                                    LogChoppedAchievementLoader logChoppedAchievementLoader) {
        return Set.of(coreBreakerAchievementLoader, demolisherAchievementLoader, dominatorAchievementLoader,
                upkeeperAchievementLoader, braewoodCitadelAchievementLoader, braewoodCavernsAchievementLoader,
                duskmireAchievementLoader, oakmistAchievementLoader, deepCreatureAchievementLoader,
                dreadbeardAchievementLoader, skeletonKingAchievementLoader, zanzulAchievementLoader,
                undeadChestsAchievementLoader, pointsCapturedAchievementLoader, championsWinAchievementLoader,
                damageDealtAchievementLoader, deathAchievementLoader, healingDealtAchievementLoader,
                playerKillsAchievementLoader, fishCaughtAchievementLoader, oreMinedAchievementLoader,
                logChoppedAchievementLoader);
    }

}
