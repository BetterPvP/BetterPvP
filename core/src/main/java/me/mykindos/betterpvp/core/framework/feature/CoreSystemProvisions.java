package me.mykindos.betterpvp.core.framework.feature;

import me.mykindos.betterpvp.core.chat.ignore.IIgnoreService;
import me.mykindos.betterpvp.core.chat.network.PrivateMessages;
import me.mykindos.betterpvp.core.combat.CombatConfig;
import me.mykindos.betterpvp.core.combat.attack.MeleeCombatSettings;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseRegistry;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.command.CommandsConfig;
import me.mykindos.betterpvp.core.command.commands.admin.NetworkCompletions;
import me.mykindos.betterpvp.core.command.loader.CoreCommandLoader;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.discord.DiscordConfig;
import me.mykindos.betterpvp.core.effects.ProtectionConfig;
import me.mykindos.betterpvp.core.energy.EnergyConfig;
import me.mykindos.betterpvp.core.framework.TeleportRules;
import me.mykindos.betterpvp.core.framework.agones.AgonesConfig;
import me.mykindos.betterpvp.core.framework.agones.DrainRoute;
import me.mykindos.betterpvp.core.framework.agones.GameServerSdk;
import me.mykindos.betterpvp.core.framework.agones.ServerDrain;
import me.mykindos.betterpvp.core.framework.blockbreak.global.GlobalBlockBreakRulesImpl;
import me.mykindos.betterpvp.core.framework.chat.ChatCallbacks;
import me.mykindos.betterpvp.core.framework.economy.CoinDropConfig;
import me.mykindos.betterpvp.core.framework.hat.HatProtocol;
import me.mykindos.betterpvp.core.framework.metrics.MetricsConfig;
import me.mykindos.betterpvp.core.framework.metrics.ServerMetrics;
import me.mykindos.betterpvp.core.framework.net.PlayerTransfer;
import me.mykindos.betterpvp.core.framework.net.ServerLabel;
import me.mykindos.betterpvp.core.framework.net.SiteDirectory;
import me.mykindos.betterpvp.core.framework.net.SiteHosts;
import me.mykindos.betterpvp.core.framework.server.CrossServerMessageService;
import me.mykindos.betterpvp.core.framework.updater.UpdaterConfig;
import me.mykindos.betterpvp.core.leaderboards.CoreLeaderboardLoader;
import me.mykindos.betterpvp.core.listener.loader.CoreListenerLoader;
import me.mykindos.betterpvp.core.menu.dialog.DialogSessions;
import me.mykindos.betterpvp.core.playerstate.session.PlayerLocator;
import me.mykindos.betterpvp.core.resourcepack.ResourcePackConfig;
import me.mykindos.betterpvp.core.resourcepack.ResourcePackService;
import me.mykindos.betterpvp.core.tips.TipConfig;
import me.mykindos.betterpvp.core.tracking.ActivityConfig;
import me.mykindos.betterpvp.core.trade.TradeConfig;

/**
 * What {@link CoreComponent} hands out for core's commands, the framework, combat, effects, chat and the smaller
 * systems (every core package the item and world lists don't name) beyond {@link CoreServices}. Only classes Guice
 * still builds ask for these, through the bridge. Each lane adds its provisions here in type-name order, with its typed
 * configs last.
 */
public interface CoreSystemProvisions {

    ChatCallbacks chatCallbacks();

    CoreCommandLoader coreCommandLoader();

    CoreLeaderboardLoader coreLeaderboardLoader();

    CoreListenerLoader coreListenerLoader();

    CrossServerMessageService crossServerMessageService();

    DamageCauseRegistry damageCauseRegistry();

    DamageEventProcessor damageEventProcessor();

    DialogSessions dialogSessions();

    DrainRoute drainRoute();

    GameServerSdk gameServerSdk();

    GlobalBlockBreakRulesImpl globalBlockBreakRulesImpl();

    HatProtocol hatProtocol();

    IIgnoreService ignoreService();

    MeleeCombatSettings meleeCombatSettings();

    NetworkCompletions networkCompletions();

    PlayerLocator playerLocator();

    PlayerTransfer playerTransfer();

    PrivateMessages privateMessages();

    ResourcePackService resourcePackService();

    ServerDrain serverDrain();

    ServerLabel serverLabel();

    ServerMetrics serverMetrics();

    SiteDirectory siteDirectory();

    SiteHosts siteHosts();

    TeleportRules teleportRules();

    TypedConfig<ActivityConfig> activityConfig();

    TypedConfig<AgonesConfig> agonesConfig();

    TypedConfig<CoinDropConfig> coinDropConfig();

    TypedConfig<CombatConfig> combatConfig();

    TypedConfig<CommandsConfig> commandsConfig();

    TypedConfig<DiscordConfig> discordConfig();

    TypedConfig<EnergyConfig> energyConfig();

    TypedConfig<MetricsConfig> metricsConfig();

    TypedConfig<ProtectionConfig> protectionConfig();

    TypedConfig<ResourcePackConfig> resourcePackConfig();

    TypedConfig<TipConfig> tipConfig();

    TypedConfig<TradeConfig> tradeConfig();

    TypedConfig<UpdaterConfig> updaterConfig();

}
