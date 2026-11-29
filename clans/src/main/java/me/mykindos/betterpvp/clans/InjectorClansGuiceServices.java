package me.mykindos.betterpvp.clans;

import com.google.inject.Injector;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.core.storage.ClanInventories;
import me.mykindos.betterpvp.clans.clans.map.MapZoneStyleRegistry;
import me.mykindos.betterpvp.clans.clans.writer.ClanBank;
import me.mykindos.betterpvp.clans.scene.ClansSceneObjectFactory;

/**
 * {@link ClansGuiceServices} answered from the Clans Guice injector, so both injectors share one instance of each.
 */
final class InjectorClansGuiceServices implements ClansGuiceServices {

    private final Injector injector;

    InjectorClansGuiceServices(Injector injector) {
        this.injector = injector;
    }

    @Override
    public ClanBank clanBank() {
        return injector.getInstance(ClanBank.class);
    }

    @Override
    public ClanInventories clanInventories() {
        return injector.getInstance(ClanInventories.class);
    }

    @Override
    public ClanManager clanManager() {
        return injector.getInstance(ClanManager.class);
    }

    @Override
    public MapZoneStyleRegistry mapZoneStyleRegistry() {
        return injector.getInstance(MapZoneStyleRegistry.class);
    }

    @Override
    public ClansSceneObjectFactory sceneObjectFactory() {
        return injector.getInstance(ClansSceneObjectFactory.class);
    }

}
