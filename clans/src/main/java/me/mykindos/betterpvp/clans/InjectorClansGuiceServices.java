package me.mykindos.betterpvp.clans;

import com.google.inject.Injector;

/**
 * {@link ClansGuiceServices} answered from the Clans Guice injector, so both injectors share one instance of each.
 */
final class InjectorClansGuiceServices implements ClansGuiceServices {

    private final Injector injector;

    InjectorClansGuiceServices(Injector injector) {
        this.injector = injector;
    }

}
