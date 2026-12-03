package me.mykindos.betterpvp.core.framework.feature.copysource;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;

/**
 * Core classes for {@code ForeignSingletonCopiesTest}, kept outside its plugin's package as real core classes are,
 * so the check only sees them through what the plugin injects.
 */
public final class CoreStandIns {

    private CoreStandIns() {
    }

    /** A core singleton the plugin never names, but which an unscoped core class it injects depends on. */
    @Singleton
    public static class ReachedSingleton {

        @Inject
        ReachedSingleton() {
        }
    }

    /** Unscoped, so Dagger builds it in the plugin, and with it a copy of the singleton it takes. */
    public static class UnscopedWithSingleton {

        @Inject
        UnscopedWithSingleton(ReachedSingleton reached, ClientManager offered) {
        }
    }
}
