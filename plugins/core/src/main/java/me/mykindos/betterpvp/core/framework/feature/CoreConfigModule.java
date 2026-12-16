package me.mykindos.betterpvp.core.framework.feature;

import dagger.Module;
import dagger.Provides;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.ClientConfig;
import me.mykindos.betterpvp.core.combat.CombatConfig;
import me.mykindos.betterpvp.core.command.CommandsConfig;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.cutscene.CutsceneConfig;
import me.mykindos.betterpvp.core.database.DatabaseConfig;
import me.mykindos.betterpvp.core.discord.DiscordConfig;
import me.mykindos.betterpvp.core.effects.ProtectionConfig;
import me.mykindos.betterpvp.core.energy.EnergyConfig;
import me.mykindos.betterpvp.core.framework.agones.AgonesConfig;
import me.mykindos.betterpvp.core.framework.economy.CoinDropConfig;
import me.mykindos.betterpvp.core.framework.metrics.MetricsConfig;
import me.mykindos.betterpvp.core.framework.updater.UpdaterConfig;
import me.mykindos.betterpvp.core.item.impl.interaction.TreeFellerConfig;
import me.mykindos.betterpvp.core.item.overload.OverloadConfig;
import me.mykindos.betterpvp.core.logging.retention.RetentionConfig;
import me.mykindos.betterpvp.core.repair.RepairConfig;
import me.mykindos.betterpvp.core.repair.SalvageConfig;
import me.mykindos.betterpvp.core.resourcepack.ResourcePackConfig;
import me.mykindos.betterpvp.core.tips.TipConfig;
import me.mykindos.betterpvp.core.tracking.ActivityConfig;
import me.mykindos.betterpvp.core.trade.TradeConfig;
import me.mykindos.betterpvp.core.world.WorldConfig;

/**
 * Core's typed settings, each read from {@code config.yml} and read again when core reloads.
 */
@Module
interface CoreConfigModule {

    @Provides
    @Singleton
    static TypedConfig<ActivityConfig> activityConfig(Core core) {
        return TypedConfig.of(core, ActivityConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<AgonesConfig> agonesConfig(Core core) {
        return TypedConfig.of(core, AgonesConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<ClientConfig> clientConfig(Core core) {
        return TypedConfig.of(core, ClientConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<CoinDropConfig> coinDropConfig(Core core) {
        return TypedConfig.of(core, CoinDropConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<CombatConfig> combatConfig(Core core) {
        return TypedConfig.of(core, CombatConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<CommandsConfig> commandsConfig(Core core) {
        return TypedConfig.of(core, CommandsConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<CutsceneConfig> cutsceneConfig(Core core) {
        return TypedConfig.of(core, CutsceneConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<DatabaseConfig> databaseConfig(Core core) {
        return TypedConfig.of(core, "config", DatabaseConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<DiscordConfig> discordConfig(Core core) {
        return TypedConfig.of(core, DiscordConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<EnergyConfig> energyConfig(Core core) {
        return TypedConfig.of(core, EnergyConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<MetricsConfig> metricsConfig(Core core) {
        return TypedConfig.of(core, MetricsConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<OverloadConfig> overloadConfig(Core core) {
        return TypedConfig.of(core, OverloadConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<ProtectionConfig> protectionConfig(Core core) {
        return TypedConfig.of(core, ProtectionConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<RepairConfig> repairConfig(Core core) {
        return TypedConfig.of(core, RepairConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<ResourcePackConfig> resourcePackConfig(Core core) {
        return TypedConfig.of(core, ResourcePackConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<RetentionConfig> retentionConfig(Core core) {
        return TypedConfig.of(core, "config", RetentionConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<SalvageConfig> salvageConfig(Core core) {
        return TypedConfig.of(core, SalvageConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<TipConfig> tipConfig(Core core) {
        return TypedConfig.of(core, TipConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<TradeConfig> tradeConfig(Core core) {
        return TypedConfig.of(core, TradeConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<TreeFellerConfig> treeFellerConfig(Core core) {
        return TypedConfig.of(core, TreeFellerConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<UpdaterConfig> updaterConfig(Core core) {
        return TypedConfig.of(core, UpdaterConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<WorldConfig> worldConfig(Core core) {
        return TypedConfig.of(core, WorldConfig::read);
    }

}
