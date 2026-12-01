package me.mykindos.betterpvp.core.injector;

import com.google.inject.AbstractModule;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.playerstate.PlayerStateModule;
import me.mykindos.betterpvp.core.world.excursion.Excursions;
import me.mykindos.betterpvp.core.world.excursion.NetworkExcursions;

@CustomLog
public class CoreInjectorModule extends AbstractModule {

    private final Core plugin;

    public CoreInjectorModule(Core plugin) {
        this.plugin = plugin;
    }

    @Override
    protected void configure() {
        bind(Core.class).toInstance(plugin);

        install(new PlayerStateModule());

        bind(Excursions.class).to(NetworkExcursions.class);
        log.info("Using default integrations").submit();
    }
}
