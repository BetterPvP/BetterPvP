package me.mykindos.betterpvp.core.framework.feature;

import com.google.inject.AbstractModule;

/**
 * Puts the services {@link CoreComponent} builds into Guice, so a class Guice still builds gets core's one instance of
 * each instead of making its own.
 * <p>
 * Each binding asks the component when Guice first needs it, because a Dagger-built service may depend on one Guice
 * builds, and Guice's injector does not exist yet while this module is installed.
 */
public final class CoreBridgeModule extends AbstractModule {

    private final CoreComponent component;

    public CoreBridgeModule(CoreComponent component) {
        this.component = component;
    }

    @Override
    protected void configure() {
        install(new CoreItemBridge(component));
        install(new CoreSystemBridge(component));
        install(new CoreWorldBridge(component));
    }

}
