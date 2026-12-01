package me.mykindos.betterpvp.core.client.achievements.impl;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.ElementsIntoSet;
import me.mykindos.betterpvp.core.client.achievements.IAchievement;
import me.mykindos.betterpvp.core.client.achievements.category.IAchievementCategory;
import me.mykindos.betterpvp.core.client.achievements.category.types.ClansCategory;
import me.mykindos.betterpvp.core.client.achievements.category.types.CombatCategory;
import me.mykindos.betterpvp.core.client.achievements.category.types.DungeonsCategory;
import me.mykindos.betterpvp.core.client.achievements.category.types.EventCategory;
import me.mykindos.betterpvp.core.client.achievements.category.types.GameCategory;
import me.mykindos.betterpvp.core.client.achievements.category.types.ProgressionCategory;
import me.mykindos.betterpvp.core.client.achievements.impl.champions.AgilityAchievement;
import me.mykindos.betterpvp.core.client.achievements.impl.champions.CastFireball;
import me.mykindos.betterpvp.core.client.achievements.impl.champions.CloneAchievement;
import me.mykindos.betterpvp.core.client.achievements.impl.champions.FleshHookAchievement;
import me.mykindos.betterpvp.core.client.achievements.impl.champions.JackOfAllTradesAchievement;
import me.mykindos.betterpvp.core.client.achievements.impl.champions.LeapAchievement;
import me.mykindos.betterpvp.core.client.achievements.impl.champions.MagneticAxeAchievement;
import me.mykindos.betterpvp.core.client.achievements.impl.clans.CannoneerAchievement;
import me.mykindos.betterpvp.core.client.achievements.impl.clans.CoreBreakerAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.clans.CoreBreakerCategory;
import me.mykindos.betterpvp.core.client.achievements.impl.clans.DemolisherAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.clans.DemolisherCategory;
import me.mykindos.betterpvp.core.client.achievements.impl.clans.DestroyCoreAchievement;
import me.mykindos.betterpvp.core.client.achievements.impl.clans.DominatorAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.clans.PillageAchievement;
import me.mykindos.betterpvp.core.client.achievements.impl.clans.PillagedAchievement;
import me.mykindos.betterpvp.core.client.achievements.impl.clans.SetCoreAchievement;
import me.mykindos.betterpvp.core.client.achievements.impl.clans.TeleportHomeAchievement;
import me.mykindos.betterpvp.core.client.achievements.impl.clans.UnclaimOtherAchievement;
import me.mykindos.betterpvp.core.client.achievements.impl.clans.UpkeeperAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.clans.UpkeeperCategory;
import me.mykindos.betterpvp.core.client.achievements.impl.dungeons.BraewoodCavernsAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.dungeons.BraewoodCavernsCategory;
import me.mykindos.betterpvp.core.client.achievements.impl.dungeons.braewood_citadel.BraewoodCitadelAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.dungeons.braewood_citadel.BraewoodCitadelCategory;
import me.mykindos.betterpvp.core.client.achievements.impl.dungeons.duskmire.DuskmireAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.dungeons.duskmire.DuskmirePinnacleCategory;
import me.mykindos.betterpvp.core.client.achievements.impl.dungeons.global.BraewoodCavernsAchievement;
import me.mykindos.betterpvp.core.client.achievements.impl.dungeons.global.BraewoodCitadelGlobalAchievement;
import me.mykindos.betterpvp.core.client.achievements.impl.dungeons.global.DuskmirePinnacleGlobalAchievement;
import me.mykindos.betterpvp.core.client.achievements.impl.dungeons.global.OakmistValleyGlobalAchievement;
import me.mykindos.betterpvp.core.client.achievements.impl.dungeons.oakmist.OakmistAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.dungeons.oakmist.OakmistValleyCategory;
import me.mykindos.betterpvp.core.client.achievements.impl.events.DefeatAllBossesOnceAchievement;
import me.mykindos.betterpvp.core.client.achievements.impl.events.bosses.deepcreature.DeepCreatureAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.events.bosses.deepcreature.DeepCreatureKillCategory;
import me.mykindos.betterpvp.core.client.achievements.impl.events.bosses.dreadbeard.DreadbeardAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.events.bosses.dreadbeard.DreadbeardKillCategory;
import me.mykindos.betterpvp.core.client.achievements.impl.events.bosses.global.DeepCreatureGlobalAchievement;
import me.mykindos.betterpvp.core.client.achievements.impl.events.bosses.global.DreadbeardGlobalAchievement;
import me.mykindos.betterpvp.core.client.achievements.impl.events.bosses.global.SkeletonKingGlobalAchievement;
import me.mykindos.betterpvp.core.client.achievements.impl.events.bosses.global.SoulKnightGlobalAchievement;
import me.mykindos.betterpvp.core.client.achievements.impl.events.bosses.global.ZanzulGlobalAchievement;
import me.mykindos.betterpvp.core.client.achievements.impl.events.bosses.skeletonking.SkeletonKingAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.events.bosses.skeletonking.SkeletonKingKillCategory;
import me.mykindos.betterpvp.core.client.achievements.impl.events.bosses.zanzul.ZanzulAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.events.bosses.zanzul.ZanzulKillCategory;
import me.mykindos.betterpvp.core.client.achievements.impl.events.undeadchests.UndeadChestsAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.events.undeadchests.UndeadChestsCategory;
import me.mykindos.betterpvp.core.client.achievements.impl.game.dom.capture.PointsCapturedAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.game.dom.capture.PointsCapturedCategory;
import me.mykindos.betterpvp.core.client.achievements.impl.game.wins.ChampionsWinAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.game.wins.ChampionsWinsCategory;
import me.mykindos.betterpvp.core.client.achievements.impl.general.damagedealt.DamageDealtAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.general.damagedealt.DamageDealtCategory;
import me.mykindos.betterpvp.core.client.achievements.impl.general.deaths.DeathAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.general.deaths.DeathCategory;
import me.mykindos.betterpvp.core.client.achievements.impl.general.healingdealt.HealingDealtAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.general.healingdealt.HealingDealtCategory;
import me.mykindos.betterpvp.core.client.achievements.impl.general.playerkills.PlayerKillsAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.general.playerkills.PlayerKillsCategory;
import me.mykindos.betterpvp.core.client.achievements.impl.progression.fishing.FishCaughtAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.progression.fishing.FishingAchievementCategory;
import me.mykindos.betterpvp.core.client.achievements.impl.progression.mining.MiningAchievementCategory;
import me.mykindos.betterpvp.core.client.achievements.impl.progression.mining.OreMinedAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.progression.woodcutting.LogChoppedAchievementLoader;
import me.mykindos.betterpvp.core.client.achievements.impl.progression.woodcutting.WoodcuttingAchievementCategory;
import me.mykindos.betterpvp.core.client.achievements.types.loaded.IConfigAchievementLoader;

import java.util.Set;

/**
 * Core's achievements, the loaders that build more of them from {@code achievements.yml}, and the categories they
 * are shown in. A new one is added here, and {@code AchievementsModuleTest} fails until it is.
 */
@Module
public interface AchievementsModule {

    @Provides
    @ElementsIntoSet
    @CoreAchievements
    static Set<IAchievement> achievements(AgilityAchievement agilityAchievement, CastFireball castFireball,
                                          CloneAchievement cloneAchievement, FleshHookAchievement fleshHookAchievement,
                                          JackOfAllTradesAchievement jackOfAllTradesAchievement,
                                          LeapAchievement leapAchievement,
                                          MagneticAxeAchievement magneticAxeAchievement,
                                          CannoneerAchievement cannoneerAchievement,
                                          DestroyCoreAchievement destroyCoreAchievement,
                                          PillageAchievement pillageAchievement,
                                          PillagedAchievement pillagedAchievement,
                                          SetCoreAchievement setCoreAchievement,
                                          TeleportHomeAchievement teleportHomeAchievement,
                                          UnclaimOtherAchievement unclaimOtherAchievement,
                                          BraewoodCavernsAchievement braewoodCavernsAchievement,
                                          BraewoodCitadelGlobalAchievement braewoodCitadelGlobalAchievement,
                                          DuskmirePinnacleGlobalAchievement duskmirePinnacleGlobalAchievement,
                                          OakmistValleyGlobalAchievement oakmistValleyGlobalAchievement,
                                          DeepCreatureGlobalAchievement deepCreatureGlobalAchievement,
                                          DreadbeardGlobalAchievement dreadbeardGlobalAchievement,
                                          SkeletonKingGlobalAchievement skeletonKingGlobalAchievement,
                                          SoulKnightGlobalAchievement soulKnightGlobalAchievement,
                                          ZanzulGlobalAchievement zanzulGlobalAchievement,
                                          DefeatAllBossesOnceAchievement defeatAllBossesOnceAchievement) {
        return Set.of(agilityAchievement, castFireball, cloneAchievement, fleshHookAchievement,
                jackOfAllTradesAchievement, leapAchievement, magneticAxeAchievement, cannoneerAchievement,
                destroyCoreAchievement, pillageAchievement, pillagedAchievement, setCoreAchievement,
                teleportHomeAchievement, unclaimOtherAchievement, braewoodCavernsAchievement,
                braewoodCitadelGlobalAchievement, duskmirePinnacleGlobalAchievement, oakmistValleyGlobalAchievement,
                deepCreatureGlobalAchievement, dreadbeardGlobalAchievement, skeletonKingGlobalAchievement,
                soulKnightGlobalAchievement, zanzulGlobalAchievement, defeatAllBossesOnceAchievement);
    }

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

    @Provides
    @ElementsIntoSet
    @CoreAchievements
    static Set<IAchievementCategory> categories(ClansCategory clansCategory, CombatCategory combatCategory,
                                                DungeonsCategory dungeonsCategory, EventCategory eventCategory,
                                                GameCategory gameCategory, ProgressionCategory progressionCategory,
                                                CoreBreakerCategory coreBreakerCategory,
                                                DemolisherCategory demolisherCategory,
                                                UpkeeperCategory upkeeperCategory,
                                                BraewoodCitadelCategory braewoodCitadelCategory,
                                                BraewoodCavernsCategory braewoodCavernsCategory,
                                                DuskmirePinnacleCategory duskmirePinnacleCategory,
                                                OakmistValleyCategory oakmistValleyCategory,
                                                DeepCreatureKillCategory deepCreatureKillCategory,
                                                DreadbeardKillCategory dreadbeardKillCategory,
                                                SkeletonKingKillCategory skeletonKingKillCategory,
                                                ZanzulKillCategory zanzulKillCategory,
                                                UndeadChestsCategory undeadChestsCategory,
                                                PointsCapturedCategory pointsCapturedCategory,
                                                ChampionsWinsCategory championsWinsCategory,
                                                DamageDealtCategory damageDealtCategory, DeathCategory deathCategory,
                                                HealingDealtCategory healingDealtCategory,
                                                PlayerKillsCategory playerKillsCategory,
                                                FishingAchievementCategory fishingAchievementCategory,
                                                MiningAchievementCategory miningAchievementCategory,
                                                WoodcuttingAchievementCategory woodcuttingAchievementCategory) {
        return Set.of(clansCategory, combatCategory, dungeonsCategory, eventCategory, gameCategory, progressionCategory,
                coreBreakerCategory, demolisherCategory, upkeeperCategory, braewoodCitadelCategory,
                braewoodCavernsCategory, duskmirePinnacleCategory, oakmistValleyCategory, deepCreatureKillCategory,
                dreadbeardKillCategory, skeletonKingKillCategory, zanzulKillCategory, undeadChestsCategory,
                pointsCapturedCategory, championsWinsCategory, damageDealtCategory, deathCategory, healingDealtCategory,
                playerKillsCategory, fishingAchievementCategory, miningAchievementCategory,
                woodcuttingAchievementCategory);
    }

}
