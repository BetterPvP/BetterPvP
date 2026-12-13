package me.mykindos.betterpvp.core.framework.feature.copycheck;

import dagger.BindsInstance;
import dagger.Component;
import dagger.Module;
import dagger.Provides;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.framework.feature.CoreServices;
import me.mykindos.betterpvp.core.framework.feature.copysource.CoreStandIns.ReachedSingleton;
import me.mykindos.betterpvp.core.framework.feature.copysource.CoreStandIns.UnscopedWithSingleton;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static me.mykindos.betterpvp.core.framework.feature.FeatureChecks.foreignSingletonCopies;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The check every plugin runs against its component: injecting a singleton of core that {@link CoreServices} doesn't
 * offer is reported, because Dagger would quietly build the plugin its own copy.
 */
@DisplayName("The foreign singleton copy check")
class ForeignSingletonCopiesTest {

    /** A core singleton Dagger could build from its constructor, which CoreServices doesn't offer. */
    @Singleton
    static class UnofferedSingleton {

        @Inject
        UnofferedSingleton() {
        }
    }

    /** Another one, which the plugin's own module provides, so the plugin is not copying it. */
    @Singleton
    static class ProvidedSingleton {

        @Inject
        ProvidedSingleton() {
        }
    }

    /** Made fresh for each user on purpose, so a copy is no mistake. */
    static class Unscoped {

        @Inject
        Unscoped() {
        }
    }

    static class Plugin {
    }

    static class Listener {

        @Inject
        Listener(ClientManager offered, Provider<UnofferedSingleton> copied, ProvidedSingleton provided,
                 Unscoped fresh, UnscopedWithSingleton middle, Plugin plugin) {
        }
    }

    @Module
    interface PluginModule {

        @Provides
        static ProvidedSingleton provided() {
            return new ProvidedSingleton();
        }
    }

    @Component(dependencies = CoreServices.class, modules = PluginModule.class)
    interface PluginComponent {

        @Component.Factory
        interface Factory {
            PluginComponent create(@BindsInstance Plugin plugin, CoreServices core);
        }
    }

    @Test
    @DisplayName("reports the singletons neither offered nor provided, through a provider or an unscoped class too")
    void reportsTheUnofferedSingletons() {
        assertEquals(Set.of(
                        Listener.class.getName() + " -> " + UnofferedSingleton.class.getTypeName(),
                        Listener.class.getName() + " -> " + UnscopedWithSingleton.class.getTypeName()
                                + " -> " + ReachedSingleton.class.getTypeName()),
                foreignSingletonCopies(PluginComponent.class));
    }

}
