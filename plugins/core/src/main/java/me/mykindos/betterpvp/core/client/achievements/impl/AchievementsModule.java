package me.mykindos.betterpvp.core.client.achievements.impl;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.IntoSet;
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

/**
 * Core's achievements, the loaders that build more of them from {@code achievements.yml}, and the categories they
 * are shown in. A new one is added here, and {@code AchievementsModuleTest} fails until it is.
 */
@Module
public interface AchievementsModule {

    @Binds @IntoSet @CoreAchievements IAchievement agility(AgilityAchievement achievement);
    @Binds @IntoSet @CoreAchievements IAchievement castFireball(CastFireball achievement);
    @Binds @IntoSet @CoreAchievements IAchievement clone(CloneAchievement achievement);
    @Binds @IntoSet @CoreAchievements IAchievement fleshHook(FleshHookAchievement achievement);
    @Binds @IntoSet @CoreAchievements IAchievement jackOfAllTrades(JackOfAllTradesAchievement achievement);
    @Binds @IntoSet @CoreAchievements IAchievement leap(LeapAchievement achievement);
    @Binds @IntoSet @CoreAchievements IAchievement magneticAxe(MagneticAxeAchievement achievement);
    @Binds @IntoSet @CoreAchievements IAchievement cannoneer(CannoneerAchievement achievement);
    @Binds @IntoSet @CoreAchievements IAchievement destroyCore(DestroyCoreAchievement achievement);
    @Binds @IntoSet @CoreAchievements IAchievement pillage(PillageAchievement achievement);
    @Binds @IntoSet @CoreAchievements IAchievement pillaged(PillagedAchievement achievement);
    @Binds @IntoSet @CoreAchievements IAchievement setCore(SetCoreAchievement achievement);
    @Binds @IntoSet @CoreAchievements IAchievement teleportHome(TeleportHomeAchievement achievement);
    @Binds @IntoSet @CoreAchievements IAchievement unclaimOther(UnclaimOtherAchievement achievement);
    @Binds @IntoSet @CoreAchievements IAchievement braewoodCaverns(BraewoodCavernsAchievement achievement);
    @Binds @IntoSet @CoreAchievements IAchievement braewoodCitadelGlobal(BraewoodCitadelGlobalAchievement achievement);
    @Binds @IntoSet @CoreAchievements
    IAchievement duskmirePinnacleGlobal(DuskmirePinnacleGlobalAchievement achievement);
    @Binds @IntoSet @CoreAchievements IAchievement oakmistValleyGlobal(OakmistValleyGlobalAchievement achievement);
    @Binds @IntoSet @CoreAchievements IAchievement deepCreatureGlobal(DeepCreatureGlobalAchievement achievement);
    @Binds @IntoSet @CoreAchievements IAchievement dreadbeardGlobal(DreadbeardGlobalAchievement achievement);
    @Binds @IntoSet @CoreAchievements IAchievement skeletonKingGlobal(SkeletonKingGlobalAchievement achievement);
    @Binds @IntoSet @CoreAchievements IAchievement soulKnightGlobal(SoulKnightGlobalAchievement achievement);
    @Binds @IntoSet @CoreAchievements IAchievement zanzulGlobal(ZanzulGlobalAchievement achievement);
    @Binds @IntoSet @CoreAchievements IAchievement defeatAllBossesOnce(DefeatAllBossesOnceAchievement achievement);

    @Binds @IntoSet @CoreAchievements IConfigAchievementLoader<?> coreBreaker(CoreBreakerAchievementLoader loader);
    @Binds @IntoSet @CoreAchievements IConfigAchievementLoader<?> demolisher(DemolisherAchievementLoader loader);
    @Binds @IntoSet @CoreAchievements IConfigAchievementLoader<?> dominator(DominatorAchievementLoader loader);
    @Binds @IntoSet @CoreAchievements IConfigAchievementLoader<?> upkeeper(UpkeeperAchievementLoader loader);
    @Binds @IntoSet @CoreAchievements
    IConfigAchievementLoader<?> braewoodCitadel(BraewoodCitadelAchievementLoader loader);
    @Binds @IntoSet @CoreAchievements
    IConfigAchievementLoader<?> braewoodCavernsAchievementLoader(BraewoodCavernsAchievementLoader loader);
    @Binds @IntoSet @CoreAchievements IConfigAchievementLoader<?> duskmire(DuskmireAchievementLoader loader);
    @Binds @IntoSet @CoreAchievements IConfigAchievementLoader<?> oakmist(OakmistAchievementLoader loader);
    @Binds @IntoSet @CoreAchievements IConfigAchievementLoader<?> deepCreature(DeepCreatureAchievementLoader loader);
    @Binds @IntoSet @CoreAchievements IConfigAchievementLoader<?> dreadbeard(DreadbeardAchievementLoader loader);
    @Binds @IntoSet @CoreAchievements IConfigAchievementLoader<?> skeletonKing(SkeletonKingAchievementLoader loader);
    @Binds @IntoSet @CoreAchievements IConfigAchievementLoader<?> zanzul(ZanzulAchievementLoader loader);
    @Binds @IntoSet @CoreAchievements IConfigAchievementLoader<?> undeadChests(UndeadChestsAchievementLoader loader);
    @Binds @IntoSet @CoreAchievements
    IConfigAchievementLoader<?> pointsCaptured(PointsCapturedAchievementLoader loader);
    @Binds @IntoSet @CoreAchievements IConfigAchievementLoader<?> championsWin(ChampionsWinAchievementLoader loader);
    @Binds @IntoSet @CoreAchievements IConfigAchievementLoader<?> damageDealt(DamageDealtAchievementLoader loader);
    @Binds @IntoSet @CoreAchievements IConfigAchievementLoader<?> death(DeathAchievementLoader loader);
    @Binds @IntoSet @CoreAchievements IConfigAchievementLoader<?> healingDealt(HealingDealtAchievementLoader loader);
    @Binds @IntoSet @CoreAchievements IConfigAchievementLoader<?> playerKills(PlayerKillsAchievementLoader loader);
    @Binds @IntoSet @CoreAchievements IConfigAchievementLoader<?> fishCaught(FishCaughtAchievementLoader loader);
    @Binds @IntoSet @CoreAchievements IConfigAchievementLoader<?> oreMined(OreMinedAchievementLoader loader);
    @Binds @IntoSet @CoreAchievements IConfigAchievementLoader<?> logChopped(LogChoppedAchievementLoader loader);

    @Binds @IntoSet @CoreAchievements IAchievementCategory clans(ClansCategory category);
    @Binds @IntoSet @CoreAchievements IAchievementCategory combat(CombatCategory category);
    @Binds @IntoSet @CoreAchievements IAchievementCategory dungeons(DungeonsCategory category);
    @Binds @IntoSet @CoreAchievements IAchievementCategory event(EventCategory category);
    @Binds @IntoSet @CoreAchievements IAchievementCategory game(GameCategory category);
    @Binds @IntoSet @CoreAchievements IAchievementCategory progression(ProgressionCategory category);
    @Binds @IntoSet @CoreAchievements IAchievementCategory coreBreakerCategory(CoreBreakerCategory category);
    @Binds @IntoSet @CoreAchievements IAchievementCategory demolisherCategory(DemolisherCategory category);
    @Binds @IntoSet @CoreAchievements IAchievementCategory upkeeperCategory(UpkeeperCategory category);
    @Binds @IntoSet @CoreAchievements IAchievementCategory braewoodCitadelCategory(BraewoodCitadelCategory category);
    @Binds @IntoSet @CoreAchievements IAchievementCategory braewoodCavernsCategory(BraewoodCavernsCategory category);
    @Binds @IntoSet @CoreAchievements IAchievementCategory duskmirePinnacle(DuskmirePinnacleCategory category);
    @Binds @IntoSet @CoreAchievements IAchievementCategory oakmistValley(OakmistValleyCategory category);
    @Binds @IntoSet @CoreAchievements IAchievementCategory deepCreatureKill(DeepCreatureKillCategory category);
    @Binds @IntoSet @CoreAchievements IAchievementCategory dreadbeardKill(DreadbeardKillCategory category);
    @Binds @IntoSet @CoreAchievements IAchievementCategory skeletonKingKill(SkeletonKingKillCategory category);
    @Binds @IntoSet @CoreAchievements IAchievementCategory zanzulKill(ZanzulKillCategory category);
    @Binds @IntoSet @CoreAchievements IAchievementCategory undeadChestsCategory(UndeadChestsCategory category);
    @Binds @IntoSet @CoreAchievements IAchievementCategory pointsCapturedCategory(PointsCapturedCategory category);
    @Binds @IntoSet @CoreAchievements IAchievementCategory championsWins(ChampionsWinsCategory category);
    @Binds @IntoSet @CoreAchievements IAchievementCategory damageDealtCategory(DamageDealtCategory category);
    @Binds @IntoSet @CoreAchievements IAchievementCategory deathCategory(DeathCategory category);
    @Binds @IntoSet @CoreAchievements IAchievementCategory healingDealtCategory(HealingDealtCategory category);
    @Binds @IntoSet @CoreAchievements IAchievementCategory playerKillsCategory(PlayerKillsCategory category);
    @Binds @IntoSet @CoreAchievements IAchievementCategory fishingAchievement(FishingAchievementCategory category);
    @Binds @IntoSet @CoreAchievements IAchievementCategory miningAchievement(MiningAchievementCategory category);
    @Binds @IntoSet @CoreAchievements
    IAchievementCategory woodcuttingAchievement(WoodcuttingAchievementCategory category);

}
