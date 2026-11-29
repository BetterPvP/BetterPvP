package me.mykindos.betterpvp.core.framework.feature;

import dagger.BindsInstance;
import dagger.Component;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.ClientConfig;
import me.mykindos.betterpvp.core.combat.CombatConfig;
import me.mykindos.betterpvp.core.command.CommandsConfig;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.discord.DiscordConfig;
import me.mykindos.betterpvp.core.energy.EnergyConfig;
import me.mykindos.betterpvp.core.framework.agones.AgonesConfig;
import me.mykindos.betterpvp.core.framework.economy.CoinDropConfig;
import me.mykindos.betterpvp.core.framework.metrics.MetricsConfig;
import me.mykindos.betterpvp.core.framework.updater.UpdaterConfig;
import me.mykindos.betterpvp.core.repair.RepairConfig;
import me.mykindos.betterpvp.core.repair.SalvageConfig;
import me.mykindos.betterpvp.core.resourcepack.ResourcePackConfig;
import me.mykindos.betterpvp.core.tips.TipConfig;
import me.mykindos.betterpvp.core.tracking.ActivityConfig;
import me.mykindos.betterpvp.core.world.WorldConfig;

/**
 * Core's Dagger component, and the {@link CoreServices} that plugins depend on. It builds its services itself, apart
 * from those {@link GuiceOwnedServices} supplies.
 */
@Singleton
@Component(dependencies = GuiceOwnedServices.class, modules = CoreConfigModule.class)
public interface CoreComponent extends CoreServices {

    TypedConfig<ActivityConfig> activityConfig();

    TypedConfig<AgonesConfig> agonesConfig();

    TypedConfig<ClientConfig> clientConfig();

    TypedConfig<CoinDropConfig> coinDropConfig();

    TypedConfig<CombatConfig> combatConfig();

    TypedConfig<CommandsConfig> commandsConfig();

    TypedConfig<DiscordConfig> discordConfig();

    TypedConfig<EnergyConfig> energyConfig();

    TypedConfig<MetricsConfig> metricsConfig();

    TypedConfig<RepairConfig> repairConfig();

    TypedConfig<ResourcePackConfig> resourcePackConfig();

    TypedConfig<SalvageConfig> salvageConfig();

    TypedConfig<TipConfig> tipConfig();

    TypedConfig<UpdaterConfig> updaterConfig();

    TypedConfig<WorldConfig> worldConfig();

    @Component.Factory
    interface Factory {
        CoreComponent create(@BindsInstance Core core, GuiceOwnedServices guice);
    }

}
