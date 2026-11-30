package me.mykindos.betterpvp.clans;

import dagger.BindsInstance;
import dagger.Component;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.map.MapHandler;
import me.mykindos.betterpvp.clans.world.camp.CampPermissions;
import me.mykindos.betterpvp.clans.world.camp.CampStore;
import me.mykindos.betterpvp.clans.world.resource.ResourceNodeSpeed;
import me.mykindos.betterpvp.clans.world.ship.ShipInteractions;
import me.mykindos.betterpvp.clans.world.ship.ShipService;
import me.mykindos.betterpvp.core.framework.feature.CoreServices;
import me.mykindos.betterpvp.core.framework.feature.Feature;

import java.util.Map;

/**
 * Everything the Clans plugin builds with Dagger.
 */
@Singleton
@Component(dependencies = {CoreServices.class, ClansGuiceServices.class}, modules = ClansModule.class)
public interface ClansComponent {

    Map<Class<?>, Provider<Feature>> features();

    CampPermissions campPermissions();

    CampStore campStore();

    MapHandler mapHandler();

    ResourceNodeSpeed resourceNodeSpeed();

    ShipInteractions shipInteractions();

    ShipService shipService();

    @Component.Factory
    interface Factory {
        ClansComponent create(@BindsInstance Clans plugin, CoreServices core, ClansGuiceServices guice);
    }

}
