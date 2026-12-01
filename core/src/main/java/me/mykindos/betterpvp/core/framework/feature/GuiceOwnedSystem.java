package me.mykindos.betterpvp.core.framework.feature;

import me.mykindos.betterpvp.core.playerstate.session.PlayerLocator;

/**
 * Core services of the system lane (commands, the framework, combat, effects, chat and the smaller systems) that Guice
 * still builds, which {@link CoreComponent} takes from Guice. Each lane adds its own here, one default method per
 * service in type-name order, and removes it when the service moves to Dagger.
 */
public interface GuiceOwnedSystem {

    /** Core's Guice injector's instance of {@code type}. */
    <T> T guiceInstance(Class<T> type);

    default PlayerLocator playerLocator() {
        return guiceInstance(PlayerLocator.class);
    }

}
