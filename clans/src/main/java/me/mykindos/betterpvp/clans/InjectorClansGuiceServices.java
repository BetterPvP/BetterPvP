package me.mykindos.betterpvp.clans;

import com.google.inject.Injector;
import me.mykindos.betterpvp.clans.clans.ClanManager;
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
    public ClanManager clanManager() {
        return injector.getInstance(ClanManager.class);
    }

    @Override
    public ClansSceneObjectFactory sceneObjectFactory() {
        return injector.getInstance(ClansSceneObjectFactory.class);
    }

}
