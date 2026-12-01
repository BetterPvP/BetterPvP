package me.mykindos.betterpvp.core.framework.feature;

import com.google.inject.AbstractModule;
import com.google.inject.TypeLiteral;
import me.mykindos.betterpvp.core.access.ItemAccessService;
import me.mykindos.betterpvp.core.chat.filter.IFilterService;
import me.mykindos.betterpvp.core.chat.ignore.IIgnoreService;
import me.mykindos.betterpvp.core.chat.network.NetworkChannels;
import me.mykindos.betterpvp.core.chat.network.PrivateMessages;
import me.mykindos.betterpvp.core.combat.CombatConfig;
import me.mykindos.betterpvp.core.combat.CombatFeaturesService;
import me.mykindos.betterpvp.core.combat.attack.MeleeCombatSettings;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseRegistry;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLogManager;
import me.mykindos.betterpvp.core.combat.delay.DamageDelayManager;
import me.mykindos.betterpvp.core.combat.health.EntityHealthService;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.combat.stats.impl.GlobalCombatLeaderboard;
import me.mykindos.betterpvp.core.combat.stats.impl.GlobalCombatStatsRepository;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableHandler;
import me.mykindos.betterpvp.core.command.CommandManager;
import me.mykindos.betterpvp.core.command.CommandsConfig;
import me.mykindos.betterpvp.core.command.commands.admin.NetworkCompletions;
import me.mykindos.betterpvp.core.command.loader.CoreCommandLoader;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.cooldowns.persistent.PersistentCooldownService;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.database.mappers.PropertyMapper;
import me.mykindos.betterpvp.core.discord.DiscordConfig;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.ProtectionConfig;
import me.mykindos.betterpvp.core.energy.EnergyConfig;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.framework.TeleportRules;
import me.mykindos.betterpvp.core.framework.agones.AgonesConfig;
import me.mykindos.betterpvp.core.framework.agones.AgonesLifecycle;
import me.mykindos.betterpvp.core.framework.agones.DrainRoute;
import me.mykindos.betterpvp.core.framework.agones.GameServerSdk;
import me.mykindos.betterpvp.core.framework.agones.ServerDrain;
import me.mykindos.betterpvp.core.framework.blockbreak.global.GlobalBlockBreakRules;
import me.mykindos.betterpvp.core.framework.blockbreak.global.GlobalBlockBreakRulesImpl;
import me.mykindos.betterpvp.core.framework.blocktag.BlockTagManager;
import me.mykindos.betterpvp.core.framework.chat.ChatCallbacks;
import me.mykindos.betterpvp.core.framework.economy.CoinDropConfig;
import me.mykindos.betterpvp.core.framework.economy.ledger.Ledger;
import me.mykindos.betterpvp.core.framework.hat.HatProtocol;
import me.mykindos.betterpvp.core.framework.hat.PacketHatController;
import me.mykindos.betterpvp.core.framework.inviting.InviteHandler;
import me.mykindos.betterpvp.core.framework.metrics.MetricsConfig;
import me.mykindos.betterpvp.core.framework.metrics.ServerMetrics;
import me.mykindos.betterpvp.core.framework.net.MessageBus;
import me.mykindos.betterpvp.core.framework.net.NatsConnection;
import me.mykindos.betterpvp.core.framework.net.NetworkLayer;
import me.mykindos.betterpvp.core.framework.net.PlayerTransfer;
import me.mykindos.betterpvp.core.framework.net.ServerLabel;
import me.mykindos.betterpvp.core.framework.net.SiteDirectory;
import me.mykindos.betterpvp.core.framework.net.SiteHosts;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.server.CrossServerMessageService;
import me.mykindos.betterpvp.core.framework.sidebar.SidebarController;
import me.mykindos.betterpvp.core.framework.updater.UpdateEventExecutor;
import me.mykindos.betterpvp.core.framework.updater.UpdaterConfig;
import me.mykindos.betterpvp.core.leaderboards.CoreLeaderboardLoader;
import me.mykindos.betterpvp.core.listener.loader.CoreListenerLoader;
import me.mykindos.betterpvp.core.logging.repository.LogRepository;
import me.mykindos.betterpvp.core.menu.dialog.DialogSessions;
import me.mykindos.betterpvp.core.menu.dialog.screen.GuiScreens;
import me.mykindos.betterpvp.core.playerstate.session.NetworkRoster;
import me.mykindos.betterpvp.core.playerstate.session.PlayerDataFlushes;
import me.mykindos.betterpvp.core.playerstate.session.PlayerLocator;
import me.mykindos.betterpvp.core.resourcepack.ResourcePackConfig;
import me.mykindos.betterpvp.core.resourcepack.ResourcePackService;
import me.mykindos.betterpvp.core.scheduler.TaskScheduler;
import me.mykindos.betterpvp.core.stats.LeaderboardSync;
import me.mykindos.betterpvp.core.stats.repository.LeaderboardManager;
import me.mykindos.betterpvp.core.tips.TipConfig;
import me.mykindos.betterpvp.core.tips.TipManager;
import me.mykindos.betterpvp.core.tracking.ActivityConfig;
import me.mykindos.betterpvp.core.tracking.PlayerActivityService;
import me.mykindos.betterpvp.core.trade.TradeConfig;
import me.mykindos.betterpvp.core.utilities.model.display.PlayerHeadProvider;

/**
 * Hands Guice the instances {@link CoreComponent} builds for core's commands, the framework, combat, effects, chat and
 * the smaller systems (every core package the item and world lists don't name), so a class Guice still builds gets the
 * same one. Each lane adds its bindings here in type-name order, with its typed configs last.
 */
final class CoreSystemBridge extends AbstractModule {

    private final CoreComponent component;

    CoreSystemBridge(CoreComponent component) {
        this.component = component;
    }

    @Override
    protected void configure() {
        bind(AgonesLifecycle.class).toProvider(component::agonesLifecycle);
        bind(BlockTagManager.class).toProvider(component::blockTagManager);
        bind(ChatCallbacks.class).toProvider(component::chatCallbacks);
        bind(CombatFeaturesService.class).toProvider(component::combatFeaturesService);
        bind(CommandManager.class).toProvider(component::commandManager);
        bind(CooldownManager.class).toProvider(component::cooldownManager);
        bind(CoreCommandLoader.class).toProvider(component::coreCommandLoader);
        bind(CoreLeaderboardLoader.class).toProvider(component::coreLeaderboardLoader);
        bind(CoreListenerLoader.class).toProvider(component::coreListenerLoader);
        bind(CrossServerMessageService.class).toProvider(component::crossServerMessageService);
        bind(DamageCauseRegistry.class).toProvider(component::damageCauseRegistry);
        bind(DamageDelayManager.class).toProvider(component::damageDelayManager);
        bind(DamageEventProcessor.class).toProvider(component::damageEventProcessor);
        bind(DamageLogManager.class).toProvider(component::damageLogManager);
        bind(Database.class).toProvider(component::database);
        bind(DialogSessions.class).toProvider(component::dialogSessions);
        bind(DrainRoute.class).toProvider(component::drainRoute);
        bind(EffectManager.class).toProvider(component::effectManager);
        bind(EnergyService.class).toProvider(component::energyService);
        bind(EntityHealthService.class).toProvider(component::entityHealthService);
        bind(GameServerSdk.class).toProvider(component::gameServerSdk);
        bind(GlobalBlockBreakRules.class).toProvider(component::globalBlockBreakRules);
        bind(GlobalBlockBreakRulesImpl.class).toProvider(component::globalBlockBreakRulesImpl);
        bind(GlobalCombatLeaderboard.class).toProvider(component::globalCombatLeaderboard);
        bind(GlobalCombatStatsRepository.class).toProvider(component::globalCombatStatsRepository);
        bind(GuiScreens.class).toProvider(component::guiScreens);
        bind(HatProtocol.class).toProvider(component::hatProtocol);
        bind(IFilterService.class).toProvider(component::filterService);
        bind(IIgnoreService.class).toProvider(component::ignoreService);
        bind(InviteHandler.class).toProvider(component::inviteHandler);
        bind(ItemAccessService.class).toProvider(component::itemAccessService);
        bind(LeaderboardManager.class).toProvider(component::leaderboardManager);
        bind(LeaderboardSync.class).toProvider(component::leaderboardSync);
        bind(Ledger.class).toProvider(component::ledger);
        bind(LogRepository.class).toProvider(component::logRepository);
        bind(MeleeCombatSettings.class).toProvider(component::meleeCombatSettings);
        bind(MessageBus.class).toProvider(component::messageBus);
        bind(NatsConnection.class).toProvider(component::natsConnection);
        bind(NetworkChannels.class).toProvider(component::networkChannels);
        bind(NetworkCompletions.class).toProvider(component::networkCompletions);
        bind(NetworkLayer.class).toProvider(component::networkLayer);
        bind(NetworkRoster.class).toProvider(component::networkRoster);
        bind(PacketHatController.class).toProvider(component::packetHatController);
        bind(PersistentCooldownService.class).toProvider(component::persistentCooldownService);
        bind(PlayerActivityService.class).toProvider(component::playerActivityService);
        bind(PlayerDataFlushes.class).toProvider(component::playerDataFlushes);
        bind(PlayerHeadProvider.class).toProvider(component::playerHeadProvider);
        bind(PlayerLocator.class).toProvider(component::playerLocator);
        bind(PlayerTransfer.class).toProvider(component::playerTransfer);
        bind(PrivateMessages.class).toProvider(component::privateMessages);
        bind(PropertyMapper.class).toProvider(component::propertyMapper);
        bind(ResourcePackService.class).toProvider(component::resourcePackService);
        bind(RoleGate.class).toProvider(component::roleGate);
        bind(ServerDrain.class).toProvider(component::serverDrain);
        bind(ServerLabel.class).toProvider(component::serverLabel);
        bind(ServerMetrics.class).toProvider(component::serverMetrics);
        bind(SidebarController.class).toProvider(component::sidebarController);
        bind(SiteDirectory.class).toProvider(component::siteDirectory);
        bind(SiteHosts.class).toProvider(component::siteHosts);
        bind(TaskScheduler.class).toProvider(component::taskScheduler);
        bind(TeleportRules.class).toProvider(component::teleportRules);
        bind(ThrowableHandler.class).toProvider(component::throwableHandler);
        bind(TipManager.class).toProvider(component::tipManager);
        bind(UpdateEventExecutor.class).toProvider(component::updateEventExecutor);
        bind(new TypeLiteral<TypedConfig<ActivityConfig>>() {}).toProvider(component::activityConfig);
        bind(new TypeLiteral<TypedConfig<AgonesConfig>>() {}).toProvider(component::agonesConfig);
        bind(new TypeLiteral<TypedConfig<CoinDropConfig>>() {}).toProvider(component::coinDropConfig);
        bind(new TypeLiteral<TypedConfig<CombatConfig>>() {}).toProvider(component::combatConfig);
        bind(new TypeLiteral<TypedConfig<CommandsConfig>>() {}).toProvider(component::commandsConfig);
        bind(new TypeLiteral<TypedConfig<DiscordConfig>>() {}).toProvider(component::discordConfig);
        bind(new TypeLiteral<TypedConfig<EnergyConfig>>() {}).toProvider(component::energyConfig);
        bind(new TypeLiteral<TypedConfig<MetricsConfig>>() {}).toProvider(component::metricsConfig);
        bind(new TypeLiteral<TypedConfig<ProtectionConfig>>() {}).toProvider(component::protectionConfig);
        bind(new TypeLiteral<TypedConfig<ResourcePackConfig>>() {}).toProvider(component::resourcePackConfig);
        bind(new TypeLiteral<TypedConfig<TipConfig>>() {}).toProvider(component::tipConfig);
        bind(new TypeLiteral<TypedConfig<TradeConfig>>() {}).toProvider(component::tradeConfig);
        bind(new TypeLiteral<TypedConfig<UpdaterConfig>>() {}).toProvider(component::updaterConfig);
    }

}
