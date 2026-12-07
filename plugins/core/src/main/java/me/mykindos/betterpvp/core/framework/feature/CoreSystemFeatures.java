package me.mykindos.betterpvp.core.framework.feature;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.ClassKey;
import dagger.multibindings.IntoMap;
import me.mykindos.betterpvp.core.access.ItemAccessFeature;
import me.mykindos.betterpvp.core.block.worldedit.WorldEditSmartBlocksFeature;
import me.mykindos.betterpvp.core.chat.ChatFeature;
import me.mykindos.betterpvp.core.combat.CombatFeature;
import me.mykindos.betterpvp.core.combat.adapters.ModelEngineDamageFeature;
import me.mykindos.betterpvp.core.combat.adapters.MythicMobsDamageFeature;
import me.mykindos.betterpvp.core.combat.listeners.CombatSoundsFeature;
import me.mykindos.betterpvp.core.combat.listeners.mythicmobs.DamageNumbersFeature;
import me.mykindos.betterpvp.core.combat.listeners.mythicmobs.MobHealthBarsFeature;
import me.mykindos.betterpvp.core.combat.listeners.mythicmobs.MythicMobsCombatFeature;
import me.mykindos.betterpvp.core.command.commands.admin.AdminCommandsFeature;
import me.mykindos.betterpvp.core.command.commands.admin.zone.ZoneCommandsFeature;
import me.mykindos.betterpvp.core.command.commands.general.GeneralCommandsFeature;
import me.mykindos.betterpvp.core.command.commands.qol.QualityOfLifeCommandsFeature;
import me.mykindos.betterpvp.core.command.listener.CommandDispatchFeature;
import me.mykindos.betterpvp.core.cooldowns.CooldownsFeature;
import me.mykindos.betterpvp.core.effects.EffectsFeature;
import me.mykindos.betterpvp.core.energy.EnergyFeature;
import me.mykindos.betterpvp.core.exceptions.ExceptionReportsFeature;
import me.mykindos.betterpvp.core.framework.HatsAndSidebarsFeature;
import me.mykindos.betterpvp.core.framework.agones.AgonesFeature;
import me.mykindos.betterpvp.core.framework.blockbreak.BlockBreakFeature;
import me.mykindos.betterpvp.core.framework.blocktag.BlockTaggingFeature;
import me.mykindos.betterpvp.core.framework.chat.ChatCallbacksFeature;
import me.mykindos.betterpvp.core.framework.delayedactions.DelayedActionsFeature;
import me.mykindos.betterpvp.core.framework.display.DisplayEditingFeature;
import me.mykindos.betterpvp.core.framework.economy.CoinsFeature;
import me.mykindos.betterpvp.core.framework.inviting.InvitesFeature;
import me.mykindos.betterpvp.core.framework.metrics.ServerMetricsFeature;
import me.mykindos.betterpvp.core.framework.patch.RecipeBookPatchFeature;
import me.mykindos.betterpvp.core.framework.release.ReleaseWatchFeature;
import me.mykindos.betterpvp.core.framework.server.ServerMessagesFeature;
import me.mykindos.betterpvp.core.framework.startup.StartupSummaryFeature;
import me.mykindos.betterpvp.core.framework.statusbar.StatusBarFeature;
import me.mykindos.betterpvp.core.logging.item.ItemTrailFeature;
import me.mykindos.betterpvp.core.logging.retention.DataRetentionFeature;
import me.mykindos.betterpvp.core.menu.MenusFeature;
import me.mykindos.betterpvp.core.menu.quick.QuickMenusFeature;
import me.mykindos.betterpvp.core.playerstate.PlayerStateModule;
import me.mykindos.betterpvp.core.playerstate.session.PlayerHandoffFeature;
import me.mykindos.betterpvp.core.resourcepack.ResourcePacksFeature;
import me.mykindos.betterpvp.core.scheduler.TaskSchedulerFeature;
import me.mykindos.betterpvp.core.settings.SettingsFeature;
import me.mykindos.betterpvp.core.stats.LeaderboardsFeature;
import me.mykindos.betterpvp.core.tips.TipsFeature;
import me.mykindos.betterpvp.core.tracking.ActivityTrackingFeature;
import me.mykindos.betterpvp.core.trade.TradingFeature;
import me.mykindos.betterpvp.core.vote.VotingCratesFeature;

/**
 * The features of core's commands, the framework, combat, effects, chat and the smaller systems: the packages every
 * core package the item and world lists don't name. Each lane of the move to Dagger adds its features to its own file,
 * one {@code @Binds @IntoMap @ClassKey} block per feature in class-name order, so lanes don't conflict.
 */
@Module(includes = PlayerStateModule.class)
interface CoreSystemFeatures {

    @Binds
    @IntoMap
    @ClassKey(ActivityTrackingFeature.class)
    Feature activityTracking(ActivityTrackingFeature feature);

    @Binds
    @IntoMap
    @ClassKey(AdminCommandsFeature.class)
    Feature adminCommands(AdminCommandsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(AgonesFeature.class)
    Feature agones(AgonesFeature feature);

    @Binds
    @IntoMap
    @ClassKey(BlockBreakFeature.class)
    Feature blockBreak(BlockBreakFeature feature);

    @Binds
    @IntoMap
    @ClassKey(BlockTaggingFeature.class)
    Feature blockTagging(BlockTaggingFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ChatCallbacksFeature.class)
    Feature chatCallbacks(ChatCallbacksFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ChatFeature.class)
    Feature chat(ChatFeature feature);

    @Binds
    @IntoMap
    @ClassKey(CoinsFeature.class)
    Feature coins(CoinsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(CombatFeature.class)
    Feature combat(CombatFeature feature);

    @Binds
    @IntoMap
    @ClassKey(CombatSoundsFeature.class)
    Feature combatSounds(CombatSoundsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(CommandDispatchFeature.class)
    Feature commandDispatch(CommandDispatchFeature feature);

    @Binds
    @IntoMap
    @ClassKey(CooldownsFeature.class)
    Feature cooldowns(CooldownsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(DamageNumbersFeature.class)
    Feature damageNumbers(DamageNumbersFeature feature);

    @Binds
    @IntoMap
    @ClassKey(DataRetentionFeature.class)
    Feature dataRetention(DataRetentionFeature feature);

    @Binds
    @IntoMap
    @ClassKey(DelayedActionsFeature.class)
    Feature delayedActions(DelayedActionsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(DisplayEditingFeature.class)
    Feature displayEditing(DisplayEditingFeature feature);

    @Binds
    @IntoMap
    @ClassKey(EffectsFeature.class)
    Feature effects(EffectsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(EnergyFeature.class)
    Feature energy(EnergyFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ExceptionReportsFeature.class)
    Feature exceptionReports(ExceptionReportsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(GeneralCommandsFeature.class)
    Feature generalCommands(GeneralCommandsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(HatsAndSidebarsFeature.class)
    Feature hatsAndSidebars(HatsAndSidebarsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(InvitesFeature.class)
    Feature invites(InvitesFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ItemAccessFeature.class)
    Feature itemAccess(ItemAccessFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ItemTrailFeature.class)
    Feature itemTrail(ItemTrailFeature feature);

    @Binds
    @IntoMap
    @ClassKey(LeaderboardsFeature.class)
    Feature leaderboards(LeaderboardsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(MenusFeature.class)
    Feature menus(MenusFeature feature);

    @Binds
    @IntoMap
    @ClassKey(MobHealthBarsFeature.class)
    Feature mobHealthBars(MobHealthBarsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ModelEngineDamageFeature.class)
    Feature modelEngineDamage(ModelEngineDamageFeature feature);

    @Binds
    @IntoMap
    @ClassKey(MythicMobsCombatFeature.class)
    Feature mythicMobsCombat(MythicMobsCombatFeature feature);

    @Binds
    @IntoMap
    @ClassKey(MythicMobsDamageFeature.class)
    Feature mythicMobsDamage(MythicMobsDamageFeature feature);

    @Binds
    @IntoMap
    @ClassKey(PlayerHandoffFeature.class)
    Feature playerHandoff(PlayerHandoffFeature feature);

    @Binds
    @IntoMap
    @ClassKey(QualityOfLifeCommandsFeature.class)
    Feature qualityOfLifeCommands(QualityOfLifeCommandsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(QuickMenusFeature.class)
    Feature quickMenus(QuickMenusFeature feature);

    @Binds
    @IntoMap
    @ClassKey(RecipeBookPatchFeature.class)
    Feature recipeBookPatch(RecipeBookPatchFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ReleaseWatchFeature.class)
    Feature releaseWatch(ReleaseWatchFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ResourcePacksFeature.class)
    Feature resourcePacks(ResourcePacksFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ServerMessagesFeature.class)
    Feature serverMessages(ServerMessagesFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ServerMetricsFeature.class)
    Feature serverMetrics(ServerMetricsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(SettingsFeature.class)
    Feature settings(SettingsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(StartupSummaryFeature.class)
    Feature startupSummary(StartupSummaryFeature feature);

    @Binds
    @IntoMap
    @ClassKey(StatusBarFeature.class)
    Feature statusBar(StatusBarFeature feature);

    @Binds
    @IntoMap
    @ClassKey(TaskSchedulerFeature.class)
    Feature taskScheduler(TaskSchedulerFeature feature);

    @Binds
    @IntoMap
    @ClassKey(TipsFeature.class)
    Feature tips(TipsFeature feature);

    @Binds
    @IntoMap
    @ClassKey(TradingFeature.class)
    Feature trading(TradingFeature feature);

    @Binds
    @IntoMap
    @ClassKey(VotingCratesFeature.class)
    Feature votingCrates(VotingCratesFeature feature);

    @Binds
    @IntoMap
    @ClassKey(WorldEditSmartBlocksFeature.class)
    Feature worldEditSmartBlocks(WorldEditSmartBlocksFeature feature);

    @Binds
    @IntoMap
    @ClassKey(ZoneCommandsFeature.class)
    Feature zoneCommands(ZoneCommandsFeature feature);

}
