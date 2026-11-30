package me.mykindos.betterpvp.core.framework.feature;

import com.google.inject.Injector;
import java.util.function.Supplier;
import me.mykindos.betterpvp.core.framework.agones.AgonesLifecycle;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableRegistry;
import me.mykindos.betterpvp.core.item.impl.ability.EndlessQuiverAbility;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonService;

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
    public AgonesLifecycle agonesLifecycle() {
        return guice().getInstance(AgonesLifecycle.class);
    }

    @Override
    public CannonService cannonService() {
        return guice().getInstance(CannonService.class);
    }

    @Override
    public EndlessQuiverAbility endlessQuiverAbility() {
        return guice().getInstance(EndlessQuiverAbility.class);
    }

    @Override
    public SocketableRegistry socketableRegistry() {
        return guice().getInstance(SocketableRegistry.class);
    }

    private Injector guice() {
        final Injector guice = injector.get();
        if (guice == null) {
            throw new IllegalStateException("A Guice-built core service was asked for before core's injector exists");
        }
        return guice;
    }

}
