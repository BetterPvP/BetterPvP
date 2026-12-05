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
        return TypedConfig.of(core, "config", ActivityConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<AgonesConfig> agonesConfig(Core core) {
        return TypedConfig.of(core, "config", AgonesConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<ClientConfig> clientConfig(Core core) {
        return TypedConfig.of(core, "config", ClientConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<CoinDropConfig> coinDropConfig(Core core) {
        return TypedConfig.of(core, "config", CoinDropConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<CombatConfig> combatConfig(Core core) {
        return TypedConfig.of(core, "config", CombatConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<CommandsConfig> commandsConfig(Core core) {
        return TypedConfig.of(core, "config", CommandsConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<CutsceneConfig> cutsceneConfig(Core core) {
        return TypedConfig.of(core, "config", CutsceneConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<DatabaseConfig> databaseConfig(Core core) {
        return TypedConfig.of(core, "config", DatabaseConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<DiscordConfig> discordConfig(Core core) {
        return TypedConfig.of(core, "config", DiscordConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<EnergyConfig> energyConfig(Core core) {
        return TypedConfig.of(core, "config", EnergyConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<MetricsConfig> metricsConfig(Core core) {
        return TypedConfig.of(core, "config", MetricsConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<OverloadConfig> overloadConfig(Core core) {
        return TypedConfig.of(core, "config", OverloadConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<ProtectionConfig> protectionConfig(Core core) {
        return TypedConfig.of(core, "config", ProtectionConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<RepairConfig> repairConfig(Core core) {
        return TypedConfig.of(core, "config", RepairConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<ResourcePackConfig> resourcePackConfig(Core core) {
        return TypedConfig.of(core, "config", ResourcePackConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<RetentionConfig> retentionConfig(Core core) {
        return TypedConfig.of(core, "config", RetentionConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<SalvageConfig> salvageConfig(Core core) {
        return TypedConfig.of(core, "config", SalvageConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<TipConfig> tipConfig(Core core) {
        return TypedConfig.of(core, "config", TipConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<TradeConfig> tradeConfig(Core core) {
        return TypedConfig.of(core, "config", TradeConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<TreeFellerConfig> treeFellerConfig(Core core) {
        return TypedConfig.of(core, "config", TreeFellerConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<UpdaterConfig> updaterConfig(Core core) {
        return TypedConfig.of(core, "config", UpdaterConfig::read);
    }

    @Provides
    @Singleton
    static TypedConfig<WorldConfig> worldConfig(Core core) {
        return TypedConfig.of(core, "config", WorldConfig::read);
    }

}
