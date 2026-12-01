package me.mykindos.betterpvp.core.framework.feature;

import com.google.inject.Injector;

import java.util.function.Supplier;

/**
 * {@link GuiceOwnedServices} answered from core's Guice injector. Core builds this before the injector exists, so
 * each service is looked up when it is first asked for.
 */
public final class GuiceCoreServices implements GuiceOwnedServices {

    private final Supplier<Injector> injector;

    public GuiceCoreServices(Supplier<Injector> injector) {
        this.injector = injector;
    }

    @Override
    public <T> T guiceInstance(Class<T> type) {
        final Injector guice = injector.get();
        if (guice == null) {
            throw new IllegalStateException("A Guice-built core service was asked for before core's injector exists");
        }
        return guice.getInstance(type);
    }

}
