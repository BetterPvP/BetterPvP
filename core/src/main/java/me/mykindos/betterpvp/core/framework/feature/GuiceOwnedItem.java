package me.mykindos.betterpvp.core.framework.feature;

/**
 * Core services of the item lane (items, blocks, recipes, metals, repair, interactions and clients) that Guice still
 * builds, which {@link CoreComponent} takes from Guice. Each lane adds its own here, one default method per service in
 * type-name order, and removes it when the service moves to Dagger.
 */
public interface GuiceOwnedItem {

    /** Core's Guice injector's instance of {@code type}. */
    <T> T guiceInstance(Class<T> type);

}
