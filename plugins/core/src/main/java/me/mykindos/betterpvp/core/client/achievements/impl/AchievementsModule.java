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

    @Binds @IntoSet @CoreAchievements
    IAchievement agilityAchievement(AgilityAchievement achievement);

    @Binds @IntoSet @CoreAchievements
    IAchievement castFireball(CastFireball achievement);

    @Binds @IntoSet @CoreAchievements
    IAchievement cloneAchievement(CloneAchievement achievement);

    @Binds @IntoSet @CoreAchievements
    IAchievement fleshHookAchievement(FleshHookAchievement achievement);

    @Binds @IntoSet @CoreAchievements
    IAchievement jackOfAllTradesAchievement(JackOfAllTradesAchievement achievement);

    @Binds @IntoSet @CoreAchievements
    IAchievement leapAchievement(LeapAchievement achievement);

    @Binds @IntoSet @CoreAchievements
    IAchievement magneticAxeAchievement(MagneticAxeAchievement achievement);

    @Binds @IntoSet @CoreAchievements
    IAchievement cannoneerAchievement(CannoneerAchievement achievement);

    @Binds @IntoSet @CoreAchievements
    IAchievement destroyCoreAchievement(DestroyCoreAchievement achievement);

    @Binds @IntoSet @CoreAchievements
    IAchievement pillageAchievement(PillageAchievement achievement);

    @Binds @IntoSet @CoreAchievements
    IAchievement pillagedAchievement(PillagedAchievement achievement);

    @Binds @IntoSet @CoreAchievements
    IAchievement setCoreAchievement(SetCoreAchievement achievement);

    @Binds @IntoSet @CoreAchievements
    IAchievement teleportHomeAchievement(TeleportHomeAchievement achievement);

    @Binds @IntoSet @CoreAchievements
    IAchievement unclaimOtherAchievement(UnclaimOtherAchievement achievement);

    @Binds @IntoSet @CoreAchievements
    IAchievement braewoodCavernsAchievement(BraewoodCavernsAchievement achievement);

    @Binds @IntoSet @CoreAchievements
    IAchievement braewoodCitadelGlobalAchievement(BraewoodCitadelGlobalAchievement achievement);

    @Binds @IntoSet @CoreAchievements
    IAchievement duskmirePinnacleGlobalAchievement(DuskmirePinnacleGlobalAchievement achievement);

    @Binds @IntoSet @CoreAchievements
    IAchievement oakmistValleyGlobalAchievement(OakmistValleyGlobalAchievement achievement);

    @Binds @IntoSet @CoreAchievements
    IAchievement deepCreatureGlobalAchievement(DeepCreatureGlobalAchievement achievement);

    @Binds @IntoSet @CoreAchievements
    IAchievement dreadbeardGlobalAchievement(DreadbeardGlobalAchievement achievement);

    @Binds @IntoSet @CoreAchievements
    IAchievement skeletonKingGlobalAchievement(SkeletonKingGlobalAchievement achievement);

    @Binds @IntoSet @CoreAchievements
    IAchievement soulKnightGlobalAchievement(SoulKnightGlobalAchievement achievement);

    @Binds @IntoSet @CoreAchievements
    IAchievement zanzulGlobalAchievement(ZanzulGlobalAchievement achievement);

    @Binds @IntoSet @CoreAchievements
    IAchievement defeatAllBossesOnceAchievement(DefeatAllBossesOnceAchievement achievement);

    @Binds @IntoSet @CoreAchievements
    IConfigAchievementLoader<?> coreBreakerAchievementLoader(CoreBreakerAchievementLoader loader);

    @Binds @IntoSet @CoreAchievements
    IConfigAchievementLoader<?> demolisherAchievementLoader(DemolisherAchievementLoader loader);

    @Binds @IntoSet @CoreAchievements
    IConfigAchievementLoader<?> dominatorAchievementLoader(DominatorAchievementLoader loader);

    @Binds @IntoSet @CoreAchievements
    IConfigAchievementLoader<?> upkeeperAchievementLoader(UpkeeperAchievementLoader loader);

    @Binds @IntoSet @CoreAchievements
    IConfigAchievementLoader<?> braewoodCitadelAchievementLoader(BraewoodCitadelAchievementLoader loader);

    @Binds @IntoSet @CoreAchievements
    IConfigAchievementLoader<?> braewoodCavernsAchievementLoader(BraewoodCavernsAchievementLoader loader);

    @Binds @IntoSet @CoreAchievements
    IConfigAchievementLoader<?> duskmireAchievementLoader(DuskmireAchievementLoader loader);

    @Binds @IntoSet @CoreAchievements
    IConfigAchievementLoader<?> oakmistAchievementLoader(OakmistAchievementLoader loader);

    @Binds @IntoSet @CoreAchievements
    IConfigAchievementLoader<?> deepCreatureAchievementLoader(DeepCreatureAchievementLoader loader);

    @Binds @IntoSet @CoreAchievements
    IConfigAchievementLoader<?> dreadbeardAchievementLoader(DreadbeardAchievementLoader loader);

    @Binds @IntoSet @CoreAchievements
    IConfigAchievementLoader<?> skeletonKingAchievementLoader(SkeletonKingAchievementLoader loader);

    @Binds @IntoSet @CoreAchievements
    IConfigAchievementLoader<?> zanzulAchievementLoader(ZanzulAchievementLoader loader);

    @Binds @IntoSet @CoreAchievements
    IConfigAchievementLoader<?> undeadChestsAchievementLoader(UndeadChestsAchievementLoader loader);

    @Binds @IntoSet @CoreAchievements
    IConfigAchievementLoader<?> pointsCapturedAchievementLoader(PointsCapturedAchievementLoader loader);

    @Binds @IntoSet @CoreAchievements
    IConfigAchievementLoader<?> championsWinAchievementLoader(ChampionsWinAchievementLoader loader);

    @Binds @IntoSet @CoreAchievements
    IConfigAchievementLoader<?> damageDealtAchievementLoader(DamageDealtAchievementLoader loader);

    @Binds @IntoSet @CoreAchievements
    IConfigAchievementLoader<?> deathAchievementLoader(DeathAchievementLoader loader);

    @Binds @IntoSet @CoreAchievements
    IConfigAchievementLoader<?> healingDealtAchievementLoader(HealingDealtAchievementLoader loader);

    @Binds @IntoSet @CoreAchievements
    IConfigAchievementLoader<?> playerKillsAchievementLoader(PlayerKillsAchievementLoader loader);

    @Binds @IntoSet @CoreAchievements
    IConfigAchievementLoader<?> fishCaughtAchievementLoader(FishCaughtAchievementLoader loader);

    @Binds @IntoSet @CoreAchievements
    IConfigAchievementLoader<?> oreMinedAchievementLoader(OreMinedAchievementLoader loader);

    @Binds @IntoSet @CoreAchievements
    IConfigAchievementLoader<?> logChoppedAchievementLoader(LogChoppedAchievementLoader loader);

    @Binds @IntoSet @CoreAchievements
    IAchievementCategory clansCategory(ClansCategory category);

    @Binds @IntoSet @CoreAchievements
    IAchievementCategory combatCategory(CombatCategory category);

    @Binds @IntoSet @CoreAchievements
    IAchievementCategory dungeonsCategory(DungeonsCategory category);

    @Binds @IntoSet @CoreAchievements
    IAchievementCategory eventCategory(EventCategory category);

    @Binds @IntoSet @CoreAchievements
    IAchievementCategory gameCategory(GameCategory category);

    @Binds @IntoSet @CoreAchievements
    IAchievementCategory progressionCategory(ProgressionCategory category);

    @Binds @IntoSet @CoreAchievements
    IAchievementCategory coreBreakerCategory(CoreBreakerCategory category);

    @Binds @IntoSet @CoreAchievements
    IAchievementCategory demolisherCategory(DemolisherCategory category);

    @Binds @IntoSet @CoreAchievements
    IAchievementCategory upkeeperCategory(UpkeeperCategory category);

    @Binds @IntoSet @CoreAchievements
    IAchievementCategory braewoodCitadelCategory(BraewoodCitadelCategory category);

    @Binds @IntoSet @CoreAchievements
    IAchievementCategory braewoodCavernsCategory(BraewoodCavernsCategory category);

    @Binds @IntoSet @CoreAchievements
    IAchievementCategory duskmirePinnacleCategory(DuskmirePinnacleCategory category);

    @Binds @IntoSet @CoreAchievements
    IAchievementCategory oakmistValleyCategory(OakmistValleyCategory category);

    @Binds @IntoSet @CoreAchievements
    IAchievementCategory deepCreatureKillCategory(DeepCreatureKillCategory category);

    @Binds @IntoSet @CoreAchievements
    IAchievementCategory dreadbeardKillCategory(DreadbeardKillCategory category);

    @Binds @IntoSet @CoreAchievements
    IAchievementCategory skeletonKingKillCategory(SkeletonKingKillCategory category);

    @Binds @IntoSet @CoreAchievements
    IAchievementCategory zanzulKillCategory(ZanzulKillCategory category);

    @Binds @IntoSet @CoreAchievements
    IAchievementCategory undeadChestsCategory(UndeadChestsCategory category);

    @Binds @IntoSet @CoreAchievements
    IAchievementCategory pointsCapturedCategory(PointsCapturedCategory category);

    @Binds @IntoSet @CoreAchievements
    IAchievementCategory championsWinsCategory(ChampionsWinsCategory category);

    @Binds @IntoSet @CoreAchievements
    IAchievementCategory damageDealtCategory(DamageDealtCategory category);

    @Binds @IntoSet @CoreAchievements
    IAchievementCategory deathCategory(DeathCategory category);

    @Binds @IntoSet @CoreAchievements
    IAchievementCategory healingDealtCategory(HealingDealtCategory category);

    @Binds @IntoSet @CoreAchievements
    IAchievementCategory playerKillsCategory(PlayerKillsCategory category);

    @Binds @IntoSet @CoreAchievements
    IAchievementCategory fishingAchievementCategory(FishingAchievementCategory category);

    @Binds @IntoSet @CoreAchievements
    IAchievementCategory miningAchievementCategory(MiningAchievementCategory category);

    @Binds @IntoSet @CoreAchievements
    IAchievementCategory woodcuttingAchievementCategory(WoodcuttingAchievementCategory category);

}
