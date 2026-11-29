package me.mykindos.betterpvp.core.framework.feature;

import dagger.BindsInstance;
import dagger.Component;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.discord.DiscordConfig;
import me.mykindos.betterpvp.core.energy.EnergyConfig;
import me.mykindos.betterpvp.core.repair.RepairConfig;
import me.mykindos.betterpvp.core.repair.SalvageConfig;
import me.mykindos.betterpvp.core.resourcepack.ResourcePackConfig;
import me.mykindos.betterpvp.core.tips.TipConfig;
import me.mykindos.betterpvp.core.tracking.ActivityConfig;

/**
 * Core's Dagger component, and the {@link CoreServices} that plugins depend on. It builds its services itself, apart
 * from those {@link GuiceOwnedServices} supplies.
 */
@Singleton
@Component(dependencies = GuiceOwnedServices.class, modules = CoreConfigModule.class)
public interface CoreComponent extends CoreServices {

    TypedConfig<ActivityConfig> activityConfig();

    TypedConfig<DiscordConfig> discordConfig();

    TypedConfig<EnergyConfig> energyConfig();

    TypedConfig<RepairConfig> repairConfig();

    TypedConfig<ResourcePackConfig> resourcePackConfig();

    TypedConfig<SalvageConfig> salvageConfig();

    TypedConfig<TipConfig> tipConfig();

    @Component.Factory
    interface Factory {
        CoreComponent create(@BindsInstance Core core, GuiceOwnedServices guice);
    }

}
