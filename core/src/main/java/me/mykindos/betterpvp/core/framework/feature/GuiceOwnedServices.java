package me.mykindos.betterpvp.core.framework.feature;

/**
 * The core services Guice builds, which {@link CoreComponent} takes from here. Each lane lists its own in
 * {@link GuiceOwnedItem}, {@link GuiceOwnedWorld} and {@link GuiceOwnedSystem}.
 */
public interface GuiceOwnedServices extends GuiceOwnedItem, GuiceOwnedSystem, GuiceOwnedWorld {

}
